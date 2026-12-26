# WhatsApp notification router

[Android setup and privacy](android/README.md) · [Python implementation](code/main.py)

The router recommends **notify**, **digest** or **mute**. It runs locally on CSV files or a single message. The optional business webhook records recommendations in SQLite. Neither entry point controls your phone or sends a WhatsApp message.

## Run from the project root

Use Python 3.10 or newer in a virtual environment. Keep Gemini disabled for private data.

```bash
python -m pip install -r code/requirements.txt
unset GEMINI_API_KEY
python -m unittest discover -s code -v
python code/evaluation/main.py
python main.py --live --text "No emergency yesterday, but Dad is in hospital now."
python main.py --live --text "Let's talk tomorrow" --local-time 2026-08-01T23:15
```

Running `python code/main.py` without arguments replaces `dataset/output.csv`. Save any work there first. The evaluator independently routes 30 labelled examples with cloud AI disabled. The root entry point uses the same engine. Any pre-existing root output or code.zip in the original repository is historical.

The time preview uses the selected recipient's local clock and quiet window in users.csv. Digests go to the next hour, then move to the end of quiet hours if necessary. Urgent alerts bypass quiet hours. The preview does not start a scheduler. Use synthetic text in the CLI because shell history and the display can retain it.

### Optional models

For image and voice input install FFmpeg and run `python -m pip install easyocr openai-whisper`. Model weights may download on first use. OCR currently uses English. When extraction fails, the router uses available captions and account signals. Otherwise it recommends reviewing unreadable media in the digest. This can miss emergencies. Keep original notifications enabled.

Setting GEMINI_API_KEY enables external processing in batch and live modes. Message content, profile context and selected history may leave the device. Obtain consent first. Select a supported model with GEMINI_MODEL (default gemini-2.5-flash). A failed request or invalid response falls back to local rules. The local checks cover known risk patterns but cannot guarantee scam detection. Confidence values are heuristics.

## Android companion

[Build and test Notice](android/README.md) on Android 8 or newer. This is a separate Java app with offline English, Tamil and Tanglish rules, opt-in topic learning, school priority, local counts, optional hourly digests and quiet hours. It observes WhatsApp previews without cancelling alerts. Android notification access does not expose full chats or voice recordings. iOS has no equivalent general listener for other apps.

## CPU media processing for the Python router

Install FFmpeg and Tesseract with English language data, then install the optional Python dependencies. Download the model once from a trusted source. The following example uses the public Systran English tiny model. Do not place the model in the repository.

```bash
python -m pip install -r code/requirements-media.txt
export ROUTER_WHISPER_DIR="$HOME/.cache/notice/tiny.en"
python -c 'import os; from huggingface_hub import snapshot_download; snapshot_download("Systran/faster-whisper-tiny.en", local_dir=os.environ["ROUTER_WHISPER_DIR"], allow_patterns=["config.json","model.bin","tokenizer.json","vocabulary.txt"])'
export ROUTER_OCR=tesseract
unset GEMINI_API_KEY
python -m unittest discover -s code -v
python code/evaluation/main.py
```

After setup this path runs locally. FFmpeg detects supported containers regardless of extension. The CPU path limits input files to 16 MiB and audio to two minutes. Use trusted dataset files only. For multilingual use, test a multilingual Whisper model and install Tamil Tesseract language data before setting OCR_LANG=eng+tam. The English test results do not validate Tamil transcription.

## WhatsApp Business pilot

Use a Meta developer app with the [WhatsApp Cloud API](https://developers.facebook.com/docs/whatsapp/cloud-api/), a test business number and a test sender. Provide META_APP_SECRET, WEBHOOK_VERIFY_TOKEN (a random value you choose), WHATSAPP_PHONE_NUMBER_ID and optionally ROUTER_DB through a secret manager or environment. Use a private writable path for the database.

```bash
cd code
python -m flask --app webhook:create_app run --host 127.0.0.1 --port 8000
```

Use Flask's server only for local tests. For Meta delivery, deploy the app behind HTTPS using a production WSGI server, for example Gunicorn with `gunicorn 'webhook:create_app()'`. Disable request query logging so the verification token stays private. Register the public /webhook callback, enter the same verify token, subscribe to messages and ensure the app is subscribed to the intended WhatsApp Business account.

Check the decisions table after a test message. GET verifies the token. POST checks the raw body signature and destination number. Retries have a unique number and message ID. Only IDs, action, category and receipt time are retained. Text is classified locally as an unfamiliar customer. Media is marked unknown for review. No synthetic contacts, cloud AI or automatic replies are used.

Before production, restrict database access, set retention limits, add monitoring and a durable worker to deliver internal alerts and scheduled digests. Queue first at scale. Test duplicate events, outages, unsupported media, real devices and multilingual messages. Keep a human review queue for uncertain decisions. No external delivery service is configured.
