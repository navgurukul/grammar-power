"""Merges the themed content written in content-work/v3/out into the app's bundled lessons.

  python -I tools/merge_themed.py

- <theme>-<part>.csv (themed lesson examples) -> app/src/main/assets/content/examples.csv (rebuilt from all parts).
- q-<theme>-<part>.csv (8 more themed questions per lesson) -> appended to bank.csv and tr_<lang>.csv.
  New rows get numbers after the lesson's last bank number from before this round (below 1001, where recent-events
  rows start): first + theme's place in THEMES * 8 + (k - 1). Existing numbers never change, and running the script
  again adds nothing twice.
Run the checkers first (tools/check_examples.py, tools/check_questions.py).
"""
import csv
import glob
import io
import os
import re
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
CONTENT = os.path.join(ROOT, "app", "src", "main", "assets", "content")
OUT = os.path.join(ROOT, "content-work", "v3", "out")
# Writers sometimes reword the app's "Choose the correct sentence." prompt; the app only knows that exact text.
PLAIN_CHOOSE = (r"(?:(?:choose|pick|select|find) the (?:correct|right) sentence\."
                r"|which (?:one is the correct sentence|of these (?:sentences is correct|is the correct sentence))\?"
                r"|which sentence(?: about .+)? is (?:correct|right)\?"
                r"|choose the sentence with no mistake\.|which sentence has no mistake\?"
                r"|read the sentences\. which one is correct\?)")

THEMES = ["kitchen", "tech", "interview", "science", "cricket", "college", "office", "movies", "travel", "money",
          "health", "village"]
LANGS = ["hinglish", "hi", "mr", "gu"]
L4 = "abcd"
PER_THEME = 8
# The last bank number of each lesson before this round of questions: new numbers start after it.
BASE_FILE = os.path.join(ROOT, "content-work", "v3", "bank-base.csv")


def read(path):
    return list(csv.DictReader(open(path, encoding="utf-8", newline="")))


def write(path, head, rows):
    buf = io.StringIO()
    w = csv.writer(buf, lineterminator="\n")
    w.writerow(head)
    for r in rows:
        cells = [r.get(h, "") for h in head]
        if any("\n" in c or "\r" in c for c in cells):
            sys.exit(f"{path}: a cell has a line break: {cells}")
        w.writerow(cells)
    open(path, "w", encoding="utf-8", newline="").write(buf.getvalue())
    print(f"{os.path.relpath(path, ROOT)}: {len(rows)} rows")


def topic_order():
    return [r["id"] for r in read(os.path.join(CONTENT, "topics.csv"))]


def examples():
    sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
    import check_examples
    parts = []
    for p in sorted(glob.glob(os.path.join(OUT, "*-*.csv"))):
        if os.path.basename(p).startswith("q-"):
            continue
        if check_examples.check(p):
            print(f"skipped (not finished or has problems): {os.path.basename(p)}")
        else:
            parts.append(p)
    if not parts:
        return
    order = {t: i for i, t in enumerate(topic_order())}
    rows = [r for p in parts for r in read(p)]
    rows.sort(key=lambda r: (order.get(r["topic"], 999), THEMES.index(r["theme"]) if r["theme"] in THEMES else 99))
    write(os.path.join(CONTENT, "examples.csv"), ["topic", "theme", "kind", "ref", "en"] + LANGS, rows)


def base_numbers(bank):
    if os.path.exists(BASE_FILE):
        return {r["topic"]: int(r["last"]) for r in read(BASE_FILE)}
    last = {}
    for r in bank:
        n = int(r["n"])
        if n < 1001:
            last[r["topic"]] = max(last.get(r["topic"], 0), n)
    for r in read(os.path.join(CONTENT, "questions.csv")):
        last[r["topic"]] = max(last.get(r["topic"], 0), int(r["n"]))
    write(BASE_FILE, ["topic", "last"], [{"topic": t, "last": str(n)} for t, n in sorted(last.items())])
    return last


def questions():
    sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
    import check_questions
    parts = []
    for p in sorted(glob.glob(os.path.join(OUT, "q-*.csv"))):
        if check_questions.check(p):
            print(f"skipped (not finished or has problems): {os.path.basename(p)}")
        else:
            parts.append(p)
    if not parts:
        return
    bank_path = os.path.join(CONTENT, "bank.csv")
    bank_head = next(csv.reader(open(bank_path, encoding="utf-8")))
    bank = read(bank_path)
    base = base_numbers(bank)
    # Rows this script wrote earlier (above the lesson's base number, below the recent-events range) are rebuilt
    # from the parts every time, so a fix in a part reaches the bank.
    mine = lambda r: r["topic"] in base and base[r["topic"]] < int(r["n"]) < 1001
    bank = [r for r in bank if not mine(r)]
    have = {(r["topic"], r["n"]) for r in bank}
    tr = {}
    for l in LANGS:
        p = os.path.join(CONTENT, f"tr_{l}.csv")
        tr[l] = (p, next(csv.reader(open(p, encoding="utf-8"))), [r for r in read(p) if not mine(r)])
    added = 0
    for path in parts:
        theme = re.search(r"q-([a-z]+)-\d+\.csv$", path).group(1)
        for r in read(path):
            n = str(base[r["topic"]] + 1 + THEMES.index(theme) * PER_THEME + int(r["k"]) - 1)
            assert int(n) < 1001, (r["topic"], n)
            if (r["topic"], n) in have:
                continue
            have.add((r["topic"], n))
            q = r["question"]
            if re.fullmatch(PLAIN_CHOOSE, q, re.I):
                q = "Choose the correct sentence."  # the app's own wording for this kind of question
            row = {"topic": r["topic"], "n": n, "theme": theme, "difficulty": r["difficulty"], "question": q,
                   "answer": r["answer"].upper(), "why": r["why"]}
            for x in L4:
                row["option_" + x] = r["option_" + x]
                row["wrong_" + x] = r["wrong_" + x]
            bank.append(row)
            for l in LANGS:
                t = {"topic": r["topic"], "n": n, "why": r["why_" + l]}
                for x in L4:
                    t["wrong_" + x] = r[f"wrong_{x}_{l}"]
                tr[l][2].append(t)
            added += 1
    order = {t: i for i, t in enumerate(topic_order())}
    key = lambda r: (order.get(r["topic"], 999), int(r["n"]))
    write(bank_path, bank_head, sorted(bank, key=key))
    for l in LANGS:
        p, head, rows = tr[l]
        write(p, head, sorted(rows, key=key))
    print(f"{added} themed questions written")


if __name__ == "__main__":
    examples()
    questions()
