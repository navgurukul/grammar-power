"""Checks the content work files in content-work/v2 before they become CSVs.

    python -I tools/check_content.py                 # every topic, English and translations
    python -I tools/check_content.py present-simple  # one or more topics
    python -I tools/check_content.py --en            # English only

English: content-work/v2/en/<topic>.json      {"id", "topic"?, "lesson": [...], "questions": [...]}
Translations: content-work/v2/tr/<lang>/<topic>.json   {"title", "summary", "lesson": {n: text}, "questions": {n: {"why", "wrong": {A: text}}}}
Errors stop a build; warnings are worth a look. Rules come from store/content-style.md.
"""
import json, os, re, sys

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..')
V2 = os.path.join(ROOT, 'content-work', 'v2')
PLAN = json.load(open(os.path.join(V2, 'plan.json'), encoding='utf-8'))
THEMES = set(PLAN['themes'])
LANGS = ['hinglish', 'hi', 'mr', 'gu']
TYPES = {'rule', 'pattern', 'example', 'tip'}
PER_THEME = 8

JARGON = re.compile(r'\bV[1-3]\b|\bV-?ing\b|base form|past participle|auxiliary|\bSubject\s*\+|\+\s*object\b|\bObj\b', re.I)
SCOLD = re.compile(r'\b(wrong|incorrect|galat)\b|^(no|oops)\b|गलत|ग़लत|चूक|ખોટું', re.I)
DEVANAGARI = re.compile(r'[ऀ-ॿ]')
GUJARATI = re.compile(r'[઀-૿]')


def words(s):
    return re.findall(r"[A-Za-z0-9'’-]+", s)


def check_question(q, plan, where, errs, warns):
    n = q.get('n')
    text = (q.get('question') or '').strip()
    opts = [o.strip() for o in q.get('options') or []]
    ans = (q.get('answer') or '').strip().upper()
    if not text: errs.append(f'{where}: empty question')
    if not 2 <= len(opts) <= 4 or any(not o for o in opts): errs.append(f'{where}: needs 2-4 non-empty options')
    if len(set(o.lower() for o in opts)) != len(opts): errs.append(f'{where}: options repeat')
    if len(opts) == 2 and '___' not in text: errs.append(f'{where}: 2 options only for fill-in-the-blank')
    if len(ans) != 1 or not 'A' <= ans <= 'D' or ord(ans) - 65 >= len(opts): errs.append(f'{where}: answer {ans!r}'); return None
    if text.count('___') > 1: errs.append(f'{where}: more than one blank')
    if '__' in text.replace('___', ''): errs.append(f'{where}: blank must be exactly ___')
    if text.startswith('Which word is wrong?'):
        sent = text[len('Which word is wrong?'):]
        for o in opts:
            if o.lower() not in sent.lower(): errs.append(f'{where}: option {o!r} not in the sentence')
    elif text.startswith('Choose the correct sentence') and text != 'Choose the correct sentence.':
        errs.append(f'{where}: write exactly "Choose the correct sentence."')
    nw = len(words(text.replace('Which word is wrong?', '')))
    if nw > 22: warns.append(f'{where}: question has {nw} words')
    th = q.get('theme', '')
    if n > 15 or plan.get('new'):
        if th not in THEMES and th != 'recent': errs.append(f'{where}: theme {th!r}')
    if q.get('difficulty') not in (1, 2, 3): errs.append(f'{where}: difficulty must be 1, 2 or 3')
    why = (q.get('why') or '').strip()
    if not why: errs.append(f'{where}: why')
    if len(words(why)) > 32: warns.append(f'{where}: why has {len(words(why))} words')
    if JARGON.search(why): errs.append(f'{where}: jargon in why: {why}')
    wrong = q.get('wrong') or {}
    letters = [chr(65 + i) for i in range(len(opts))]
    for L in letters:
        w = (wrong.get(L) or '').strip()
        if L == ans:
            if w: errs.append(f'{where}: wrong.{L} is the right answer, leave it out')
            continue
        if not w:
            errs.append(f'{where}: wrong.{L} missing'); continue
        if JARGON.search(w): errs.append(f'{where}: jargon in wrong.{L}: {w}')
        if SCOLD.search(w): errs.append(f'{where}: scolding word in wrong.{L}: {w}')
        nw = len(words(w))
        if nw > 28: warns.append(f'{where}: wrong.{L} has {nw} words')
        if nw < 4: warns.append(f'{where}: wrong.{L} is very short')
    for L in wrong:
        if L not in letters: errs.append(f'{where}: wrong.{L} has no option')

    return ans


def check_en(tid, plan, errs, warns):
    path = os.path.join(V2, 'en', tid + '.json')
    if not os.path.exists(path):
        errs.append(f'{tid}: no English file'); return None
    try:
        d = json.load(open(path, encoding='utf-8'))
    except Exception as e:
        errs.append(f'{tid}: bad JSON: {e}'); return None
    if plan.get('new'):
        t = d.get('topic') or {}
        if not t.get('title') or not t.get('summary'):
            errs.append(f'{tid}: new topic needs topic.title and topic.summary')
    lesson = d.get('lesson') or []
    kinds = [b.get('type') for b in lesson]
    for want, lo, hi in (('rule', 2, 5), ('pattern', 1, 3), ('example', 3, 6), ('tip', 1, 3)):
        c = kinds.count(want)
        if not lo <= c <= hi: warns.append(f'{tid}: lesson has {c} {want} blocks (want {lo}-{hi})')
    ns = [b.get('n') for b in lesson]
    if ns != list(range(1, len(lesson) + 1)): errs.append(f'{tid}: lesson n must be 1..{len(lesson)} in order')
    for b in lesson:
        en = b.get('en', '')
        if b.get('type') not in TYPES or not en.strip(): errs.append(f'{tid} lesson {b.get("n")}: type or text')
        if JARGON.search(en): errs.append(f'{tid} lesson {b.get("n")}: jargon/formula: {en}')
        if b.get('type') == 'pattern' and '→' not in en: warns.append(f'{tid} lesson {b.get("n")}: pattern without → example')
        if b.get('type') in ('rule', 'tip') and len(en) > 330: warns.append(f'{tid} lesson {b.get("n")}: long ({len(en)} chars)')

    qs = d.get('questions') or []
    seen_n, seen_q, themes = set(), set(), {}
    answer_pos = [0, 0, 0, 0]
    for q in qs:
        n = q.get('n'); where = f'{tid}#{n}'
        if not isinstance(n, int) or n < 1: errs.append(f'{where}: n'); continue
        if n in seen_n: errs.append(f'{where}: duplicate n')
        seen_n.add(n)
        text = (q.get('question') or '').strip()
        opts = [o.strip() for o in q.get('options') or []]
        key = re.sub(r'\W+', ' ', text.lower()) + '|' + '|'.join(sorted(o.lower() for o in opts))
        if key in seen_q: errs.append(f'{where}: duplicate question')
        seen_q.add(key)
        themes[q.get('theme', '')] = themes.get(q.get('theme', ''), 0) + 1
        ans = check_question(q, plan, where, errs, warns)
        if ans: answer_pos[ord(ans) - 65] += 1
    if not plan.get('new'):
        import csv
        old = {int(r['n']): r for r in csv.DictReader(open(os.path.join(ROOT, 'app/src/main/assets/content/questions.csv'), encoding='utf-8')) if r['topic'] == tid}
        for q in qs:
            r = old.get(q.get('n'))
            if not r: continue
            was = (r['question'].strip(), [r['option_' + x].strip() for x in 'abcd' if r['option_' + x].strip()], r['answer'].strip())
            now = ((q.get('question') or '').strip(), [o.strip() for o in q.get('options') or []], (q.get('answer') or '').strip())
            if was[0] != now[0] or was[2] != now[2] or [o for o in was[1]] != now[1]:
                warns.append(f'{tid}#{q["n"]}: original question changed (fine only to fix a real error)')
    if plan.get('new'):
        if any(n > 999 for n in seen_n): errs.append(f'{tid}: n over 999')
    else:
        orig = [n for n in seen_n if n <= 15]
        if sorted(orig) != list(range(1, 16)): errs.append(f'{tid}: originals 1-15 must all be there')
    for th in PLAN['themes']:
        if themes.get(th, 0) < PER_THEME: errs.append(f'{tid}: theme {th} has {themes.get(th, 0)} questions (want {PER_THEME})')
    total = sum(answer_pos)
    if total and max(answer_pos) > 0.45 * total: warns.append(f'{tid}: answers bunch on one letter {answer_pos}')
    return d


def script_check(s, where, lang, errs):
    if not s.strip(): errs.append(f'{where}: empty'); return
    if lang == 'hinglish':
        if any(ord(ch) > 0x24FF for ch in s): errs.append(f'{where}: Hinglish must use English letters: {s[:60]}')
    elif lang in ('hi', 'mr'):
        if not DEVANAGARI.search(s): errs.append(f'{where}: no Devanagari')
    elif lang == 'gu':
        if not GUJARATI.search(s): errs.append(f'{where}: no Gujarati script')
    if JARGON.search(s): errs.append(f'{where}: jargon: {s[:80]}')


def check_tr_entry(where, lang, q, e, errs, warns):
    script_check(e.get('why', ''), where + ' why', lang, errs)
    wrong = e.get('wrong') or {}
    for L, w in (q.get('wrong') or {}).items():
        if not w.strip(): continue
        if not (wrong.get(L) or '').strip(): errs.append(f'{where}: wrong.{L} missing'); continue
        script_check(wrong[L], f'{where} wrong.{L}', lang, errs)
        if SCOLD.search(wrong[L]): warns.append(f'{where}: scolding word in wrong.{L}')
    for L, w in wrong.items():
        if w.strip() and L not in (q.get('wrong') or {}): errs.append(f'{where}: wrong.{L} is not a wrong option')
    # English words in quotes should survive translation.
    for quoted in re.findall(r"(?<![A-Za-z])'([A-Za-z](?:[A-Za-z -]|'(?=[A-Za-z])){1,30})'(?![A-Za-z])", q.get('why', '')):
        if quoted not in e.get('why', ''): warns.append(f'{where}: why lost the English {quoted!r}'); break


def check_tr(tid, d, lang, errs, warns, plan):
    path = os.path.join(V2, 'tr', lang, tid + '.json')
    if not os.path.exists(path):
        errs.append(f'{tid} {lang}: no translation file'); return
    try:
        t = json.load(open(path, encoding='utf-8'))
    except Exception as e:
        errs.append(f'{tid} {lang}: bad JSON: {e}'); return

    def script_ok(s, where):
        script_check(s, where, lang, errs)

    if plan.get('new') or t.get('title'):
        script_ok(t.get('title', ''), f'{tid} {lang} title')
    lesson = t.get('lesson') or {}
    for b in d.get('lesson') or []:
        s = lesson.get(str(b['n']))
        if s is None: errs.append(f'{tid} {lang} lesson {b["n"]}: missing'); continue
        script_ok(s, f'{tid} {lang} lesson {b["n"]}')
    tq = t.get('questions') or {}
    for q in d.get('questions') or []:
        n = str(q['n']); where = f'{tid}#{n} {lang}'
        e = tq.get(n)
        if e is None: errs.append(f'{where}: missing'); continue
        check_tr_entry(where, lang, q, e, errs, warns)

RECENT_HEAD = ['topic', 'n', 'question', 'option_a', 'option_b', 'option_c', 'option_d', 'answer', 'why'] + \
    ['why_' + l for l in LANGS] + ['theme', 'difficulty', 'wrong_a', 'wrong_b', 'wrong_c', 'wrong_d'] + \
    [f'wrong_{x}_{l}' for l in LANGS for x in 'abcd'] + ['date']


def check_recent(path, today=None):
    """Recent-events rows (recent.csv): the same rules as other questions, every language inline, n >= 1001, a date."""
    import csv, datetime
    errs, warns = [], []
    plans = {t['id']: t for t in PLAN['topics']}
    rows = list(csv.DictReader(open(path, encoding='utf-8')))
    head = list(rows[0].keys()) if rows else RECENT_HEAD
    for h in RECENT_HEAD:
        if h not in head: errs.append(f'recent: missing column {h}')
    today = today or datetime.date.today().isoformat()
    seen = set()
    for r in rows:
        tid, n = r.get('topic', ''), r.get('n', '')
        where = f'recent {tid}#{n}'
        if tid not in plans: errs.append(f'{where}: unknown topic'); continue
        if not n.isdigit() or int(n) < 1001: errs.append(f'{where}: n must be 1001 or more'); continue
        if (tid, n) in seen: errs.append(f'{where}: duplicate n')
        seen.add((tid, n))
        if r.get('theme') != 'recent': errs.append(f'{where}: theme must be recent')
        if not re.match(r'^\d{4}-\d{2}-\d{2}$', r.get('date', '')) or r['date'] > today: errs.append(f'{where}: date {r.get("date")!r}')
        opts = [r.get('option_' + x, '').strip() for x in 'abcd']
        count = max([i + 1 for i, o in enumerate(opts) if o] or [0])
        letters = 'ABCD'[:count]
        q = {'n': int(n), 'theme': 'recent', 'difficulty': int(r['difficulty']) if r.get('difficulty', '').isdigit() else 0,
             'question': r.get('question', ''), 'options': opts[:count], 'answer': r.get('answer', ''), 'why': r.get('why', ''),
             'wrong': {L: r.get('wrong_' + L.lower(), '') for L in letters if r.get('wrong_' + L.lower(), '').strip()}}
        check_question(q, dict(plans[tid], new=True), where, errs, warns)
        for l in LANGS:
            tr = {'why': r.get('why_' + l, ''), 'wrong': {L: r.get(f'wrong_{L.lower()}_{l}', '') for L in q['wrong']}}
            check_tr_entry(f'{where} {l}', l, q, tr, errs, warns)
    return rows, errs, warns


def main():
    if '--recent' in sys.argv:
        path = sys.argv[sys.argv.index('--recent') + 1]
        rows, errs, warns = check_recent(path)
        for w in warns: print('warn:', w)
        for e in errs: print('ERROR:', e)
        print(f'{len(rows)} recent rows: {len(errs)} errors, {len(warns)} warnings')
        sys.exit(1 if errs else 0)
    args = [a for a in sys.argv[1:] if not a.startswith('--')]
    en_only = '--en' in sys.argv
    langs = [a[2:] for a in sys.argv[1:] if a[2:] in LANGS] or LANGS
    plans = {t['id']: t for t in PLAN['topics']}
    ids = args or [t['id'] for t in PLAN['topics']]
    errs, warns = [], []
    for tid in ids:
        if tid not in plans: errs.append(f'{tid}: not in plan.json'); continue
        d = check_en(tid, plans[tid], errs, warns)
        if d and not en_only:
            for lang in langs:
                check_tr(tid, d, lang, errs, warns, plans[tid])
    for w in warns: print('warn:', w)
    for e in errs: print('ERROR:', e)
    print(f'{len(ids)} topics: {len(errs)} errors, {len(warns)} warnings')
    sys.exit(1 if errs else 0)


if __name__ == '__main__':
    main()
