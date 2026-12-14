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
- Changed: `Normalization.NFD`, `NFKC` and `NFKD` tell that ASCII text is normalized without asking the JDK, and so
  without allocating ([#29](https://github.com/ltr8-io/ltr8-unicode-identifier/issues/29)).

## 1.0.1 - 2026-12-09

- Fixed: `Normalization.NFKC_CASEFOLD` and `Unicode.nfkcCasefold` fold the text in NFD, so two spellings of one text
  fold to one string whatever form each arrives in. The answer changes only for text in neither NFC nor NFD that holds
  U+0345 COMBINING GREEK YPOGEGRAMMENI before a mark of a lower combining class.

## 1.0.0 - 2026-12-08

The first release. It validates identifiers by UAX #31, normalizes text by UAX #15, and finds names that look alike by
UTS #39, with the running JDK's Unicode version and the tables of Unicode 15.0, 15.1, 16.0, 17.0 and 18.0.
