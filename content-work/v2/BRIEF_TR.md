# Brief: translate Grammar Power explanations (Hinglish, Hindi, Marathi, Gujarati)

Grammar Power teaches English grammar to Indian learners. Lessons and questions are in English; every explanation
(lesson rules, patterns, tips, example meanings, and the `why` and `wrong` lines of every question) is also shown in
the learner's own language, right under the English. You write those translations for some topics.

Read first, fully:
1. `store/content-style.md`: especially Part 3 "Translations" and the tone rules. Keep every quoted English word in quotes in your line too ('Could you' stays 'Could you'); the app shows quoted words in colour. The learner is a teen or young
   adult; the voice is a kind, clear teacher, never formal or bookish.
2. `content-work/v2/en/<topic>.json`: the English you translate (lesson blocks and questions).
3. For tone, the existing rows in `app/src/main/assets/content/lessons.csv` and `questions.csv` (columns
   hinglish / hi / mr / gu and why_hinglish / why_hi / why_mr / why_gu). Read them with Python's csv module (UTF-8).

## What to write

For each topic and each of the 4 languages, one file `content-work/v2/tr/<lang>/<topic>.json`
(lang = hinglish, hi, mr, gu), written with Python json.dump(ensure_ascii=False, indent=1):

```
{
  "title": "...",                      // the topic title in that language (see the topics.csv title_<lang> columns for style)
  "lesson": {"1": "...", "2": "...", ...},          // every lesson block by its n, patterns included
  "questions": {"1": {"why": "...", "wrong": {"A": "...", "C": "..."}}, ...}   // every question by n; wrong only for the letters the English has
}
```

- rule / tip / pattern: translate the explanation. Keep English words that are being taught, example sentences,
  quoted words and grammar names in English letters, exactly as in the English ('goes', doesn't, -ing, since, for,
  verb, subject). For a pattern ("I / you / we / they + play, eat → We play cricket."), explain the recipe in one
  short line and keep the English words: e.g. Hinglish "I, you, we, they ke saath play, eat jaise simple verb: We play cricket."
- example: the English is a sentence; write its MEANING in the language (natural, like the existing rows), not a
  grammar note.
- why / wrong: same meaning as the English, same length or shorter, spoken style. Keep the learner's chosen word
  and the right word in English, in quotes where the English has quotes.
- Never use words for "wrong / incorrect / mistake" to scold (no "galat", "गलत", "चूक", "ખોટું" aimed at the learner).
  Never change which answer is right.
- Hinglish: Hindi in English letters only (ASCII), the way young people text: "Riya ek ladki hai, isliye 'she' ke saath -s lagta hai."
- Hindi (hi): Devanagari, everyday Hindi (lagta hai, matlab, isliye), English words in English letters.
- Marathi (mr): Devanagari, everyday spoken Marathi (म्हणून, म्हणजे, वापरतात), English words in English letters.
- Gujarati (gu): Gujarati script, everyday spoken Gujarati (એટલે, વપરાય છે), English words in English letters.
- Translate from the English, not from another translation, but keep the four languages saying the same thing.

## Check and report

Work one language at a time, in parts (e.g. 30 questions per Python call) so no single tool call is huge.
Run `python -I tools/check_content.py <topic-id> ...` from the repo root until it shows 0 errors for your topics, and
fix warnings about lost English words. Only write your own files under `content-work/v2/tr/`. Do not edit other
files and do not run git. Final report (short): topics and languages done, counts, anything odd in the English
(a doubtful answer or explanation) you noticed.

## Working files
Other translators run in parallel. Keep helper scripts in your own folder `content-work/v2/tmp/tr-<topic-id>/` with
unique names, and re-read your output files before validating to be sure they hold your topic.
For the 15 original questions (n 1-15) of an existing topic, the current `why_<lang>` in questions.csv was written
for the OLD English `why`; translate the NEW English `why`, using the old one only as a tone reference.
