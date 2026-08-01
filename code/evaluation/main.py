#!/usr/bin/env python3
"""
Evaluation Workflow — Message Notification Router
==================================================
Compares predictions against the ground-truth sample_messages.csv
and reports per-sample and aggregate metrics.

Metrics:
  - Action accuracy  (exact match)
  - Message type accuracy  (exact match)
  - Evidence overlap  (Jaccard)
  - Confidence MAE
  - Reason keyword overlap
"""

import os
import sys
import pandas as pd

_SCRIPT_DIR = os.path.dirname(os.path.abspath(__file__))
_CODE_DIR = os.path.dirname(_SCRIPT_DIR)
_REPO_ROOT = os.path.dirname(_CODE_DIR)
DATASET_DIR = os.path.join(_REPO_ROOT, "dataset")
OUTPUT_FILE = os.path.join(DATASET_DIR, "output.csv")
SAMPLE_FILE = os.path.join(DATASET_DIR, "sample_messages.csv")


def jaccard(set_a, set_b):
    """Jaccard similarity between two sets."""
    if not set_a and not set_b:
        return 1.0
    if not set_a or not set_b:
        return 0.0
    return len(set_a & set_b) / len(set_a | set_b)


def keyword_overlap(reason_pred, reason_gt):
    """Keyword overlap between predicted and ground-truth reason."""
    words_pred = set(reason_pred.lower().split())
    words_gt = set(reason_gt.lower().split())
    stop = {"the", "a", "an", "is", "was", "or", "and", "to", "of", "in",
            "for", "but", "not", "it", "by", "with", "as", "on", "at", "this",
            "that", "from", "be", "has", "had", "are", "were", "been"}
    words_pred -= stop
    words_gt -= stop
    if not words_pred or not words_gt:
        return 0.0
    return len(words_pred & words_gt) / len(words_gt)


def main():
    print("=" * 60)
    print("  Evaluation: Predictions vs Ground Truth")
    print("=" * 60)

    if not os.path.exists(OUTPUT_FILE):
        print(f"\n  ERROR: {OUTPUT_FILE} not found. Run code/main.py first.")
        sys.exit(1)

    if not os.path.exists(SAMPLE_FILE):
        print(f"\n  ERROR: {SAMPLE_FILE} not found.")
        sys.exit(1)

    preds = pd.read_csv(OUTPUT_FILE)
    samples = pd.read_csv(SAMPLE_FILE)

    # The samples have message_ids like sample_msg_XXX; we need to find
    # if those IDs are in our output. But they WON'T be — sample_messages
    # are separate from messages.csv. So we run our router on sample_messages
    # and compare.
    #
    # Strategy: import and run the router on sample rows directly.
    print("\n  Re-routing sample messages through the router for evaluation...")

    # Import the router
    sys.path.insert(0, _CODE_DIR)
    from main import load_all_data, LazyMediaProcessor, route_message

    data = load_all_data()
    media_processor = LazyMediaProcessor(
        os.path.join(os.path.dirname(_CODE_DIR), "dataset"),
        data.get("images", pd.DataFrame()),
        data.get("voice_notes", pd.DataFrame())
    )

    results = []
    for _, row in samples.iterrows():
        pred = route_message(row, data, media_processor)
        gt = {
            "action": row["action"],
            "message_type": row["message_type"],
            "reason": str(row["reason"]),
            "confidence": row["confidence"],
            "evidence_message_ids": str(row["evidence_message_ids"]),
        }

        # Parse evidence sets
        pred_ev = set(pred["evidence_message_ids"].split(";")) if pred["evidence_message_ids"] != "none" else set()
        gt_ev = set(gt["evidence_message_ids"].split(";")) if gt["evidence_message_ids"] != "none" else set()

        action_match = pred["action"] == gt["action"]
        type_match = pred["message_type"] == gt["message_type"]
        ev_jaccard = jaccard(pred_ev, gt_ev)
        conf_error = abs(pred["confidence"] - gt["confidence"])
        reason_score = keyword_overlap(pred["reason"], gt["reason"])

        results.append({
            "message_id": row["message_id"],
            "action_match": action_match,
            "type_match": type_match,
            "ev_jaccard": ev_jaccard,
            "conf_error": conf_error,
            "reason_score": reason_score,
            "pred_action": pred["action"],
            "gt_action": gt["action"],
            "pred_type": pred["message_type"],
            "gt_type": gt["message_type"],
            "pred_evidence": pred["evidence_message_ids"],
            "gt_evidence": gt["evidence_message_ids"],
        })

    # Print per-sample results
    print(f"\n{'─' * 90}")
    print(f"{'Message ID':<20} {'Action':^18} {'Type':^26} {'EvJaccard':>9} {'ConfErr':>8} {'Reason':>7}")
    print(f"{'':20} {'pred→gt':^18} {'pred→gt':^26}")
    print(f"{'─' * 90}")

    for r in results:
        act_str = f"{'✓' if r['action_match'] else '✗'} {r['pred_action']:>6}→{r['gt_action']:<6}"
        typ_str = f"{'✓' if r['type_match'] else '✗'} {r['pred_type']:>15}→{r['gt_type']:<15}"
        print(f"{r['message_id']:<20} {act_str:^18} {typ_str:^26} {r['ev_jaccard']:>8.2f} {r['conf_error']:>8.2f} {r['reason_score']:>6.2f}")

    # Aggregate metrics
    n = len(results)
    action_acc = sum(r["action_match"] for r in results) / n
    type_acc = sum(r["type_match"] for r in results) / n
    avg_ev_jaccard = sum(r["ev_jaccard"] for r in results) / n
    avg_conf_err = sum(r["conf_error"] for r in results) / n
    avg_reason = sum(r["reason_score"] for r in results) / n

    print(f"\n{'=' * 60}")
    print(f"  AGGREGATE METRICS ({n} samples)")
    print(f"{'=' * 60}")
    print(f"  Action Accuracy:      {action_acc:.1%}  ({sum(r['action_match'] for r in results)}/{n})")
    print(f"  Message Type Accuracy:{type_acc:.1%}  ({sum(r['type_match'] for r in results)}/{n})")
    print(f"  Evidence Jaccard Avg: {avg_ev_jaccard:.3f}")
    print(f"  Confidence MAE:      {avg_conf_err:.3f}")
    print(f"  Reason Keyword Avg:  {avg_reason:.3f}")
    print(f"{'=' * 60}")

    # Confusion matrix for action
    print(f"\n  Action Confusion:")
    for gt_a in ["notify", "digest", "mute"]:
        row_items = [r for r in results if r["gt_action"] == gt_a]
        pred_counts = {}
        for r in row_items:
            pred_counts[r["pred_action"]] = pred_counts.get(r["pred_action"], 0) + 1
        counts_str = ", ".join(f"{k}={v}" for k, v in sorted(pred_counts.items()))
        print(f"    GT={gt_a:6s} → Predicted: {counts_str}")

    # Misclassified samples detail
    misses = [r for r in results if not r["action_match"]]
    if misses:
        print(f"\n  Misclassified Actions ({len(misses)} samples):")
        for r in misses:
            print(f"    {r['message_id']}: pred={r['pred_action']} gt={r['gt_action']}")


if __name__ == "__main__":
    main()
