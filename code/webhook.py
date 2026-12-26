"""Single-number WhatsApp Cloud API pilot. Store decisions only, never send."""
import hashlib
import hmac
import os
import sqlite3

import pandas as pd
from flask import Flask, abort, request

from main import route_message


def create_app():
    app = Flask(__name__)
    app.config["MAX_CONTENT_LENGTH"] = 1024 * 1024
    secret = os.environ["META_APP_SECRET"].encode()
    token = os.environ["WEBHOOK_VERIFY_TOKEN"].encode()
    number = os.environ["WHATSAPP_PHONE_NUMBER_ID"]
    if not all((secret, token, number)):
        raise ValueError("Missing webhook configuration")
    database = os.environ.get("ROUTER_DB", "decisions.sqlite")
    with sqlite3.connect(database) as db:
        db.execute("""CREATE TABLE IF NOT EXISTS decisions (
            number_id TEXT, message_id TEXT, action TEXT, kind TEXT,
            received_at TEXT DEFAULT CURRENT_TIMESTAMP,
            PRIMARY KEY (number_id, message_id))""")
    db.close()

    @app.get("/webhook")
    def verify():
        args = request.args
        if args.get("hub.mode") != "subscribe" or not hmac.compare_digest(
            args.get("hub.verify_token", "").encode(), token
        ):
            abort(403)
        return args["hub.challenge"], 200, {"Content-Type": "text/plain"}

    @app.post("/webhook")
    def receive():
        expected = "sha256=" + hmac.new(secret, request.get_data(), hashlib.sha256).hexdigest()
        if not hmac.compare_digest(expected.encode(), request.headers.get("X-Hub-Signature-256", "").encode()):
            abort(403)
        event = request.get_json()
        if not isinstance(event, dict) or event.get("object") != "whatsapp_business_account":
            abort(400)
        decisions = []
        try:
            for entry in event["entry"]:
                for change in entry["changes"]:
                    if change["field"] != "messages":
                        continue
                    value = change["value"]
                    if value["metadata"]["phone_number_id"] != number:
                        continue
                    for message in value.get("messages", []):
                        mid = message["id"]
                        if not isinstance(mid, str) or not mid:
                            abort(400)
                        action, kind = "digest", "unknown"
                        if message["type"] == "text":
                            body = message["text"]["body"]
                            if not isinstance(body, str) or not body.strip():
                                abort(400)
                            # Customer to inbox, without synthetic profiles or external AI.
                            row = dict(message_id=mid, user_id=number, conversation_type="personal",
                                       sender_user_id=message["from"], message_text=body)
                            data = {"user_lookup": {}, "history_events": pd.DataFrame(
                                columns=["user_id", "message_id", "sender_user_id"])}
                            result = route_message(row, data, None, allow_ai=False)
                            action, kind = result["action"], result["message_type"]
                        decisions.append((number, mid, action, kind))
        except (KeyError, TypeError, AttributeError):
            abort(400)
        db = sqlite3.connect(database)
        try:
            with db:
                db.executemany("""INSERT INTO decisions(number_id,message_id,action,kind)
                                VALUES(?,?,?,?) ON CONFLICT(number_id,message_id) DO NOTHING""", decisions)
        finally:
            db.close()
        return "", 200

    return app
