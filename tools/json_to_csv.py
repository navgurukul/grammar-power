"""One-time: turn the per-lesson JSON files into the three content tabs (topics, lessons, questions).

  python -I tools/json_to_csv.py app/src/main/assets/topics app/src/main/assets/content

Once the Google Sheet is the source, use tools/pull_sheet.py instead; running this again would overwrite sheet edits.
"""
import csv, glob, json, os, sys

TOPICS = ["id", "unit", "order", "title", "title_hi", "summary", "show"]
LESSONS = ["topic", "n", "type", "en", "hi"]
QUESTIONS = ["topic", "n", "question", "option_a", "option_b", "option_c", "option_d", "answer", "why", "why_hi"]


def main(src, dst):
    os.makedirs(dst, exist_ok=True)
    topics = sorted((json.load(open(f, encoding="utf-8")) for f in glob.glob(os.path.join(src, "*.json"))), key=lambda t: t["order"])
    with open(os.path.join(dst, "topics.csv"), "w", newline="", encoding="utf-8") as f:
        w = csv.writer(f); w.writerow(TOPICS)
        for t in topics:
            w.writerow([t["id"], t["unit"], t["order"], t["title"], t["titleHi"], t["summary"], "yes"])
    with open(os.path.join(dst, "lessons.csv"), "w", newline="", encoding="utf-8") as f:
        w = csv.writer(f); w.writerow(LESSONS)
        for t in topics:
            for i, b in enumerate(t["lesson"], 1):
                w.writerow([t["id"], i, b["type"], b.get("text") or b.get("en", ""), b.get("hi", "")])
    with open(os.path.join(dst, "questions.csv"), "w", newline="", encoding="utf-8") as f:
        w = csv.writer(f); w.writerow(QUESTIONS)
        for t in topics:
            for i, q in enumerate(t["questions"], 1):
                opts = (q["options"] + ["", "", "", ""])[:4]
                w.writerow([t["id"], i, q["q"], *opts, "ABCD"[q["answer"]], q["why"], q["whyHi"]])
    print(len(topics), "topics")


if __name__ == "__main__":
    main(sys.argv[1], sys.argv[2])
