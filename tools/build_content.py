"""Builds the app's bundled content (app/src/main/assets/content/*.csv) from the work files in content-work/v2.

    python -I tools/check_content.py   # first: 0 errors
    python -I tools/build_content.py   # writes the CSVs; then run the unit tests (ContentTest checks every row)

Inputs: content-work/v2/plan.json (levels, themes, topic order), en/<topic>.json, tr/<lang>/<topic>.json,
themes.csv, recent.csv (optional), gids.json (the sheet's tab gids, once the tabs exist). A topic without an
English file keeps its current rows. The same CSVs are what goes into the Google Sheet (tools/push_sheet.py).

Tabs written:
  index, topics, lessons      as before (levels 1-6, 48 topics)
  questions                   the original 15 per lesson, every language inline, plus theme/difficulty/wrong_*
  bank                        the themed questions (English); their translations are in tr_<lang>
  tr_hinglish, tr_hi, ...     topic, n, why, wrong_a..wrong_d for the bank, one tab per language
  recent                      recent-events questions, every language inline (refreshed every 15 days)
  themes, placement
"""
import csv, io, json, os, sys

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..')
V2 = os.path.join(ROOT, 'content-work', 'v2')
OUT = os.path.join(ROOT, 'app', 'src', 'main', 'assets', 'content')
LANGS = ['hinglish', 'hi', 'mr', 'gu']
L4 = 'abcd'


def rows(name):
    p = os.path.join(OUT, name)
    return list(csv.DictReader(open(p, encoding='utf-8'))) if os.path.exists(p) else []


def load(path):
    return json.load(open(path, encoding='utf-8')) if os.path.exists(path) else None


def write(name, head, data):
    buf = io.StringIO()
    w = csv.writer(buf, lineterminator='\n')
    w.writerow(head)
    for r in data:
        row = [r.get(h, '') if isinstance(r, dict) else r[i] for i, h in enumerate(head)]
        # One row per line: the app reads a lesson's rows of the bundled copy line by line (ContentRepo.keepTopics).
        bad = [c for c in row if isinstance(c, str) and ('\n' in c or '\r' in c)]
        if bad:
            sys.exit(f'{name}: a cell has a line break, which the app can\'t read: {bad[0][:80]!r}')
        w.writerow(row)
    open(os.path.join(OUT, name), 'w', encoding='utf-8', newline='').write(buf.getvalue())
    print(f'{name}: {len(data)} rows')


def main():
    plan = load(os.path.join(V2, 'plan.json'))
    gids = load(os.path.join(V2, 'gids.json')) or {}
    old_topics = {r['id']: r for r in rows('topics.csv')}
    old_lessons = [r for r in rows('lessons.csv')]
    old_qs = [r for r in rows('questions.csv')]
    old_place = rows('placement.csv')

    topics, lessons, questions, bank, placement = [], [], [], [], []
    tr_rows = {l: [] for l in LANGS}
    for order, pt in enumerate(plan['topics'], start=1):
        tid = pt['id']
        en = load(os.path.join(V2, 'en', tid + '.json'))
        tr = {l: load(os.path.join(V2, 'tr', l, tid + '.json')) or {} for l in LANGS}
        old = old_topics.get(tid)
        if en is None and old is None:
            print(f'skip {tid}: no content yet'); continue
        t = {'id': tid, 'level': pt['level'], 'order': order, 'show': 'yes'}
        meta = (en or {}).get('topic') or {}
        t['title'] = meta.get('title') or (old or {}).get('title') or pt.get('title')
        t['summary'] = meta.get('summary') or (old or {}).get('summary') or pt.get('summary')
        for l in LANGS:
            t['title_' + l] = tr[l].get('title') or (old or {}).get('title_' + l, '')
        topics.append(t)

        if en is None:  # not rewritten yet: keep what ships today
            lessons += [r for r in old_lessons if r['topic'] == tid]
            questions += [r for r in old_qs if r['topic'] == tid]
            continue
        for b in en['lesson']:
            r = {'topic': tid, 'n': b['n'], 'type': b['type'], 'en': b['en']}
            for l in LANGS:
                r[l] = (tr[l].get('lesson') or {}).get(str(b['n']), '')
            lessons.append(r)
        for q in en['questions']:
            opts = q['options']
            r = {'topic': tid, 'n': q['n'], 'question': q['question'], 'answer': q['answer'], 'why': q['why'],
                 'theme': q.get('theme', ''), 'difficulty': q.get('difficulty', 2)}
            for i, x in enumerate(L4):
                r['option_' + x] = opts[i] if i < len(opts) else ''
                r['wrong_' + x] = (q.get('wrong') or {}).get(x.upper(), '') if i < len(opts) else ''
            original = not pt.get('new') and q['n'] <= 15
            for l in LANGS:
                e = (tr[l].get('questions') or {}).get(str(q['n'])) or {}
                if original:
                    r['why_' + l] = e.get('why', '')
                    for x in L4:
                        r[f'wrong_{x}_{l}'] = (e.get('wrong') or {}).get(x.upper(), '')
                else:
                    tr_rows[l].append({'topic': tid, 'n': q['n'], 'why': e.get('why', ''),
                                       **{'wrong_' + x: (e.get('wrong') or {}).get(x.upper(), '') for x in L4}})
            (questions if original else bank).append(r)

    # Level test: keep the hand-picked rows; for a level without any, take a medium question from 4 of its lessons.
    placement = [r for r in old_place]
    have = {int(r['level']) for r in placement}
    by_topic = {}
    for r in questions + bank:
        by_topic.setdefault(r['topic'], []).append(r)
    for lv in plan['levels']:
        if lv['n'] in have: continue
        for t in [t for t in topics if t['level'] == lv['n']][:4]:
            pick = next((r for r in by_topic.get(t['id'], []) if int(r['difficulty']) == 2 and '___' in r['question']), None) \
                or next(iter(by_topic.get(t['id'], [])), None)
            if pick: placement.append({'level': lv['n'], 'topic': t['id'], 'n': pick['n']})

    tabs = ['topics', 'lessons', 'questions', 'placement', 'bank', 'recent', 'themes'] + ['tr_' + l for l in LANGS] + ['verbs', 'words']
    about = {'topics': 'Lessons: one row each', 'lessons': 'Lesson text', 'questions': 'Practice questions (the first 15 per lesson)',
             'placement': 'Level test questions', 'bank': 'More practice questions, by interest theme (English)',
             'recent': 'Recent-events questions, refreshed every 15 days', 'themes': 'Interest themes',
             'verbs': 'Look up: verb forms (go, went, gone) with meanings', 'words': 'Look up: confused word pairs and common mistakes',
             **{'tr_' + l: f'Explanations of the bank questions in {n}' for l, n in zip(LANGS, ['Hinglish', 'Hindi', 'Marathi', 'Gujarati'])}}
    index = [{'key': lv['n'], 'name': lv['name'], 'description': lv['description']} for lv in plan['levels']]
    index += [{'key': k, 'description': about[k], 'gid': gids.get(k, '')} for k in tabs]
    write('index.csv', ['key', 'name', 'description', 'gid', 'url'], index)
    write('topics.csv', ['id', 'level', 'order', 'title', 'summary', 'show'] + ['title_' + l for l in LANGS], topics)
    write('lessons.csv', ['topic', 'n', 'type', 'en'] + LANGS, lessons)
    qhead = ['topic', 'n', 'question'] + ['option_' + x for x in L4] + ['answer', 'why'] + ['why_' + l for l in LANGS] \
        + ['theme', 'difficulty'] + ['wrong_' + x for x in L4] + [f'wrong_{x}_{l}' for l in LANGS for x in L4]
    write('questions.csv', qhead, questions)
    write('bank.csv', ['topic', 'n', 'theme', 'difficulty', 'question'] + ['option_' + x for x in L4] + ['answer', 'why'] + ['wrong_' + x for x in L4], bank)
    for l in LANGS:
        write(f'tr_{l}.csv', ['topic', 'n', 'why'] + ['wrong_' + x for x in L4], tr_rows[l])
    write('placement.csv', ['level', 'topic', 'n'], placement)
    themes = list(csv.reader(open(os.path.join(V2, 'themes.csv'), encoding='utf-8')))
    write('themes.csv', themes[0], themes[1:])
    rec = os.path.join(V2, 'recent.csv')
    if os.path.exists(rec):
        r = list(csv.reader(open(rec, encoding='utf-8')))
        write('recent.csv', r[0], r[1:])
    elif not os.path.exists(os.path.join(OUT, 'recent.csv')):
        write('recent.csv', qhead + ['date'], [])
    # Look up tab: verb forms and word notes, every language inline (small tabs).
    verbs = load(os.path.join(V2, 'ref', 'verbs.json'))
    if verbs is not None:
        write('verbs.csv', ['base', 'past', 'pp', 'ing', 's', 'group', 'example'] + ['meaning_' + l for l in LANGS],
              [{**v, **{'meaning_' + l: v.get(l, '') for l in LANGS}} for v in verbs])
    words = load(os.path.join(V2, 'ref', 'words.json'))
    if words is not None:
        write('words.csv', ['id', 'kind', 'title', 'wrong', 'right', 'explain', 'examples', 'topic', 'show'] + ['explain_' + l for l in LANGS],
              [{**w, 'examples': ' | '.join(w.get('examples') or []), 'show': 'yes'} for w in words])
    print(f'{len(topics)} topics, {len(questions) + len(bank)} questions')


if __name__ == '__main__':
    main()
