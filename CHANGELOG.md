# Changelog

What each version of `io.ltr8:ltr8-unicode-identifier` changed. Its `MAJOR.MINOR` is the project's, the same in every
port; its patch is this port's own.

## Unreleased

- **Breaking: `IdentifierParser` and `IdentifierRefusal` are removed**, and `IdentifierFormat` and its nested
  `IdentifierFormat.ReadRefusal` and `IdentifierFormat.WriteRefusal` take their place (ltr8-io/ltr8-io-standards#99).
  `README.md`, Moving from 1.1, gives the call that replaces each removed method. A format reads every text a parser of
  the same options read, to the same identifier, and refuses every other for the same reason at the same index.
  `IdentifierRefusal.of` has no successor: a refusal answers the exception to throw, and a caller implements its three
  methods.
- **Breaking: a refusal's methods are handed the format, a length is refused by `length`, and every figure is a
  `long`** (the alignment pass of ltr8-io/ltr8-io-standards#99). `ReadRefusal` and `WriteRefusal` each have `syntax`,
  `length` and `limit`, and each is handed the `IdentifierFormat` that refused, after the text and before the reason.
  `length` takes the place of `constraint`, and is handed the value's length in code points before the bound.
  `IdentifierConstraintException.bound()` and `IdentifierLimitException.bound()` answer a `long`.
- **Breaking: the refusals are nested in the format, and a write's `length` is handed no text** (the alignment sweep
  of ltr8-io/ltr8-io-standards#99). `ReadRefusal` and `WriteRefusal` are `IdentifierFormat.ReadRefusal` and
  `IdentifierFormat.WriteRefusal`, and no top-level type has either name. `WriteRefusal.length` is
  `length(format, constraint, count, bound)`; the read's `length` keeps its text and range, and the write's `syntax`
  and `limit` keep the caller's text.
- **Breaking: a format's lengths are a `long`.** The builder's `minLength` and `maxLength` take one, and the format's
  `minLength()` and `maxLength()` answer the length in force, given or by default.
- **Breaking: a value function may not answer `null`.** `parse` answered it, and `tryParse` answered it empty;
  `readValue` and `tryReadValue` throw a `NullPointerException` that names the value function.
- **Changed: the messages of `IdentifierConstraintException` and `IdentifierLimitException`** name the format, "the
  format's maxLength" and "the most a format reads", in place of the parser. A message is no contract.
- **Added: `IdentifierFormat`**, which reads and writes an identifier of one profile under one set of options, built by
  `IdentifierFormat.builder()`, with `IdentifierFormat.STANDARD` the format of none set, UAX #31's default identifier in
  NFC. `readIdentifier` answers the identifier, `readString` the text as given and `readValue` what a value function
  given at the read makes; `tryReadIdentifier`, `tryReadString` and `tryReadValue` answer empty in place of refusing,
  and `isValid` a boolean. `write(StringBuilder, String)` appends a text that `readString` reads, and refuses one it
  would refuse, and `isWritable`, of a whole text or a range, answers whether it would: as `isValid` does here, under
  the name every format of the family gives the check of its write. Its refusals, `IdentifierFormat.ReadRefusal` and
  `IdentifierFormat.WriteRefusal`, answer the exception to throw. A read's refusal is handed the very sequence the read
  was given, and a write's `syntax` and `limit` the caller's own `String`.

## 1.1.0 - 2026-12-17

- **Compile again.** Each method that judges or converts a text takes a `CharSequence` in place of a
  `String`, so code compiled against 1.0.x fails with a `NoSuchMethodError` until it is compiled
  again. Source that passes a `String` compiles unchanged and gets the same answers, but for two
  forms ([#29](https://github.com/ltr8-io/ltr8-unicode-identifier/issues/29)):
  - A method reference that has only its own type to be inferred from.
    `Comparator.comparing(Unicode::nfc).reversed()` is a `Comparator<CharSequence>`, and no
    `Comparator<String>`; `var other = Predicate.not(Normalization.NFC::isNormalized)` does not
    compile. A lambda with a typed parameter, or a type stated in place of the `var`, mends each.
  - A literal `null` passed as `alsoAdmitted` in `admits(level, text, from, to, null)`, which always
    threw.
- **A refusal holds nothing of the text, and is safe to log** (ltr8-io/ltr8-io-standards#64,
  [#58](https://github.com/ltr8-io/ltr8-unicode-identifier/issues/58)). The message of a `Violation`
  and of `UnicodeVersion.of` states the rule and the index, and holds no character of the text,
  quoted or named as `U+XXXX`; 1.0.1's held the whole text. A `Violation` still carries its
  `codePoint`. Code that read the text or a code point out of a message reads `index()` and
  `codePoint()`, and a caller that shows the text quotes it itself, with ltr8-unicode-units'
  `io.ltr8.unicode.units.Quote`. Added: `IdentifierProfile.explain(rule, codePoint)`, why the
  profile refuses under a rule, in the words the library's messages put after their subject, for a
  caller that words a refusal itself.
- Added: a range `[from, to)` of a larger text is judged where it stands, by
  `IdentifierProfile.violation` and `identifierEnd`, `Normalization.isNormalized`, and `Unicode`'s
  `joinerPermitted` and `restrictedCharacter`, and by `admits` and `restrictionLevel` with a
  profile. A `Violation`'s index is into the larger text
  ([#29](https://github.com/ltr8-io/ltr8-unicode-identifier/issues/29)).
- Changed: the library depends on `io.ltr8:ltr8-unicode-units` 1.0.0, which counts and steps a text
  for it, and the module requires `io.ltr8.unicode.units`, not transitively
  ([#55](https://github.com/ltr8-io/ltr8-unicode-identifier/issues/55)).
- Changed: `Normalization.NFD`, `NFKC` and `NFKD` tell that ASCII text is normalized without asking
  the JDK, and so without allocating
  ([#29](https://github.com/ltr8-io/ltr8-unicode-identifier/issues/29)).
- **Added: `IdentifierParser<T>`**, a parser of one profile's identifiers
  ([#29](https://github.com/ltr8-io/ltr8-unicode-identifier/issues/29),
  [#30](https://github.com/ltr8-io/ltr8-unicode-identifier/issues/30),
  [#35](https://github.com/ltr8-io/ltr8-unicode-identifier/issues/35),
  [#55](https://github.com/ltr8-io/ltr8-unicode-identifier/issues/55)). It puts a text in the
  profile's form, judges what that makes, and answers it: `parse`, `tryParse` and `isValid`, each of
  a whole text or of a range `[from, to)`. No existing method changes, and none has a bound on a
  length. It is made by `IdentifierParser.builder(profile)`, a `Builder<String>` whose parser
  answers the identifier and throws its refusal.
  - **Lengths.** `minLength` and `maxLength` count the value, the text in the profile's form, which
    is what a caller keeps and compares: `e` and U+0301 are one code point under a profile in NFC.
    They count code points, 256 by default and 2,048 at most, a lone surrogate counting one. A
    caller that bounded the text it was sent bounds it before the parse.
  - **Limits that no option moves**, each an `IdentifierLimitException` with `limit()`, `bound()`
    and `index()`. A text of more than 8,192 code points is refused before it is put in any form:
    `Limit.INPUT_LENGTH`, `bound()` 8,192 and `index()` where the 8,193rd code point starts. A text
    with more than 30 marks in a row is refused whatever its form, `NONE` and `ASCII_CASEFOLD`
    included: `Limit.MARKS_IN_A_ROW`, `bound()` 30, UAX #15's Stream-Safe figure, and `index()`
    where the run's first mark starts in the text passed. The run is counted in the text as written,
    before any form: a mark counts one, and so do U+FF9E and U+FF9F, which NFKC makes marks; a
    default ignorable that is no mark neither counts nor ends a run; anything else ends it
    ([#34](https://github.com/ltr8-io/ltr8-unicode-identifier/issues/34)). A caller's `switch` over
    `Limit` with no default arm: a switch expression does not compile once a limit is added, and a
    switch statement skips it without a word.
  - **Order.** A text is judged in the order the input limit, a lone surrogate, marks in a row,
    `minLength`, `maxLength`, the profile.
  - **The refusals share a sealed base**, `IdentifierParserException`, a sealed abstract
    `IllegalArgumentException` that permits `IdentifierSyntaxException`,
    `IdentifierConstraintException` and `IdentifierLimitException`, so a `catch` of
    `IllegalArgumentException` still catches each. A caller switches over the kinds with no
    `default`; a new kind is a change a caller sees. `IdentifierConstraintException.bound()` is the
    figure a length was held to, and its message states it, as `..., is longer than the parser's
    maxLength, 256 code points`
    ([#62](https://github.com/ltr8-io/ltr8-unicode-identifier/issues/62)). No class declares a
    `serialVersionUID`: refusals are not meant to be serialized, and no serialized form is kept
    between versions.
  - **A refusal holds the rule and an index into the text passed.** `IdentifierSyntaxException`
    carries `rule()` and `index()`, and its message neither quotes the text nor names a code point.
    The index is where the refused character starts in the text passed; where the profile's form
    changed the text, it is the start of the character written that the form made the refused one of
    ([#58](https://github.com/ltr8-io/ltr8-unicode-identifier/issues/58)).
  - **A caller's own value and refusal.** `IdentifierParser.Builder.reading(value, refusal)` answers
    a `Builder<U>` of the options set so far, and leaves the builder it was asked of as it was.
    `IdentifierValue<U>` makes the value, and `IdentifierRefusal<U>` answers a refusal with no
    exception: `syntax(text, from, to, rule, index, value, valueIndex)`, which is given the value
    the form made, where it changed the text, and the index of the character refused in it, -1 where
    there is none; `constraint(text, from, to, constraint, bound)`; and `limit(text, from, to,
    limit, bound, index)`. Each method is required, and the interface is no `@FunctionalInterface`.
    `IdentifierRefusal.of(syntax, constraint, limit)` takes one function for each kind,
    `IdentifierRefusal.throwing()` throws, and `IdentifierRefusal.detail(rule, index)` words a
    refusal as a predicate on the text. `tryParse` answers an `Optional<T>` and never calls the
    refusal; a null value is answered empty. `isValid` calls neither function.

## 1.0.1 - 2026-12-09

- Fixed: `Normalization.NFKC_CASEFOLD` and `Unicode.nfkcCasefold` fold the text in NFD, so two spellings of one text
  fold to one string whatever form each arrives in. The answer changes only for text in neither NFC nor NFD that holds
  U+0345 COMBINING GREEK YPOGEGRAMMENI before a mark of a lower combining class.

## 1.0.0 - 2026-12-08

The first release. It validates identifiers by UAX #31, normalizes text by UAX #15, and finds names that look alike by
UTS #39, with the running JDK's Unicode version and the tables of Unicode 15.0, 15.1, 16.0, 17.0 and 18.0.
