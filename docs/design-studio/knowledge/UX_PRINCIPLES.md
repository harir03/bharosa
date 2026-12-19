# UX Principles

When to load: planning flows, information architecture, onboarding, forms, error handling, or reviewing whether a screen is usable (not just pretty).

Sources read:
- NN/g, 10 usability heuristics: https://www.nngroup.com/articles/ten-usability-heuristics/
- NN/g, Response times, 3 limits: https://www.nngroup.com/articles/response-times-3-important-limits/
- Laws of UX index and law pages: https://lawsofux.com/ (Hick, Fitts, Miller, Jakob, Doherty, Cognitive load, Peak-end, Tesler, Von Restorff, Proximity)
- Apple HIG, Design principles: https://developer.apple.com/design/human-interface-guidelines/design-principles
- Fluent 2 principles: https://fluent2.microsoft.design/design-principles

## The 10 heuristics (Nielsen), applied
Source: https://www.nngroup.com/articles/ten-usability-heuristics/ (NN/g calls them "broad rules of thumb").

| # | Heuristic | Apply on a real screen | Common mistake |
|---|---|---|---|
| 1 | Visibility of system status | Show saving / saved, progress for anything over 1 s, current step in a wizard | Silent submit button that gives no feedback |
| 2 | Match the real world | Use the user's words ("Order", not "Transaction entity") | Internal jargon in labels |
| 3 | User control and freedom | Undo, Cancel, Back that does not lose data | Modal with no close, destructive action with no undo |
| 4 | Consistency and standards | Same word and same position for the same action everywhere; follow platform conventions | "Save" on one page, "Apply" on the next for the same act |
| 5 | Error prevention | Disable impossible options, confirm destructive acts, constrain inputs (date pickers) | Free-text field for a date, then an error |
| 6 | Recognition over recall | Show recent items, visible options, inline examples | Asking users to remember a code from a previous screen |
| 7 | Flexibility and efficiency | Keyboard shortcuts, bulk actions, saved filters for experts | Shortcuts that are the only way to do something |
| 8 | Aesthetic and minimalist design | Remove rarely needed info from the default view | Long paragraphs above a form nobody reads |
| 9 | Recognise, diagnose, recover from errors | Plain message + cause + fix, next to the field | "Error 500" or a red border with no text |
| 10 | Help and documentation | Task-focused, searchable, contextual (tooltips at point of need) | A link to a 40-page manual |

## Laws of UX that change decisions

- **Hick's Law** (Hick and Hyman, 1952): decision time grows with number and complexity of choices. Apply: cut hero CTAs to 1 primary + 1 secondary; highlight a recommended plan. Mistake: oversimplifying until the content loses meaning (the law page warns about this). https://lawsofux.com/hicks-law/
- **Fitts's Law** (Fitts, 1954): time to hit a target depends on its distance and size. Apply: big primary buttons near where attention already is; full-width buttons on mobile; spacing between targets. Mistake: tiny icon-only actions in table rows. https://lawsofux.com/fittss-law/
- **Miller's Law** (Miller, 1956): about 7 plus or minus 2 items in working memory. Apply: chunk phone numbers, group settings into labelled sections. Mistake: the law page itself warns against using "seven" to justify arbitrary limits on menu length. https://lawsofux.com/millers-law/
- **Jakob's Law**: users spend most of their time on other sites and expect yours to work the same. Apply: logo top-left goes home, cart top-right, search where they expect. Mistake: novel navigation for its own sake. https://lawsofux.com/jakobs-law/
- **Doherty Threshold** (Doherty and Thadani, IBM, 1982): productivity rises when system and user respond within about 400 ms. Apply: give visible feedback within 400 ms (pressed state, skeleton, optimistic update). https://lawsofux.com/doherty-threshold/
- **Response time limits** (NN/g): 0.1 s feels instant; 1 s keeps flow of thought; 10 s is the limit of attention, so longer jobs need progress and an estimate. https://www.nngroup.com/articles/response-times-3-important-limits/
- **Cognitive load** (Sweller, 1988): separate intrinsic load (the task) from extraneous load (decoration and noise that do not help). Apply: remove extraneous load first; you cannot remove the task. https://lawsofux.com/cognitive-load/
- **Tesler's Law**: some complexity cannot be removed, only moved. Apply: the system absorbs it (smart defaults, autofill) instead of the user. https://lawsofux.com/teslers-law/
- **Peak-end rule** (Kahneman et al., 1993): experiences are judged by the peak and the end. Apply: invest in the success state and the moment of value (first result, order confirmed). Negative moments are remembered more vividly. https://lawsofux.com/peak-end-rule/
- **Von Restorff**: the different item is remembered; use emphasis sparingly. https://lawsofux.com/von-restorff-effect/

## Apple's principles worth stealing
From https://developer.apple.com/design/human-interface-guidelines/design-principles (reintroduced June 8, 2026): Purpose, Agency, Responsibility, Familiarity, Flexibility, Simplicity, Craft, Delight.
- "Stay out of the way": get people directly to the task. Apply: deep-link past splash screens and tours.
- "Help people recover from mistakes": forgiveness makes exploration safe. Apply: undo over confirm dialogs for reversible acts.
- "Provide a clear rationale when asking for permission." Apply: explain the permission before the system prompt.
- "Don't mistake delight for decoration."

Fluent 2's "Built for focus" says the same: reduce clutter, do not get in the way (https://fluent2.microsoft.design/design-principles).

## Flow and IA rules
- One primary task per screen. Secondary tasks go behind a menu, a tab or a "more" link (Apple calls this progressive disclosure: https://developer.apple.com/design/human-interface-guidelines/layout).
- Labels: verb + object for actions ("Create invoice"), nouns for navigation ("Invoices").
- Forms: one column, labels above fields, group related fields, mark optional rather than required when most are required. Do not ask for data twice (WCAG 2.2 3.3.7 Redundant Entry, Level A: https://www.w3.org/WAI/WCAG22/quickref/ ; exact text not verified from source, fetch truncated).
- Empty states: say what goes here, why it is empty, and give the one action that fills it.
- Errors: next to the field, in text, stating the fix.
- Destructive actions: prefer undo; if irreversible, confirm and name the object ("Delete 3 invoices?").

## Why interfaces feel overwhelming (UX causes)
Visual causes are in VISUAL_DESIGN.md; these are the flow and content causes.

| Cause | Fix |
|---|---|
| Too many choices at once (Hick) | Show the recommended path; hide advanced options behind disclosure |
| Asking for everything up front | Ask only what is needed now; defer the rest |
| Unclear system status | Feedback within 400 ms; progress for waits over 1 s; estimate for waits near 10 s |
| No clear next step | One primary action per screen, named with a verb |
| Content written for the company, not the user | Lead with the user's outcome; cut adjectives |
| Inconsistent terms and positions | A glossary of action words; fixed position for primary actions |
| Long scroll with no signposts | Section headings that say what the section proves; a sticky in-page nav for pages over about 6 sections (studio rule of thumb) |
| Interruptions (modals, cookie walls, chat bubbles, autoplay) | One interruption at most per visit; never on first paint if avoidable |
| Motion that delays action | Let people cancel motion; never make them wait for an animation (Apple Motion: https://developer.apple.com/design/human-interface-guidelines/motion) |
