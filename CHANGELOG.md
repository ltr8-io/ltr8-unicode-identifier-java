# Changelog

What each version of `io.ltr8:ltr8-unicode-identifier` changed. The versions are the project's, the same in every port.

## Unreleased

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
  makes, and answers it: `parse`, `tryParse` and `isValid`, each of a whole text or a range. It reads a text of at most
  256 code points, or as many as it is made with, to 2,048, a lone surrogate counting one
  ([#55](https://github.com/ltr8-io/ltr8-unicode-identifier/issues/55)). It refuses with an `IdentifierSyntaxException` or an
  `IdentifierConstraintException`. A caller's own functions make the value, an `IdentifierValue`, and answer the refusal
  with no exception, an `IdentifierRefusal`, and an `IdentifierReader` binds the two once. No existing method changes, and
  none has a limit on a length ([#30](https://github.com/ltr8-io/ltr8-unicode-identifier/issues/30),
  [#35](https://github.com/ltr8-io/ltr8-unicode-identifier/issues/35)).
- Changed: a refusal's message quotes the text by ltr8-unicode-units' quotation: in double quotes, at most 40 code
  points of it with `...` where it stops, and each control, separator, surrogate, invisible character, `"` and `\`
  escaped. A message held the whole text in single quotes. It names a code point `U+0032` as before
  ([#55](https://github.com/ltr8-io/ltr8-unicode-identifier/issues/55)).
- Changed: the library depends on `io.ltr8:ltr8-unicode-units` 1.0.0, which counts, steps and quotes a text for it, and the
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
