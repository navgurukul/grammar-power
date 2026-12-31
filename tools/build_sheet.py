"""Builds store/grammar-power-content.xlsx from the bundled CSVs: the file imported into the Google Sheet.

The sheet is the source of truth once it exists; this is only for creating it (or rebuilding it from scratch).
"""
import csv
from openpyxl import Workbook
from openpyxl.styles import Font, PatternFill, Alignment

BASE = 'app/src/main/assets/content/'
GUIDE = [
    ["Grammar Power content", ""],
    ["This sheet is the Grammar Power app's lessons. The app downloads it (the published CSV of each tab) when a learner sets it up, once a day after that, and from Settings > Update now. Edits show up in the app within a day.", ""],
    ["", ""],
    ["Tab", "What it holds"],
    ["index", "The four levels (key 1-4: name and description) and, for each other tab, its gid (the number after gid= in the tab's URL). Don't rename tabs or change gids without updating this tab."],
    ["topics", "One row per lesson. id: lowercase-with-dashes, never change it (progress is saved against it). level: 1-4. order: position in the list. show: yes / no to hide a lesson. title_<lang>: the title in Hinglish, Hindi, Marathi, Gujarati."],
    ["lessons", "The lesson text, one block per row, in order n. type: rule, pattern, example (an English sentence; the language columns give its meaning) or tip. en: the English. Language columns: hinglish, hi, mr, gu (patterns need none)."],
    ["questions", "15 per lesson. n: the question's number in its lesson, never reuse or renumber (progress is saved against topic + n). question: use ___ for one blank, or start with 'Which word is wrong?' or 'Choose the correct sentence.' option_a-d (c, d optional), answer: A-D. why: the English explanation; why_<lang>: the same in each language."],
    ["placement", "The level test: for each level, 3-4 questions (topic + n) a learner at that level should get right."],
    ["", ""],
    ["Rules the app checks", "A row that breaks a rule is skipped, not shown: a topic needs a lesson and at least 3 questions; a question needs 2-4 options, an answer letter that has an option, and at most one blank. If fewer than 10 lessons survive, the whole download is ignored and learners keep their old lessons."],
    ["Adding a language", "Add a column (title_ta, ta, why_ta...) and tell the developers: the app shows a language once it knows its code."],
]

wb = Workbook()
g = wb.active; g.title = 'How to edit'
for r in GUIDE: g.append(r)
g['A1'].font = Font(bold=True, size=14)
g.column_dimensions['A'].width = 22; g.column_dimensions['B'].width = 120
for row in g.iter_rows():
    for c in row: c.alignment = Alignment(wrap_text=True, vertical='top')
for c in g[4]: c.font = Font(bold=True)

NUM = {'n', 'level', 'order'}
for tab in ['index', 'topics', 'lessons', 'questions', 'placement']:
    ws = wb.create_sheet(tab)
    rows = list(csv.reader(open(BASE + tab + '.csv', encoding='utf-8')))
    head = rows[0]
    ws.append(head)
    for r in rows[1:]:
        ws.append([int(v) if head[i] in NUM and v.isdigit() else (int(v) if tab == 'index' and head[i] == 'key' and v.isdigit() else v) for i, v in enumerate(r)])
    for c in ws[1]:
        c.font = Font(bold=True, color='FFFFFF'); c.fill = PatternFill('solid', fgColor='4338CA')
    ws.freeze_panes = 'A2'
    for i, h in enumerate(head):
        col = ws.cell(1, i + 1).column_letter
        ws.column_dimensions[col].width = 8 if h in NUM or h in ('answer', 'show', 'type', 'key') else 18 if h in ('id', 'topic', 'gid') or h.startswith('option') else 45
wb.save('store/grammar-power-content.xlsx')
print('ok')
