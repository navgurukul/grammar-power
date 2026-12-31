# Brief: quote the words an explanation talks about

Grammar Power teaches English grammar to Indian learners. Explanations often mention English words without quotes,
which makes them hard to read:

> These sound softer than Can you. Words like please, just, a bit and possibly make it softer still.

should be

> These sound softer than 'Can you'. Words like 'please', 'just', 'a bit' and 'possibly' make it softer still.

The app shows quoted words in colour and bold (quote marks hidden), so quoting is what makes them stand out.
Read the section "Quote the words you talk about" in `store/content-style.md` first.

## What to do, per topic

1. `PYTHONIOENCODING=utf-8 python -I tools/quote_mentions.py dump <topic>` prints every line with a key:
   `L<n> [type]` lesson blocks, `Q<n>.why`, `Q<n>.<letter>` (note for a wrong option), with each question's
   options shown for reference.
2. Write a patch file `content-work/v2/tmp/quotes/<topic>.json`: `{"key": "same text with quotes added", ...}`.
   Include only lines you change. Write it with a Python script (json.dump, ensure_ascii=False), not by hand-escaping.
3. `PYTHONIOENCODING=utf-8 python -I tools/quote_mentions.py apply <topic> content-work/v2/tmp/quotes/<topic>.json`.
   It refuses the whole patch if any line changes anything other than adding `'` marks. Fix and re-run until it
   says "N lines updated".

## The rule

Quote (with straight single quotes) every English word, phrase, ending or letter that the line **talks about**:
options, words picked out of the question sentence, the words a rule is about, endings like '-ing', '-s', '-ed'.

- "start with Could you or Would you" → "start with 'Could you' or 'Would you'"
- "After doesn't, use the simple form: like." → "After 'doesn't', use the simple form: 'like'."
- "so add was: was built." → "so add 'was': 'was built'."
- "Furniture can't be counted" — here "Furniture" is the subject of a real sentence about furniture, but it is
  also the word being discussed. Quote it when the line is about the word ("'Furniture' has no plural"); leave it
  when the line just uses it as a normal word in a sentence.
- Already quoted text: leave as is. Don't quote inside existing quotes.
- Do NOT quote: grammar words used normally (verb, subject, noun, past form, tense names, "the simple form");
  ordinary words of the explanation; whole example sentences after a colon that read as sentences
  ("Use 'Could you': Could you send me the notes?" — the sentence stays as is).
- Lesson blocks of type `pattern` and `example` are formulas/sentences, not explanations: skip them. Do `rule`
  and `tip` blocks, and every `why` and wrong-option line.
- An apostrophe inside a word (don't, it's) is not a quote mark; 'don't' is fine.
- If one line mentions the same word twice, quote both.
- When unsure whether a word is talked about or used, ask: would a learner reading aloud stumble because the word
  seems to belong to the sentence? If yes, quote it.

Every topic has hundreds of lines; most `why`/wrong lines need at least one quote. Go through every line; don't
sample. Do the topics in the order given. Work in chunks (e.g. lesson + Q1-48, then Q49-96) if that's easier;
apply can be run several times per topic (later patches are checked against the updated text).

Don't edit any other file (translations are handled separately by a script). Don't run git. Final report: per
topic, lines changed; anything odd you noticed (keep it short).
