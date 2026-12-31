# Changelog

What each version of `io.ltr8:ltr8-unicode-identifier` changed. Its `MAJOR.MINOR` is the project's, the same in every
port; its patch is this port's own.

## 1.2.0 - YYYY-MM-DD

- **Breaking: `IdentifierParser` and `IdentifierRefusal` are removed**, and `IdentifierFormat` takes their place
  (ltr8-io/ltr8-io-standards#99). Gone are `IdentifierParser` with its `Builder`, `builder(profile)`, `reading`,
  `parse`, `tryParse`, `isValid`, `profile()`, `minLength()` and `maxLength()`; and `IdentifierRefusal` with `syntax`,
  `constraint`, `limit`, `of`, `throwing`, `detail`, `SyntaxFunction`, `ConstraintFunction` and `LimitFunction`.
  Moving from 1.1, below, gives the call that replaces each. A format reads every text a parser of the same
  options read, to the same identifier, and refuses every other for the same reason at the same index. A refusal
  answers the exception to throw, in place of a value, so `IdentifierRefusal.of` has no successor: a caller implements
  the refusal's three methods.
- **Breaking: `IdentifierConstraintException.bound()` and `IdentifierLimitException.bound()` answer a `long`**, in
  place of an `int`.
- **Breaking: a value function may not answer `null`.** A parser's `parse` answered it, and `tryParse` answered it
  empty; a format's `readValue` and `tryReadValue` throw a `NullPointerException` whose message is `the value function
  answered null`.
- **Changed: the messages of `IdentifierConstraintException` and `IdentifierLimitException`** name the format, "the
  format's maxLength" and "the most a format reads", in place of the parser. A message is no contract.
- **Added: `IdentifierFormat`**, which reads and writes an identifier of one profile under one set of options.
  - `IdentifierFormat.builder()` sets `profile`, `minLength(long)`, `maxLength(long)`, `readRefusal` and
    `writeRefusal`, and `IdentifierFormat.STANDARD` is the format of none set, UAX #31's default identifier in NFC. The
    accessors `profile()`, `minLength()` and `maxLength()` answer what is in force, given or by default, the two
    lengths a `long`.
  - `readIdentifier` answers the identifier, `readString` the text as given and `readValue` what an `IdentifierValue`
    given at the read makes; `tryReadIdentifier`, `tryReadString` and `tryReadValue` answer empty in place of
    refusing, and `isValid` a boolean. Each takes a whole text or a range `[from, to)` of one.
  - `write(StringBuilder, String)` appends a text that `readString` reads, and refuses one it would refuse;
    `isWritable`, of a whole text or a range, answers whether it would.
  - `IdentifierFormat.ReadRefusal` has `syntax`, `length` and `limit`, each handed the very sequence the read was
    given, its range and the format, with `throwing()`, the library's exceptions, and `detail(rule, index)`.
    `IdentifierFormat.WriteRefusal` has the same three: `syntax` and `limit` are handed the caller's own `String`, and
    `length` no text; and `throwing()`. Every figure handed is a `long`.
- **Added: `IdentifierFormat.maxLengthCeiling()`**, a `long`: the greatest `maxLength` the builder takes, 2,048 code
  points of the value after its form, from the same source as the builder's check. It is not the limit `INPUT_LENGTH`,
  8,192 code points of the text before its form. A `MAX_LENGTH` refusal whose `bound()` is the format's
  `maxLengthCeiling()` cannot be moved by raising the option (ltr8-io/ltr8-io-standards#118).
- **Added: `IdentifierConstraintException.count()`**, the value's length in code points, the count its `bound()` was
  held to, of a read and of a write: the `count` a caller's `ReadRefusal.length` and `WriteRefusal.length` are handed,
  and -1 on a constraint that bounds no length, of which there is none (ltr8-io/ltr8-io-standards#102). The message is
  unchanged.
- **Added: `Normalization.apply(CharSequence, int, int)`**, a range `[from, to)` of any sequence put into the form: what
  `apply(String)` answers of the range's own text, nothing outside the range read, and a whole `String` already in the
  form answered itself. A range that is not one of the text throws an `IndexOutOfBoundsException`.
- The conformance suite is at version 3 of the case format. The tests read the hub at
  `ec686f6255a1928665003d5ad969ce2b243de3cf`, 2,478 cases in 17 files, and pass the 2,182 that a `CharSequence`
  holds, skipping the 296 of octets alone: every text is written as given, through every read, check and write of the
  format, and a refusal's reason, index or constraint, and the count and the bound of a length, are compared, of a
  read and of a write.

### Moving from 1.1

`IdentifierFormat` takes the place of `IdentifierParser`, and its nested `IdentifierFormat.ReadRefusal` and
`IdentifierFormat.WriteRefusal` the place of `IdentifierRefusal`. The answers are the same: a format reads every text a
parser of the same options read, to the same identifier, and refuses every other for the same reason at the same index.
The words of four messages name a format in place of a parser.

| Removed                                                         | In its place                                                              |
|-----------------------------------------------------------------|---------------------------------------------------------------------------|
| `IdentifierParser<T>`                                           | `IdentifierFormat`, of no type parameter                                  |
| `IdentifierParser.builder(profile)`                             | `IdentifierFormat.builder().profile(profile)`                             |
| `IdentifierParser.Builder<T>`'s `minLength(int)`, `maxLength(int)`, `build` | `minLength(long)`, `maxLength(long)`, `build` on `IdentifierFormat.Builder` |
| `IdentifierParser.Builder.reading(value, refusal)`              | the value given at the read, `readValue(text, value)`, and the refusal on the builder, `readRefusal(refusal)` |
| `parse(text)`, `parse(text, from, to)`                          | `readIdentifier(text)`, `readIdentifier(text, from, to)`                  |
| `parse` of a parser built with `reading`                        | `readValue(text, value)`, `readValue(text, from, to, value)`, of a format built with `readRefusal` |
| `tryParse(text)`, `tryParse(text, from, to)`                    | `tryReadIdentifier`, or `tryReadValue` with the value function            |
| `isValid(text)`, `isValid(text, from, to)`                      | the same on `IdentifierFormat`, and `isWritable` beside it                |
| `profile()`, `minLength()`, `maxLength()`, the last two an `int` | the same on `IdentifierFormat`, the last two a `long`, each the value in force |
| a value function's `null`, answered by `parse` and empty from `tryParse` | none: `readValue` and `tryReadValue` throw a `NullPointerException` |
| `IdentifierRefusal<T>`                                          | `IdentifierFormat.ReadRefusal`, whose methods answer the `RuntimeException` to throw: a refusal answered as a value is a try read's empty |
| `IdentifierRefusal.syntax(text, from, to, rule, index, value, valueIndex)` | `ReadRefusal.syntax(text, from, to, format, rule, index, value, valueIndex)` |
| `IdentifierRefusal.constraint(text, from, to, constraint, int bound)` | `ReadRefusal.length(text, from, to, format, constraint, long count, long bound)` |
| `IdentifierRefusal.limit(text, from, to, limit, int bound, index)` | `ReadRefusal.limit(text, from, to, format, limit, long bound, index)` |
| `IdentifierConstraintException.bound()` and `IdentifierLimitException.bound()`, an `int` | the same, a `long` |
| `IdentifierRefusal.of(syntax, constraint, limit)`, and `SyntaxFunction`, `ConstraintFunction`, `LimitFunction` | none: a `ReadRefusal` of the caller's own, which implements each method |
| `IdentifierRefusal.throwing()`                                  | `ReadRefusal.throwing()`, and `WriteRefusal.throwing()` for a write       |
| `IdentifierRefusal.detail(rule, index)`                         | `ReadRefusal.detail(rule, index)`                                         |

`IdentifierValue` is kept, given at the read. The three exceptions and their sealed base, `IdentifierParserException`,
keep their names.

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
