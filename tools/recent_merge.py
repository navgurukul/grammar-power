"""Merges new recent-events questions into the sheet's `recent` tab, drops old ones, and checks the result.

    python -I tools/recent_merge.py --current current.csv --new new.json --out merged.csv [--today 2026-12-16]

current.csv: the published `recent` tab as it is now (may be empty or missing).
new.json: a list of new questions, each
  {"topic": "present-perfect", "date": "2026-12-02", "difficulty": 2, "question": "...", "options": ["...", "..."],
   "answer": "B", "why": "...", "wrong": {"A": "..."},
   "tr": {"hinglish": {"why": "...", "wrong": {"A": "..."}}, "hi": {...}, "mr": {...}, "gu": {...}}}
Numbers are never reused (learners' progress is saved against topic + n): a run on day D numbers its rows
1001 + 10 * (days from 2026-12-01 to D) + 0..9 per topic, so later runs always use higher numbers. At most 10 new
rows per topic per run.
Rows whose date is more than --keep-days (default 60) before today are dropped. The merged file is checked with
tools/check_content.py rules; the exit code is 1 if anything is wrong, and nothing should be written to the sheet then.
"""
import argparse, csv, datetime, json, os, sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import check_content as cc  # noqa: E402

LANGS = cc.LANGS


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument('--current', required=True)
    ap.add_argument('--new', required=True)
    ap.add_argument('--out', required=True)
    ap.add_argument('--today', default=datetime.date.today().isoformat())
    ap.add_argument('--keep-days', type=int, default=60)
    a = ap.parse_args()

    cur = list(csv.DictReader(open(a.current, encoding='utf-8'))) if os.path.exists(a.current) and os.path.getsize(a.current) else []
    new = json.load(open(a.new, encoding='utf-8'))
    used = {f"{r['topic']}#{r['n']}" for r in cur}
    base = 1001 + 10 * (datetime.date.fromisoformat(a.today) - datetime.date(2026, 12, 1)).days
    cutoff = (datetime.date.fromisoformat(a.today) - datetime.timedelta(days=a.keep_days)).isoformat()
    kept = [r for r in cur if r.get('date', '') >= cutoff]
    dropped = len(cur) - len(kept)

    def next_n(topic):
        n = base
        while f'{topic}#{n}' in used: n += 1
        if n >= base + 10: sys.exit(f'more than 10 new rows for {topic} in one run')
        used.add(f'{topic}#{n}')
        return n

    added = []
    for q in new:
        r = {h: '' for h in cc.RECENT_HEAD}
        r.update(topic=q['topic'], n=next_n(q['topic']), question=q['question'], answer=q['answer'].upper(), why=q['why'],
                 theme='recent', difficulty=q.get('difficulty', 2), date=q['date'])
        for i, x in enumerate('abcd'):
            r['option_' + x] = q['options'][i] if i < len(q['options']) else ''
            r['wrong_' + x] = (q.get('wrong') or {}).get(x.upper(), '')
        for l in LANGS:
            t = (q.get('tr') or {}).get(l) or {}
            r['why_' + l] = t.get('why', '')
            for x in 'abcd':
                r[f'wrong_{x}_{l}'] = (t.get('wrong') or {}).get(x.upper(), '')
        added.append(r)

    rows = kept + added
    with open(a.out, 'w', encoding='utf-8', newline='') as f:
        w = csv.DictWriter(f, fieldnames=cc.RECENT_HEAD, lineterminator='\n', extrasaction='ignore')
        w.writeheader()
        w.writerows(rows)
    _, errs, warns = cc.check_recent(a.out, a.today)
    for x in warns: print('warn:', x)
    for x in errs: print('ERROR:', x)
    by_topic = {}
    for r in added: by_topic[r['topic']] = by_topic.get(r['topic'], 0) + 1
    print(json.dumps({'kept': len(kept), 'dropped': dropped, 'added': len(added), 'total': len(rows),
                      'added_by_topic': by_topic, 'errors': len(errs)}, ensure_ascii=False))
    if errs:
        sys.exit(1)


if __name__ == '__main__':
    main()
