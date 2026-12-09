# Known defects

A defect goes here when it is real, reproduced, and not fixed yet. It is written down so it does not disappear
silently, and so the next person does not spend a night rediscovering it.

## D-001 - Arabic paragraphs in the settings panel duplicate the tail of a wrapped line

**What happens.** At the panel's real width, a wrapped Arabic paragraph draws the last words of a line a second time on
the following line. The connection note ends "... وإغلاقه يقطع الاتصال في الحال." and then a line reads "الاتصال في الحال.".
The folder-link note and the About licence do the same. English at the same width is correct.

**Where.** `ui/SettingsPanel` paragraphs: the desktop connection note, the "full integration is not available" line, the
folder-link note and the About licence. Strings are plain sentences in `app/resources/i18n/ar.tsv`; the duplication is
not in the text.

**Width and environment.** Text width 292 px inside a 320 px card (the settings panel is 320 wide, 14 padding a side).
JavaFX 17.0.13, JDK 21.0.13.1, Linux, `-Dprism.allowhidpi=true`.

**What was tried, in order.**

| Rendering | Arabic result |
|---|---|
| `TextFlow` with a fixed width | Wraps, and duplicates the tail of a wrapped line. |
| `Label` with `wrapText`, min/pref/max width 292 | Does not wrap Arabic at all: one unbroken line, and the card widens to 686 px. English wraps correctly with the same settings. |
| `Text` with its own `wrappingWidth` 292 in a 320-wide pane | Wraps, and duplicates the tail of a wrapped line, as the `TextFlow` does. |
| Authored line breaks in the Arabic strings | Renders correctly, but a translated string then carries its own wrapping, which is a property of the card and the language, not of the sentence. Rejected. |

**What this means.** This JavaFX build cannot lay out that Arabic paragraph at 292 px without repeating the end of a
wrapped line. It is a line-breaking defect in the bidi layout, not in the strings, the panel or the skin.

**Impact.** Cosmetic. Every word stays readable, nothing is hidden, the panel is usable, and English is unaffected. It
is not a release blocker, and it must not be used as one. It is recorded here so it is a known defect rather than a
silent one.

**Where it is now.** The committed rendering is the `TextFlow` one: alignment is right for Arabic and left for English,
set by the active language, and the duplication remains at 292 px. The two older paragraphs (folder link, About
licence) also run past the card's edge in Arabic at this width.

## D-001b: the settings panel widens in Arabic and long wrapped lines repeat their tail

Same cause as D-001, seen in another place. With the interface in Arabic at a 320 px panel width, a paragraph long
enough to wrap draws its last line twice and the panel's preferred width grows past the window (measured 586 px wide
for a panel asked for 320, JavaFX 17.0.13 on JDK 21.0.13.1). Strings written as several short authored lines render
correctly, so the internet switch's Arabic note is written that way. The existing connection note still duplicates its
tail in this panel; that is the defect, not a regression from the switch.

## D-001: FIXED (2026-12-09)

The repeat is gone. Arabic paragraphs are no longer handed to the toolkit to wrap: `Paragraph` measures each word
with the theme's own font at 13 px and breaks the line itself, leaving 8 px at the edge, then draws each line as its
own single-line flow, which the toolkit never has to wrap. Measured after the fix: the Arabic settings panel lays out
at the 420 px it was asked for (it used to widen to 586) and no paragraph repeats its tail - the connection note, the
linking note and the footer licence sentence all render once. Latin text still uses the toolkit's own wrapping, which
was never wrong. The history below is kept because the width and version are worth knowing if it returns.

## D-001c: FIXED (2026-12-09)

The count line is no longer one mixed paragraph. The sentence and the names of the sites are separate paragraphs, so
the Arabic sentence wraps as Arabic and the Latin names sit on their own right-aligned line. Measured in the Arabic
capture: the sentence ends inside the column and the names line starts at the right edge. The history below is kept
for the width and the version.

## D-001c (history): an Arabic line with a Latin name inside it touches the left edge of the column

The settings panel's result count ("11 نتيجة، من Amazon Egypt, Spinneys Egypt. اختر واحدة لعرضها هنا.") is laid out
right to left and reads in the right order, but at a 320 px column (measured 585 px at 2x) the wrapped line runs to the
left edge and the last word sits partly against it. Same family as D-001/D-001b: mixed Arabic and Latin in one wrapped
paragraph. Tried: a wider constraint and an explicit right-to-left node orientation; neither moved it. Left as it is
because it is legible and the sentence is short. Recorded at 128 source files, JavaFX 17.0.13 on JDK 21.0.13.1.
