# Brief: themed lesson examples for Grammar Power

Grammar Power teaches English grammar to Indian learners (school leavers, college students, job seekers) whose
first language is Hindi, Marathi or Gujarati. Each learner picks one interest theme. Your job: for one theme and a
set of lessons, write example sentences set in that theme's world, so the lesson's own example cards and pattern
cards speak about what the learner cares about.

Read first: `store/content-style.md` (Parts 1-3 and Part 5). Follow it. It wins over anything here.

## Input

`content-work/v3/in/lessons-<part>.json`: one object per lesson with `topic` (id), `title`, `rules` (the rule and tip
text: what the lesson teaches), `patterns` (each with `n` and `en`: "recipe → one example sentence") and
`generic_examples` (the current examples with their translations: copy their style and length).

## What to write, per lesson

1. **4 examples** (`kind` = `example`). Each is one or two natural sentences, 6-16 words, that clearly uses what this
   lesson teaches (the same structure as the generic examples), set in your theme's world (Part 5 of the style
   guide). Vary them: different people, places and parts of the theme, and if the lesson has several rules, cover
   different rules. Plain, everyday English an Indian learner would really say or read. Indian names and places.
   Correct British/Indian standard English. No slang, no politics, no real living people except famous public
   figures named in a kind, neutral, timeless way (prefer made-up names).
   Translations: `hinglish` (Roman Hindi, ASCII letters only), `hi` (Hindi, Devanagari), `mr` (Marathi, Devanagari),
   `gu` (Gujarati script). Give the natural meaning in that language, spoken and simple, like the generic examples'
   translations. Names, brands and English words people really use (phone, app, match, office) may stay as they are.
2. **One pattern sentence per pattern** (`kind` = `pattern`, `ref` = that pattern's `n`). Write only a new example
   sentence for the part after `→`: it must fit the recipe exactly (same structure, same kind of words the recipe
   lists), and be set in your theme. No translations for pattern rows (leave those four columns empty).

Every sentence must be grammatically perfect and must show the lesson's point, never a mistake. If a lesson's point
is hard to show in your theme, keep the sentence simple and only lightly themed rather than forced.

## Output

Write a UTF-8 CSV to `content-work/v3/out/<theme>-<part>.csv` with exactly this header:

```
topic,theme,kind,ref,en,hinglish,hi,mr,gu
```

- `theme`: your theme id. `ref`: empty for examples, the pattern `n` for pattern rows.
- Rows in lesson order: the 4 examples, then the pattern rows. Every lesson in your input file must be present.
- Quote fields with Python's csv module (write the file with a short Python script, not by hand).

When done, run `python -I tools/check_examples.py content-work/v3/out/<theme>-<part>.csv` and fix everything it
reports. Then reply with one line: the file path, the row count and "check OK".
