# Brief: 8 more themed practice questions per lesson for Grammar Power

Grammar Power teaches English grammar to Indian learners whose first language is Hindi, Marathi or Gujarati. Each
learner picks one interest theme, and most practice questions should come from it. Today each lesson has 8 questions
per theme; we need 8 more per theme, so a 15-question round can hold 10-12 from the learner's theme without
repeating the same ones every time.

Read first, fully: `store/content-style.md` (all of it: Part 3 question rules, Part 4 typical mistakes for wrong
options, Part 5 themes, the quoting rule and the translation rules). It wins over anything here.

## Input

`content-work/v3/in/q-<theme>-<part>.json`: one object per lesson with `rules` (what the lesson teaches),
`existing_questions_in_this_theme` (don't repeat or closely copy these: new sentences, new situations) and
`gold_rows_with_translations` (two existing rows with all columns filled: match their style, length, tone and
translation style exactly).

## What to write, per lesson: 8 new questions in your theme

- Each tests this lesson's point (spread over the lesson's different rules), in a sentence clearly set in the theme's
  world. Exactly one option is right; a good teacher would agree without argument. No trick questions.
- Same formats as the gold rows (a sentence with `___` and 2-4 options; or "Choose the correct sentence." with
  sentence options). Wrong options are real mistakes Indian learners make (Part 4). Keep that prompt word for word every time: the app recognises only that exact text, and the checker lets it repeat when the options differ.
- Difficulty: three 1s, three 2s, two 3s.
- `why`: why the right answer is right, starting from the clue in the sentence. `wrong_<x>`: for every option that is
  not the answer, one line on why it doesn't fit; empty for the answer and for unused options. Quote every English
  word or phrase you talk about in single quotes.
- Translations of `why` and every `wrong_<x>` into `hinglish` (ASCII letters only), `hi` and `mr` (Devanagari) and
  `gu` (Gujarati script), as in the gold rows: translate the explanation, keep the English being discussed in English
  inside its quotes. Same empty cells as the English.

## Output

A UTF-8 CSV at `content-work/v3/out/q-<theme>-<part>.csv`, written with Python's csv module, with this header:

```
topic,theme,k,difficulty,question,option_a,option_b,option_c,option_d,answer,why,wrong_a,wrong_b,wrong_c,wrong_d,why_hinglish,wrong_a_hinglish,wrong_b_hinglish,wrong_c_hinglish,wrong_d_hinglish,why_hi,wrong_a_hi,wrong_b_hi,wrong_c_hi,wrong_d_hi,why_mr,wrong_a_mr,wrong_b_mr,wrong_c_mr,wrong_d_mr,why_gu,wrong_a_gu,wrong_b_gu,wrong_c_gu,wrong_d_gu
```

`k` is 1 to 8 within each lesson. Every lesson in the input must have exactly 8 rows. Work lesson by lesson and
append to the file as you go, so nothing is lost if you are stopped.

When done, run `python -I tools/check_questions.py content-work/v3/out/q-<theme>-<part>.csv`, fix everything it
reports, then reread your English for grammar and one-right-answer. Reply with one line: the path, the row count and
"check OK".
