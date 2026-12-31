# Brief: one example right after each rule

Grammar Power lessons are a deck of cards. Until now all the rule cards came first and all the examples came at the
end. The app now shows each example straight after the rule it shows, so every rule needs exactly one example that
plainly shows what that rule just taught.

Read first: `store/content-style.md` (Parts 1-3 and Part 5) and `content-work/v3/BRIEF_EXAMPLES.md` (the style of
lesson examples). Follow them.

## The rules of a lesson

`app/src/main/assets/content/lessons.csv` (columns `topic,n,type,en,hinglish,hi,mr,gu,rule`). A lesson's rules are its
rows with `type` = `rule`; each is named by its `n`. Most lessons have 4 rules, a few have 3. Tips (`type` = `tip`) and
patterns need no example.

## Your job, for every lesson in your files

1. Link each rule to exactly one example: the example whose sentence most clearly shows that rule's point, so a
   learner who just read the rule sees it in use. Write the rule's `n` in the example's link column (`ref` in a theme
   file, `rule` in lessons.csv).
2. Keep an example as it is when it already shows a rule clearly. When no example shows a rule, rewrite one example
   that no other rule needs into a new sentence that shows that rule. A rewritten example keeps the same row (same
   lesson, same theme, same `n` in lessons.csv) and gets all new translations (`hinglish` in ASCII Roman Hindi, `hi`
   and `mr` in Devanagari, `gu` in Gujarati script), in the style of the other rows.
3. An example no rule needs (a lesson with more examples than rules) keeps an empty link and shows after the rules.
   Never link one rule to two examples, and never leave a rule without one.

A good example for a rule:
- uses exactly the form the rule teaches (for a rule about '-ed' feelings, a sentence with an '-ed' feeling; for a rule
  about a mistake to avoid, the right form, never the mistake);
- is one or two natural sentences, 6-16 words, with Indian names and places, in plain correct English;
- in a theme file, is set in that theme's world, as the other examples are.

Don't add or delete rows, don't change pattern rows, rules, tips or any other column, and don't change `n`.

## How to edit

Edit with a short Python script using the csv module. Read and write UTF-8 with `newline=''` and
`lineterminator='\n'`. Keep the header and row order. Keep your scratch files in your own scratchpad subfolder.

Check with `python -I tools/check_examples.py <file>` and fix everything it reports until it says "check OK" for every
file. Then report: per file, how many examples you linked as they were and how many you rewrote.
