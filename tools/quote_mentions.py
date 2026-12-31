"""Put quote marks around words and phrases an explanation talks about (not uses).

    python -I tools/quote_mentions.py dump <topic>             lines to review, one per row
    python -I tools/quote_mentions.py apply <topic> <patch.json>
    python -I tools/quote_mentions.py propagate <before-dir> [<topic> ...]   copy new quotes into the translations

dump keys: L<n> lesson block, Q<n>.why, Q<n>.<letter> (wrong-option note). A patch is {"key": "new text"}.
apply refuses any change other than adding ' marks, so wording can't drift. The app shows quoted words in
colour and bold (ui/LessonDeck.kt emphasise), so learners see at once which words are being talked about.
"""
import json, re, sys
from pathlib import Path

sys.stdout.reconfigure(encoding='utf-8')
ROOT = Path(__file__).resolve().parent.parent / 'content-work' / 'v2'
LANGS = ['hinglish', 'hi', 'mr', 'gu']


def load(p):
    return json.loads(p.read_text(encoding='utf-8'))


def save(p, data):
    p.write_text(json.dumps(data, ensure_ascii=False, indent=1) + '\n', encoding='utf-8')


def lines(en):
    for b in en['lesson']:
        yield f"L{b['n']}", b['en']
    for q in en['questions']:
        yield f"Q{q['n']}.why", q['why']
        for k, v in q.get('wrong', {}).items():
            yield f"Q{q['n']}.{k}", v


def only_quotes_added(old, new):
    i = 0
    for ch in new:
        if i < len(old) and ch == old[i]:
            i += 1
        elif ch != "'":
            return False
    return i == len(old)


def dump(topic):
    en = load(ROOT / 'en' / f'{topic}.json')
    for b in en['lesson']:
        print(f"L{b['n']} [{b['type']}]\t{b['en']}")
    for q in en['questions']:
        opts = ' | '.join(f"{chr(65 + i)}) {o}" for i, o in enumerate(q['options']))
        print(f"\nQ{q['n']} question: {q['question']}   options: {opts}   answer: {q['answer']}")
        print(f"Q{q['n']}.why\t{q['why']}")
        for k, v in q.get('wrong', {}).items():
            print(f"Q{q['n']}.{k}\t{v}")


def setline(en, key, text):
    if key.startswith('L'):
        b = next(b for b in en['lesson'] if b['n'] == int(key[1:]))
        b['en'] = text
        return
    n, f = key[1:].split('.')
    q = next(q for q in en['questions'] if q['n'] == int(n))
    if f == 'why':
        q['why'] = text
    else:
        q['wrong'][f] = text


def apply(topic, patch_path):
    p = ROOT / 'en' / f'{topic}.json'
    en = load(p)
    old = dict(lines(en))
    patch = load(Path(patch_path))
    bad = []
    for key, text in patch.items():
        if key not in old:
            bad.append(f'{key}: no such line')
        elif not only_quotes_added(old[key], text):
            bad.append(f"{key}: changes more than quote marks\n  old: {old[key]}\n  new: {text}")
        elif text.count("'") % 2 and old[key].count("'") % 2 == 0:
            bad.append(f'{key}: odd number of quote marks')
    if bad:
        print('\n'.join(bad))
        sys.exit(1)
    for key, text in patch.items():
        setline(en, key, text)
    save(p, en)
    print(f'{topic}: {len(patch)} lines updated')


QUOTED = re.compile(r"(?<![\w])'((?:[^'\n]|(?<=\w)'(?=\w)){1,60})'(?![\w])")


def quoted(text):
    return [m.group(1) for m in QUOTED.finditer(text)]


def wrap(text, phrase, limit):
    """Quote the first [limit] unquoted whole-word copies of phrase in text. Returns (text, found).
    Later copies are usually in an example sentence, which stays unquoted, as in the English."""
    spans = [m.span() for m in QUOTED.finditer(text)]
    out, at, found, done = [], 0, False, 0
    pat = rf"(?<![\w']){re.escape(phrase)}(?![\w'])"
    flags = 0 if re.search(pat, text) or any(q == phrase for q in quoted(text)) else re.IGNORECASE
    for m in re.finditer(pat, text, flags):
        found = True
        if any(s <= m.start() < e for s, e in spans) or done >= limit:
            continue  # already inside quotes, or enough quoted
        out.append(text[at:m.start()] + "'" + m.group(0) + "'")
        at = m.end()
        done += 1
    out.append(text[at:])
    return ''.join(out), found or any(q.lower() == phrase.lower() for q in quoted(text))


def propagate(topics, before_dir):
    """For each English line, quotes that are new since the snapshot in before_dir go into the translations."""
    missed = 0
    for topic in topics:
        en = load(ROOT / 'en' / f'{topic}.json')
        bp = Path(before_dir) / f'{topic}.json'
        if not bp.exists():
            continue
        before = load(bp)
        old = dict(lines(before))
        new = {k: v for k, v in lines(en) if old.get(k) != v}
        if not new:
            continue
        for lang in LANGS:
            tp = ROOT / 'tr' / lang / f'{topic}.json'
            if not tp.exists():
                continue
            tr = load(tp)
            for key, text in new.items():
                was = quoted(old.get(key, ''))
                now = quoted(text)
                added = {q: now.count(q) - was.count(q) for q in now if now.count(q) > was.count(q)}
                if key.startswith('L'):
                    t = tr['lesson'].get(key[1:])
                else:
                    n, f = key[1:].split('.')
                    qq = tr['questions'].get(n, {})
                    t = qq.get('why') if f == 'why' else qq.get('wrong', {}).get(f)
                if not t:
                    continue
                for phrase in sorted(added, key=len, reverse=True):
                    t, found = wrap(t, phrase, added[phrase])
                    if not found:
                        missed += 1
                if key.startswith('L'):
                    tr['lesson'][key[1:]] = t
                elif f == 'why':
                    tr['questions'][n]['why'] = t
                else:
                    tr['questions'][n]['wrong'][f] = t
            save(tp, tr)
    print(f'{missed} quoted phrases not found word for word in a translation (translated there; fine)')


if __name__ == '__main__':
    cmd = sys.argv[1]
    if cmd == 'dump':
        dump(sys.argv[2])
    elif cmd == 'apply':
        apply(sys.argv[2], sys.argv[3])
    elif cmd == 'propagate':
        args = sys.argv[2:]
        ref = args.pop(0)  # folder holding the English files from before the quote pass
        topics = args or [p.stem for p in sorted((ROOT / 'en').glob('*.json'))]
        propagate(topics, ref)
