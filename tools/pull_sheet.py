"""Copies the published Google Sheet into app/src/main/assets/content/, the lessons that ship inside the app.

Run before a release so a new install works offline with the latest lessons:
    python tools/pull_sheet.py            # writes the CSVs
    python tools/pull_sheet.py --check    # only reports differences
The index address is contentUrl in gradle.properties; every other tab is found by its gid in the index tab.
Then run the unit tests (ContentTest checks every row).
"""
import csv, io, os, re, sys, urllib.request

BASE = 'app/src/main/assets/content/'
TABS = ['topics', 'lessons', 'questions', 'placement']
# Added in app 1.2; a sheet without them still works.
OPTIONAL = ['bank', 'recent', 'themes', 'tr_hinglish', 'tr_hi', 'tr_mr', 'tr_gu']


def get(url):
    with urllib.request.urlopen(urllib.request.Request(url, headers={'User-Agent': 'grammar-power-build'}), timeout=60) as r:
        text = r.read().decode('utf-8')
    if text.lstrip().startswith('<'):
        sys.exit(f'{url} returned a web page, not CSV: is the sheet still published?')
    return text.replace('\r\n', '\n')


def main():
    props = open('gradle.properties', encoding='utf-8').read()
    m = re.search(r'^contentUrl=(.+)$', props, re.M)
    if not m:
        sys.exit('contentUrl is not set in gradle.properties')
    index_url = m.group(1).strip()
    files = {'index.csv': get(index_url)}
    rows = {r['key']: r for r in csv.DictReader(io.StringIO(files['index.csv']))}
    for tab in TABS + OPTIONAL:
        r = rows.get(tab)
        if r is None and tab in OPTIONAL:
            print(f'{tab}: not in the sheet yet, kept as is'); continue
        r = r or sys.exit(f'index tab has no row for {tab}')
        url = r.get('url') or re.sub(r'gid=\d+', 'gid=' + r['gid'], index_url)
        files[tab + '.csv'] = get(url)
    check = '--check' in sys.argv
    changed = 0
    for name, text in files.items():
        old = open(BASE + name, encoding='utf-8').read().replace('\r\n', '\n') if os.path.exists(BASE + name) else ''
        new_rows = list(csv.reader(io.StringIO(text)))
        old_rows = list(csv.reader(io.StringIO(old)))
        if new_rows != old_rows:
            changed += 1
            print(f'{name}: {len(old_rows) - 1} -> {len(new_rows) - 1} rows, differs')
            if not check:
                with open(BASE + name, 'w', newline='', encoding='utf-8') as f:
                    csv.writer(f, lineterminator='\n').writerows(new_rows)
        else:
            print(f'{name}: same ({len(new_rows) - 1} rows)')
    print('no changes' if not changed else ('differences found' if check else 'updated'))


if __name__ == '__main__':
    main()
