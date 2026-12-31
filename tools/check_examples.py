"""Checks themed lesson examples (examples.csv, or one writer's part file content-work/v3/out/<theme>-<part>.csv).

Usage: python -I tools/check_examples.py FILE [FILE...]
A part file is checked against content-work/v3/in/lessons-<part>.json: every lesson needs 4 examples and one row per
pattern. The merged examples.csv is checked against the bundled lessons. Exits 1 on errors.

Every example's `ref` names the rule (its `n` in lessons.csv) it shows; the app puts it right after that rule. Each
rule needs exactly one example; an example left over (a lesson with fewer rules than examples) has an empty ref and
shows after the rules. The bundled lessons.csv itself is checked the same way, through its `rule` column.
"""
import csv
import json
import os
import re
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
CONTENT = os.path.join(ROOT, "app", "src", "main", "assets", "content")
HEADER = ["topic", "theme", "kind", "ref", "en", "hinglish", "hi", "mr", "gu"]
THEMES = {"kitchen", "tech", "interview", "science", "cricket", "college", "office", "movies", "travel", "money",
          "health", "village"}
EXAMPLES_PER_LESSON = 4
DEVANAGARI = re.compile(r"[ऀ-ॿ]")
GUJARATI = re.compile(r"[઀-૿]")


def lessons_from_bundle():
    pats = {}
    for r in csv.DictReader(open(os.path.join(CONTENT, "lessons.csv"), encoding="utf-8")):
        pats.setdefault(r["topic"], [])
        if r["type"] == "pattern" and "→" in r["en"] and "|" not in r["en"]:
            pats[r["topic"]].append(int(r["n"]))
    return pats


def rules_from_bundle():
    rules = {}
    for r in csv.DictReader(open(os.path.join(CONTENT, "lessons.csv"), encoding="utf-8")):
        rules.setdefault(r["topic"], [])
        if r["type"] == "rule":
            rules[r["topic"]].append(int(r["n"]))
    return rules


def check_rule_links(links, rules, label):
    """[links]: (topic, set key) -> list of refs ('' or a rule n). Every rule of the lesson exactly once."""
    errors = []
    for (topic, key), refs in links.items():
        want = rules.get(topic, [])
        for x in refs:
            if x and (not x.isdigit() or int(x) not in want):
                errors.append(f"{topic}/{key}: {label} {x!r} is not a rule of this lesson (rules {want})")
        got = [int(x) for x in refs if x.isdigit()]
        for n in want:
            c = got.count(n)
            if c != 1:
                errors.append(f"{topic}/{key}: rule {n} has {c} examples, want exactly 1")
    return errors


def check_lessons(path):
    rows = list(csv.DictReader(open(path, encoding="utf-8", newline="")))
    if not rows or "rule" not in rows[0]:
        return ["lessons.csv needs a rule column"]
    errors, links = [], {}
    for r in rows:
        if r["type"] == "example":
            links.setdefault((r["topic"], "lesson"), []).append(r["rule"].strip())
        elif r["rule"].strip():
            errors.append(f"{r['topic']}/{r['n']}: only an example has a rule")
    return errors + check_rule_links(links, rules_from_bundle(), "rule")


def lessons_from_part(path):
    m = re.search(r"-(\d+)\.csv$", path)
    if not m:
        return None
    data = json.load(open(os.path.join(ROOT, "content-work", "v3", "in", f"lessons-{m.group(1)}.json"), encoding="utf-8"))
    return {o["topic"]: [p["n"] for p in o["patterns"]] for o in data}


def check(path):
    if os.path.basename(path) == "lessons.csv":
        return check_lessons(path)
    errors = []
    links = {}
    rows = list(csv.reader(open(path, encoding="utf-8", newline="")))
    if not rows or rows[0] != HEADER:
        return [f"header must be {','.join(HEADER)}"]
    want = lessons_from_part(path) or lessons_from_bundle()
    seen = {}
    for i, raw in enumerate(rows[1:], start=2):
        if len(raw) != len(HEADER):
            errors.append(f"line {i}: {len(raw)} fields, want {len(HEADER)}")
            continue
        r = dict(zip(HEADER, (c.strip() for c in raw)))
        where = f"line {i} ({r['topic']}/{r['theme']}/{r['kind']})"
        if r["topic"] not in want:
            errors.append(f"{where}: unknown lesson")
            continue
        if r["theme"] not in THEMES:
            errors.append(f"{where}: unknown theme")
        en = r["en"]
        if not en or en[-1] not in ".!?":
            errors.append(f"{where}: English must end with . ! or ?")
        if len(en.split()) > 24:
            errors.append(f"{where}: English too long ({len(en.split())} words)")
        if "→" in en or "___" in en:
            errors.append(f"{where}: English must be a plain sentence")
        key = (r["topic"], r["theme"])
        s = seen.setdefault(key, {"example": 0, "pattern": set()})
        if r["kind"] == "example":
            s["example"] += 1
            links.setdefault(key[:1] + (r["theme"],), []).append(r["ref"])
            if not r["hinglish"] or not r["hinglish"].isascii():
                errors.append(f"{where}: hinglish must be ASCII and not empty")
            for col in ("hi", "mr"):
                if not DEVANAGARI.search(r[col]):
                    errors.append(f"{where}: {col} must be in Devanagari")
            if not GUJARATI.search(r["gu"]):
                errors.append(f"{where}: gu must be in Gujarati script")
        elif r["kind"] == "pattern":
            if not r["ref"].isdigit() or int(r["ref"]) not in want[r["topic"]]:
                errors.append(f"{where}: ref {r['ref']!r} is not a pattern of this lesson")
            else:
                s["pattern"].add(int(r["ref"]))
            if any(r[c] for c in ("hinglish", "hi", "mr", "gu")):
                errors.append(f"{where}: pattern rows have no translations")
        else:
            errors.append(f"{where}: kind must be example or pattern")
    themes = {t for (_, t) in seen}
    for theme in themes:
        for topic, pats in want.items():
            s = seen.get((topic, theme))
            if s is None:
                errors.append(f"{topic}/{theme}: missing")
                continue
            if s["example"] != EXAMPLES_PER_LESSON:
                errors.append(f"{topic}/{theme}: {s['example']} examples, want {EXAMPLES_PER_LESSON}")
            if s["pattern"] != set(pats):
                errors.append(f"{topic}/{theme}: pattern rows {sorted(s['pattern'])}, want {sorted(pats)}")
    return errors + check_rule_links(links, rules_from_bundle(), "ref")


def main():
    bad = False
    for path in sys.argv[1:]:
        errs = check(path)
        if errs:
            bad = True
            print(f"{path}: {len(errs)} problem(s)")
            for e in errs[:60]:
                print("  " + e)
        else:
            print(f"{path}: check OK")
    sys.exit(1 if bad else 0)


if __name__ == "__main__":
    main()
