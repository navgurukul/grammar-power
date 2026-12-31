# Brief: write Grammar Power content in English (lessons + questions)

Grammar Power is NavGurukul's free Android app that teaches English grammar to Indian teens and young adults
(Hindi, Marathi, Gujarati speakers; many from government schools, preparing for college, jobs, interviews).
You are writing the English content for some lessons. Quality for learners matters more than speed.

Read first, fully:
1. `store/content-style.md`: the style guide. Follow every rule in Part 3 exactly. Use Part 4 for wrong options. In every rule, tip, `why` and wrong-option line, put single quotes around each English word or phrase the line talks about ('Could you', 'please', '-ing'); see "Quote the words you talk about". The app shows them in colour.
2. `content-work/v2/gold-present-simple.json`: a hand-made sample. Match its tone, length and clarity.
3. `content-work/v2/plan.json`: the topic list. For a new topic, its `scope` says what to cover.
4. For an existing topic: its current rows in `app/src/main/assets/content/lessons.csv` and `questions.csv`
   (read with Python's csv module, UTF-8). Keep what is good; rewrite what is unclear.

## What to write, per topic

One file: `content-work/v2/en/<topic-id>.json` (UTF-8, valid JSON, write it with Python's json.dump(ensure_ascii=False, indent=1)).

```
{
  "id": "<topic-id>",
  "topic": {"title": "...", "summary": "..."},          // only for new topics (use the plan's title/summary or improve slightly)
  "lesson": [ {"n": 1, "type": "rule|pattern|example|tip", "en": "..."}, ... ],
  "questions": [ {"n": 1, "theme": "", "difficulty": 1, "question": "...", "options": ["...","...","..."],
                  "answer": "B", "why": "...", "wrong": {"A": "...", "C": "..."}}, ... ]
}
```

### Lesson
- The whole lesson, in teaching order, n = 1, 2, 3 ... 2-4 rules, 1-3 patterns, 3-5 examples, 1-2 tips.
- Existing topic: rewrite every rule, pattern and tip in plain words (no V1/V3, no "Subject + ...", no formulas; see
  the style guide). Keep good examples. Make the meaning and "when to use it" clear before the "how".
- A pattern is "real words with slashes + real words → one full example". The app shows the part before → in
  bold and the part after as "e.g.".
- Examples: natural Indian everyday sentences.

### Questions
- Existing topic: questions n = 1..15 already exist. Keep each one's question, options and answer EXACTLY as they are
  (learners' progress is saved against them), with two exceptions: fix a real error (the answer is not clearly the only
  right one, or the English is unnatural) and say so in your final report; and you may drop an empty option.
  Give them theme "" and difficulty (1 for n 1-5, 2 for 6-10, 3 for 11-15). Write a NEW `why` for each, in the new
  style, and a `wrong` line for every wrong option.
- Then the bank: exactly 8 new questions for EACH of the 12 themes in plan.json (96 in total).
  Number them so each theme has a fixed block, in plan.json's theme order:
  existing topic: n = 16 + 8*i ... 23 + 8*i (kitchen 16-23, tech 24-31, interview 32-39, science 40-47, cricket 48-55,
  college 56-63, office 64-71, movies 72-79, travel 80-87, money 88-95, health 96-103, village 104-111);
  new topic: n = 1 + 8*i ... 8 + 8*i (kitchen 1-8, tech 9-16, ... village 89-96).
- Within each theme: about 3 easy (difficulty 1), 3 medium (2), 2 hard (3), easy first. Cover the lesson's whole
  scope across the 96, not the same point again and again. Mix the four kinds: fill in the blank (about half),
  "Choose the correct sentence." (about a fifth), "Which word is wrong? <sentence>" (about a fifth), other short
  questions (e.g. "Which sentence means the person is doing it right now?").
- "Which word is wrong?": options are 3-4 single words that appear in the sentence, exactly one of them wrong.
- Questions and options are English only (no Hindi script; the learner may read Marathi or Gujarati).
- The theme's world must be clear in the sentence (cricket: players, IPL, nets, overs...; see the themes table in the
  style guide). Varied, realistic, kind, specific Indian details (names from all over India: Aarav, Meera, Imran,
  Priya, Harpreet, Lakshmi, Joseph, Fatima, Tenzin, Ananya...). No famous living people saying or doing things they
  didn't (cricket: use made-up player names or describe generic players; well-known facts like "India won the 2011
  World Cup" are fine).
- Exactly one right answer. A real teacher must agree without argument. Avoid sentences where context could make a
  wrong option right (e.g. both "is playing" and "plays" fit). If in doubt, add a time clue.
- Vary the answer position (A, B, C, D roughly evenly).
- `why`: 10-25 words, starts from the clue in the sentence, says the rule for this sentence.
- `wrong`: a line for every option except the answer, 6-22 words: what that choice means or which rule it breaks,
  using the chosen word. Never "wrong", "incorrect", "No,", "Oops". Don't repeat the whole right sentence.
  For "Which word is wrong?" questions, for an option that is fine, say why it's fine and where to look instead.

## Check, fix, report

Run `python -I tools/check_content.py --en <topic-id> ...` from the repo root until it shows 0 errors; read the
warnings and fix the ones that matter. Then read your own questions once more as a strict teacher: is exactly one
answer right? Is every explanation true? Fix anything doubtful.

Only write your own files in `content-work/v2/en/`. Do not edit any other file, do not run git.
Final report (short): topics done, counts, any original question you changed and why.

## Finished examples
`content-work/v2/en/present-simple.json` is a finished, checked topic: match its quality, tone and lengths.
Don't overlap with neighbouring lessons: stay inside your topic's scope (plan.json for new topics; the current
lesson for existing ones), e.g. "future-simple" doesn't teach future continuous.
