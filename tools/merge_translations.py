"""Merges content-work/out/<lang>.csv (tab,topic,n,text) into the bundled content CSVs as language columns."""
import csv, sys
BASE = 'app/src/main/assets/content/'
LANGS = ['hinglish', 'mr', 'gu']
COL = {'topics': 'title_{}', 'lessons': '{}', 'questions': 'why_{}'}
KEY = {'topics': lambda r: (r['id'], '0'), 'lessons': lambda r: (r['topic'], r['n']), 'questions': lambda r: (r['topic'], r['n'])}
tr = {l: {} for l in LANGS}
for l in LANGS:
    for r in csv.DictReader(open(f'content-work/out/{l}.csv', encoding='utf-8')):
        tr[l][(r['tab'], r['topic'], r['n'])] = r['text']
for tab in ['topics', 'lessons', 'questions']:
    rows = list(csv.DictReader(open(BASE + tab + '.csv', encoding='utf-8')))
    head = list(rows[0].keys())
    hi = COL[tab].format('hi')
    for l in ['hinglish', 'hi', 'mr', 'gu']:
        c = COL[tab].format(l)
        if c in head: head.remove(c)
    head += [COL[tab].format(l) for l in ['hinglish', 'hi', 'mr', 'gu']]
    missing = 0
    for r in rows:
        for l in LANGS:
            v = tr[l].get((tab,) + KEY[tab](r), '')
            if tab == 'lessons' and r['type'] == 'pattern': v = ''
            elif not v: missing += 1
            r[COL[tab].format(l)] = v
    with open(BASE + tab + '.csv', 'w', newline='', encoding='utf-8') as f:
        w = csv.DictWriter(f, head); w.writeheader(); w.writerows(rows)
    print(tab, len(rows), 'rows, missing', missing, head)
