# Changelog

What each version of `io.ltr8:ltr8-unicode-identifier` changed. The versions are the project's, the same in every port.

## Unreleased

- **A text with more than 30 marks in a row is refused**
  ([#34](https://github.com/ltr8-io/ltr8-unicode-identifier/issues/34)). The JDK puts a run of marks in order in time
  that grows with the square of the run, so a run of thousands took a tenth of a second to read at 8,192 code points. In
  the parser, which no release has carried yet, whatever its form, `NONE` and `ASCII_CASEFOLD` included:
  - Added: `IdentifierLimitException.Limit.MARKS_IN_A_ROW`, with `bound()` 30, UAX #15's Stream-Safe figure, and
    `index()` where the run's first mark starts in the text passed. It is answered through `IdentifierRefusal.limit`,
    which has no new method. A `switch` over every `Limit` that has no default arm no longer compiles.
  - Changed: a text with such a run is refused that a parser read, or refused under its profile: a letter and 31
    U+0301 in NFC, say, which reads as one character and 30 marks. Of the hub's `long-runs` cases, 68 that read and 5
    that the profile refused are refused for the run. Nothing released in 1.0.x changes:
    `Normalization`, `violation` and every other method answer a long run as before.
  - Changed: a text is judged in the order the input limit, a lone surrogate, marks in a row, `minLength`,
    `maxLength`, the profile. The run is counted in the text as written, before any form: a mark counts one, and so do
    U+FF9E and U+FF9F, which NFKC makes marks; a default ignorable that is no mark neither counts nor ends a run;
    anything else ends it.
- **A length is the value's, and a text has a limit of 8,192 code points**
  ([#30](https://github.com/ltr8-io/ltr8-unicode-identifier/issues/30),
  [#62](https://github.com/ltr8-io/ltr8-unicode-identifier/issues/62)). In the parser, which no release has carried yet:
  - Changed: `IdentifierParser`'s `minLength` and `maxLength` count the value, the text in the profile's form, which is
    what a caller keeps and compares, and no longer the text as it was written; `e` and U+0301 are one code point under
    a profile in NFC. A caller that bounded the text it was sent bounds it before the parse, and one that bounded the
    value after it bounds it with the parser alone.
  - Added: a limit no option moves. A text of more than 8,192 code points is refused before it is put in any form, as
    `IdentifierLimitException`, with `limit()` (`IdentifierLimitException.Limit.INPUT_LENGTH`), `bound()` (8,192) and
    `index()`, where the 8,193rd code point starts. No parser read a text of more than 2,048 code points before.
  - Changed: `IdentifierRefusal` has a third method, `limit(text, from, to, limit, bound, index)`, with no default, and
    `IdentifierRefusal.of` takes a third function, an `IdentifierRefusal.LimitFunction`. Compile again, and give
    `of(syntax, constraint, limit)`; a class that implements `IdentifierRefusal` implements `limit`.
  - Changed: a text is judged in the order the limit, a lone surrogate, `minLength`, `maxLength`, the profile. A lone
    surrogate is refused before a length, since a text that holds one has no value.
- **A refusal holds nothing of the text, and is safe to log** (ltr8-io/ltr8-io-standards#64,
  [#58](https://github.com/ltr8-io/ltr8-unicode-identifier/issues/58)). The message of a `Violation` and of
  `UnicodeVersion.of` states the rule and the index, and holds no character of the text, quoted or named as `U+XXXX`;
  1.0.1's held the whole text. A `Violation` still carries its `codePoint`. Code that read the text or a code point out
  of a message reads `index()` and `codePoint()`, and a caller that shows the text quotes it itself, with
  ltr8-unicode-units' `io.ltr8.unicode.units.Quote`. In the parser, which no release has carried yet:
  - Changed: a refusal's index is always into the text passed, the exception's and the one `IdentifierRefusal.syntax`
    is given. Where the profile's form changed the text, it is the start of the character written that the form made
    the refused one of; it was into the value
    ([#58](https://github.com/ltr8-io/ltr8-unicode-identifier/issues/58)).
  - Changed: `IdentifierRefusal.syntax` and `IdentifierRefusal.SyntaxFunction.syntax` take
    `Optional<String> value, int valueIndex`: what the form made, where it changed the text, and the index of the
    character refused in it, -1 where there is none. A refusal function gains the parameter `valueIndex`.
  - Changed: `IdentifierRefusal.detail(text, from, to, rule, index, value)` is `detail(rule, index)`, its words a
    predicate on the text with the index into it.
  - Added: `IdentifierProfile.explain(rule, codePoint)`, why the profile refuses under a rule, in the words the
    library's messages put after their subject, for a caller that words a refusal itself. The messages of `Violation`
    are built from it.
  - Removed: `IdentifierSyntaxException.value()`, the text the profile's form made. The exception carries `rule()` and
    `index()` alone, and its message neither quotes the text nor names a code point; a caller that wants the value
    passes a refusal of its own, which is given it.
  - Changed: `IdentifierRefusal.constraint` has no default, and the interface is no `@FunctionalInterface`: a lambda
    threw for the parser's default `maxLength`, which the caller never set. Compile again, and where a lambda was a
    refusal, use `IdentifierRefusal.of(syntax, constraint, limit)`, which takes an `IdentifierRefusal.SyntaxFunction`,
    an `IdentifierRefusal.ConstraintFunction` and an `IdentifierRefusal.LimitFunction`.
- **Compile again.** Each method that judges or converts a text takes a `CharSequence` in place of a `String`, so code
  compiled against 1.0.x fails with a `NoSuchMethodError` until it is compiled again. Source that passes a `String`
  compiles unchanged and gets the same answers, but for two forms
  ([#29](https://github.com/ltr8-io/ltr8-unicode-identifier/issues/29)):
  - A method reference that has only its own type to be inferred from. `Comparator.comparing(Unicode::nfc).reversed()`
    is a `Comparator<CharSequence>`, and no `Comparator<String>`; `var other =
    Predicate.not(Normalization.NFC::isNormalized)` does not compile. A lambda with a typed parameter, or a type stated
    in place of the `var`, mends each.
  - A literal `null` passed as `alsoAdmitted` in `admits(level, text, from, to, null)`, which always threw.
- Added: a range `[from, to)` of a larger text is judged where it stands, by `IdentifierProfile.violation` and
  `identifierEnd`, `Normalization.isNormalized`, and `Unicode`'s `joinerPermitted` and `restrictedCharacter`, and by
  `admits` and `restrictionLevel` with a profile. A `Violation`'s index is into the larger text
  ([#29](https://github.com/ltr8-io/ltr8-unicode-identifier/issues/29)).
- Added: `IdentifierParser`, a parser of one profile's identifiers. It puts a text in the profile's form, judges what that
  makes, and answers it: `parse`, `tryParse` and `isValid`, each of a whole text or a range. It reads a text whose value
  holds at most 256 code points, or as many as it is made with, to 2,048, a lone surrogate counting one
  ([#55](https://github.com/ltr8-io/ltr8-unicode-identifier/issues/55)). It refuses with an `IdentifierSyntaxException`, an
  `IdentifierConstraintException` or an `IdentifierLimitException`. A caller's own functions make the value, an
  `IdentifierValue`, and answer the refusal with no exception, an `IdentifierRefusal`, and an `IdentifierReader` binds
  the two once. No existing method changes, and none has a limit on a length ([#30](https://github.com/ltr8-io/ltr8-unicode-identifier/issues/30),
  [#35](https://github.com/ltr8-io/ltr8-unicode-identifier/issues/35)).
- Changed: the library depends on `io.ltr8:ltr8-unicode-units` 1.0.0, which counts and steps a text for it, and the
  module requires `io.ltr8.unicode.units`, not transitively
  ([#55](https://github.com/ltr8-io/ltr8-unicode-identifier/issues/55)).
- Changed: `Normalization.NFD`, `NFKC` and `NFKD` tell that ASCII text is normalized without asking the JDK, and so
  without allocating ([#29](https://github.com/ltr8-io/ltr8-unicode-identifier/issues/29)).

## 1.0.1 - 2026-12-09

- Fixed: `Normalization.NFKC_CASEFOLD` and `Unicode.nfkcCasefold` fold the text in NFD, so two spellings of one text
  fold to one string whatever form each arrives in. The answer changes only for text in neither NFC nor NFD that holds
  U+0345 COMBINING GREEK YPOGEGRAMMENI before a mark of a lower combining class.

## 1.0.0 - 2026-12-08

The first release. It validates identifiers by UAX #31, normalizes text by UAX #15, and finds names that look alike by
UTS #39, with the running JDK's Unicode version and the tables of Unicode 15.0, 15.1, 16.0, 17.0 and 18.0.
