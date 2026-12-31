"""Checks new themed bank questions written for content-work/v3 (q-<theme>-<part>.csv).

Usage: python -I tools/check_questions.py FILE [FILE...]   Exits 1 on errors.
"""
import csv
import json
import os
import re
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
L4 = "abcd"
LANGS = ["hinglish", "hi", "mr", "gu"]
HEADER = (["topic", "theme", "k", "difficulty", "question"] + ["option_" + x for x in L4] + ["answer", "why"]
          + ["wrong_" + x for x in L4] + [c for l in LANGS for c in ["why_" + l] + [f"wrong_{x}_{l}" for x in L4]])
PER_LESSON = 8
DEVANAGARI = re.compile(r"[ऀ-ॿ]")
GUJARATI = re.compile(r"[઀-૿]")


def script_ok(lang, text):
    if lang == "hinglish":
        return text.isascii()
    if lang in ("hi", "mr"):
        return bool(DEVANAGARI.search(text))
    return bool(GUJARATI.search(text))


def check(path):
    m = re.search(r"q-([a-z]+)-(\d+)\.csv$", path)
    if not m:
        return ["file name must be q-<theme>-<part>.csv"]
    theme, part = m.group(1), m.group(2)
    lessons = [o["topic"] for o in json.load(open(os.path.join(ROOT, "content-work", "v3", "in", f"q-{theme}-{part}.json"), encoding="utf-8"))]
    rows = list(csv.reader(open(path, encoding="utf-8", newline="")))
    if not rows or rows[0] != HEADER:
        return ["header must be exactly the one in BRIEF_QUESTIONS.md"]
    errors, count, seen_q = [], {}, set()
    for i, raw in enumerate(rows[1:], start=2):
        if len(raw) != len(HEADER):
            errors.append(f"line {i}: {len(raw)} fields, want {len(HEADER)}")
            continue
        r = dict(zip(HEADER, (c.strip() for c in raw)))
        w = f"line {i} ({r['topic']} k={r['k']})"
        if r["topic"] not in lessons:
            errors.append(f"{w}: lesson not in this part")
            continue
        if r["theme"] != theme:
            errors.append(f"{w}: theme must be {theme}")
        count.setdefault(r["topic"], set()).add(r["k"])
        if r["difficulty"] not in ("1", "2", "3"):
            errors.append(f"{w}: difficulty must be 1, 2 or 3")
        if not r["question"]:
            errors.append(f"{w}: empty question")
        # "Choose the correct sentence." repeats by design: a question is its text plus its options.
        qkey = "|".join([r["question"]] + [r["option_" + x] for x in L4]).lower()
        if qkey in seen_q:
            errors.append(f"{w}: duplicate question")
        seen_q.add(qkey)
        used = [x for x in L4 if r["option_" + x]]
        if len(used) < 2 or used != list(L4[:len(used)]):
            errors.append(f"{w}: options must be 2-4, filled from a without gaps")
        elif len(used) == 2 and "___" not in r["question"]:
            errors.append(f"{w}: only a ___ question may have 2 options; give this one a third, wrong option")
        opts = [r["option_" + x].lower() for x in used]
        if len(set(opts)) != len(opts):
            errors.append(f"{w}: two options are the same")
        a = r["answer"].lower()
        if a not in used:
            errors.append(f"{w}: answer must be one of the filled options")
        if not r["why"]:
            errors.append(f"{w}: empty why")
        for x in L4:
            should = x in used and x != a
            for suffix in [""] + ["_" + l for l in LANGS]:
                col = f"wrong_{x}{suffix}"
                if should and not r[col]:
                    errors.append(f"{w}: {col} is empty")
                if not should and r[col]:
                    errors.append(f"{w}: {col} must be empty")
        for l in LANGS:
            for col in ["why_" + l] + [f"wrong_{x}_{l}" for x in used if x != a]:
                if not r[col]:
                    errors.append(f"{w}: {col} is empty")
                elif not script_ok(l, r[col]):
                    errors.append(f"{w}: {col} is in the wrong script")
    for t in lessons:
        ks = count.get(t, set())
        if ks != {str(k) for k in range(1, PER_LESSON + 1)}:
            errors.append(f"{t}: k values {sorted(ks)}, want 1-{PER_LESSON}")
    return errors


def main():
    bad = False
    for p in sys.argv[1:]:
        e = check(p)
        if e:
            bad = True
            print(f"{p}: {len(e)} problem(s)")
            for x in e[:60]:
                print("  " + x)
        else:
            print(f"{p}: check OK")
    sys.exit(1 if bad else 0)


if __name__ == "__main__":
    main()
