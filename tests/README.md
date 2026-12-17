# Test requests

`requests.csv` holds the requests Bharosa must understand, in the words an elder might use: English, Hindi (Devanagari and Roman/Hinglish, ids with `-r-`) and Telugu (script and Roman, ids with `-r-`). Each row names the recipe it should pick (`NONE` = must give no match, so the app shows the big-button list; `A+B` = one sentence with two requests) and the slots to check.

Run it (from `android/`): `gradle --no-daemon :core:test --rerun`. `RequestsCsvTest` prints the pass rate per language and fails below 90% overall or 80% for any language. (`--rerun` is needed after editing only the CSV until the core test task declares the CSV as an input.)

**Caveats before quoting a number**
- Every row was written by the matcher builder (Claude), not by elders. The Hindi and Telugu rows **need a native speaker check**.
- The same builder wrote the word lists, so the pass rate is optimistic. Rows en-20 onward, hi-r-21 onward and te-21 onward were added after the word lists to see how unseen phrasing fares; the first run on those six gave 4 of 6. Two words lists were then changed for them ("call my son" gives no match; "utha dena" sets an alarm), so they are no longer unseen; en-20 still fails and is kept as a known gap.
- Speech engines will produce their own spellings; replace or add rows with real transcripts from the phone as soon as there are any.
