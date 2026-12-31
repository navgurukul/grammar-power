# Translating Grammar Power explanations

Grammar Power teaches English grammar to Indian learners. Every rule, tip, example meaning and answer explanation
exists in English (`en` / `why`) and Hindi in Devanagari (`hi` / `why_hi`). Learners can now choose the language
of the explanations, so each needs a version in your language.

Source files (UTF-8 CSV, read them with Python's csv module):
- app/src/main/assets/content/topics.csv     columns id, unit, order, title, title_hi, summary, show
- app/src/main/assets/content/lessons.csv    columns topic, n, type, en, hi   (type = rule, pattern, example, tip)
- app/src/main/assets/content/questions.csv  columns topic, n, question, option_a..option_d, answer, why, why_hi

Write ONE output file: content-work/out/<lang>.csv with header `tab,topic,n,text` and a row for:
- every topic:          tab=topics,    topic=<id>, n=0,   text = the topic title in your language
- every lesson row except type=pattern: tab=lessons, topic, n, text = translation of the explanation
    * rule / tip: translate the English `en` (use `hi` as a guide to tone and to which terms stay in English)
    * example: `en` is an English example sentence; `hi` is its meaning. Write the MEANING in your language (like `hi`), do not translate the grammar.
- every question:       tab=questions, topic, n, text = translation of `why`

Rules
- Keep grammar terms, English words being discussed, and English example words/sentences in English exactly as written
  (verb, subject, tense, "goes", "has been", a/an/the). Only the explanation around them is translated.
- Simple, everyday, spoken style a good teacher would use. Short sentences. No formal/literary words.
- Keep the meaning exact: never change which answer is right or the rule.
- Valid CSV with proper quoting (use Python csv.writer). Every source row must have exactly one output row (30 topics, all non-pattern lesson rows, 450 questions).
- When done, verify counts with a script and report them. Do not edit any other file.
