# ltr8-unicode-identifier

ltr8-unicode-identifier is a Java library for validating names written in Unicode. It says whether a string is a
valid identifier, puts text into a form in which two spellings of one name are equal, and finds names that look alike.
It implements three Unicode standards:

- **Unicode Identifiers and Syntax**
  ([UAX #31](https://www.unicode.org/reports/tr31/))
  says which characters may start a name and which may continue one, the rule behind the identifiers of most
  programming languages. An `IdentifierProfile` is that rule with the characters a format adds or leaves out.
- **Unicode Normalization Forms**
  ([UAX #15](https://www.unicode.org/reports/tr15/))
  defines the forms in which equivalent spellings become one string: `é` may be a single character or an `e`
  followed by a combining accent, and the two are equal only once both are in the same form. `Normalization` is
  NFC, NFD, NFKC and NFKD, with `NFKC_Casefold` for names compared without case.
- **Unicode Security Mechanisms**
  ([UTS #39](https://www.unicode.org/reports/tr39/))
  defends against names that deceive. It gives the characters recommended for identifiers, the skeleton that
  look-alike strings share, as `admin` does with the same word begun by the Cyrillic letter U+0430, and the
  restriction levels that limit how scripts mix in one name. These are methods of `Unicode`, and a
  `ConfusableScope` checks a set of names.

It is the Java port of the ltr8-unicode-identifier project, one library in several languages, whose hub is
[ltr8-io/ltr8-unicode-identifier](https://github.com/ltr8-io/ltr8-unicode-identifier). The project's documentation
is published at https://ltr8.io.

## A first look

`Unicode` is the way in: the library is its methods, the values they return and the enums those take (`Normalization`,
`RestrictionLevel`, `UnicodeVersion`), and an `IdentifierFormat`, made of a profile. Its static methods need no Unicode
version; `Unicode.runtime()` is the version of the running JDK, for those that read a version's tables.

An identifier profile says which strings are names: the UAX #31 shape `Start Continue* (Medial Continue+)*`, each set
drawn from a Unicode property and adjusted, and the form the text must be in.

```java
IdentifierProfile names = Unicode.identifierProfile()   // XID_Start, XID_Continue, NFC
        .startAdd("_")
        .normalization(Normalization.NFKC_CASEFOLD)
        .build();

names.violation("total_count");                                // Optional.empty
names.violation("Total").orElseThrow().rule();                 // NOT_NORMALIZED
names.violation(Normalization.NFKC_CASEFOLD.apply("Total"));   // Optional.empty: "total"

Violation refused = names.violation("2nd_place").orElseThrow();
refused.rule();        // NOT_START_CHARACTER
refused.index();       // 0
refused.codePoint();   // 0x32, the digit 2
refused.message();
// the character at index 0 cannot start an identifier -- its Start characters are XID_Start and '_'
```

`violation` judges a name as it stands. An `IdentifierFormat` takes the name as it was written, puts it in the
profile's form and answers the identifier:

```java
IdentifierFormat format = IdentifierFormat.builder().profile(names).build();
format.readIdentifier("Total");   // "total"
format.readString("Total");       // "Total": the text as given, judged as the identifier is
format.readIdentifier("2nd");     // IdentifierSyntaxException: the text has a character at index 0 that cannot
                                  // start an identifier
```

Two names that read alike share a skeleton, so a set of names can be checked for look-alikes:

```java
Unicode unicode = Unicode.runtime();
unicode.confusable("admin", "\u0430dmin");   // true: Cyrillic a
unicode.firstCollision(List.of("order", "payment", "payrnent"));
// Optional[Collision[first=payment, second=payrnent]]
```

## Requirements

- Java 21 or later.
- JPMS module `io.ltr8.unicode.identifier`, exporting the package `io.ltr8.unicode.identifier`.
- One runtime dependency, [ltr8-unicode-units](https://github.com/ltr8-io/ltr8-unicode-units) 1.0.0
  (`io.ltr8:ltr8-unicode-units`, module `io.ltr8.unicode.units`), which counts a text's code points, and none
  outside the ltr8 libraries.
- Maven coordinates `io.ltr8:ltr8-unicode-identifier:1.1.0`, on Maven Central:

  ```kotlin
  implementation("io.ltr8:ltr8-unicode-identifier:1.1.0")
  ```

  ```xml
  <dependency>
      <groupId>io.ltr8</groupId>
      <artifactId>ltr8-unicode-identifier</artifactId>
      <version>1.1.0</version>
  </dependency>
  ```

## A tour by task

**Is this text an identifier?** `Unicode.identifierProfile()` returns a builder that starts as UAX #31's default
identifier in NFC. A caller states what differs: `startBase`, `continueBase` or `base` for both (`XID`, `ID`, `ASCII`
or `NONE`); `startAdd`, `continueAdd`, `medial` and `exclude`, each adding the code points of a string to its set; and
`normalization`. `build()` refuses a profile that would admit nothing or admit ambiguously, with an
`IllegalArgumentException`, and the builder's `incoherence()` lists why without throwing. The profile answers with the
same names. `violation(text)` returns the `Violation` or empty. `identifierEnd(text, from)` is where the name that
starts at an index ends, for a tokenizer, or that index where none starts; it judges the shape alone, and `violation`
the form and the joiner contexts of the name found. Each judges a range of a larger text too, so a tokenizer need not
copy a name to judge it ([Text is read in place](#text-is-read-in-place)). `isStart(cp)`, `isContinue(cp)`
and `isMedial(cp)` are the profile's character classes and `isIdentifierCharacter(cp)` their union, which leave where a
medial may stand to the other two. `adds(cp)` says whether a code point is one of the profile's own additions.
`Unicode.isXidStart`, `Unicode.isXidContinue`, `Unicode.isIdStart` and `Unicode.isIdContinue` are the bare properties,
and `Unicode.joinerPermitted(text, index)` is UTS #39 §3.1.1.1's rule for the `Unicode.ZWNJ` or `Unicode.ZWJ` at an index,
which every profile applies.

```java
import io.ltr8.unicode.identifier.IdentifierProfile.Base;

IdentifierProfile header = Unicode.identifierProfile()
        .base(Base.ASCII).medial("-").normalization(Normalization.ASCII_CASEFOLD).build();
header.violation("content-type");   // Optional.empty
header.violation("content--type");
// Optional[Violation[rule=MEDIAL_AFTER_MEDIAL, index=8, codePoint=45,
//     message=the character at index 8 follows another medial character]]
```

**Which identifier is this text?** `IdentifierFormat.builder()` makes a format, once, of a profile, the lengths it
admits and its two refusals, and `IdentifierFormat.STANDARD` is the format of none set: UAX #31's default identifier in
NFC, of up to 256 code points. A read puts the text in the profile's form, judges the length of what that makes and
then judges it as `violation` does. Compare and keep the identifier, never the text: `e` and U+0301 read, under a
profile in NFC, as the one character `é`.

| Method                     | Answers                                                                              |
|----------------------------|--------------------------------------------------------------------------------------|
| `readIdentifier(text)`     | the identifier, the text in the profile's form, or throws: the read a `String` field binds to |
| `readString(text)`         | the text as it was given, where `readIdentifier` reads it, or throws as it does       |
| `readValue(text, value)`   | what your `IdentifierValue`, given at the read, makes of the text and the identifier |
| `tryReadIdentifier(text)`, `tryReadString(text)`, `tryReadValue(text, value)` | an `Optional` of each; empty where the text is refused |
| `isValid(text)`            | whether the text reads; it calls no function of yours                                |
| `isWritable(text)`         | whether `write` of the text appends it; here it answers as `isValid` does             |
| `write(sink, string)`      | appends the string as given where `readString` reads it, and otherwise throws, appending nothing |

A `String` has two reads of one shape, `(CharSequence)String`: a caller that binds a field of type `String` by its type
binds `readIdentifier`, the identifier, and names `readString` where it wants the text as given. Each read takes a range
`[from, to)` too, after the text. `minLength` and `maxLength` count the identifier and not the text, so `readString` of
`e` and U+0301 under a profile in NFC and a `maxLength` of 1 answers both characters. An identifier has no parts, so a
`String` is the one thing a format writes, and the text a read of it gives back is the same text and the same
identifier. The identifier a read answers is not always a text the same format reads: a form can make a run of marks
longer than the text holds. `a` and 30 U+0344 read under every form, and under NFC to an identifier of 59 marks in a
row, which the format refuses to write, as it refuses the identifier of NFD, NFKC, NFKD and NFKC_CASEFOLD; only under
NONE and ASCII_CASEFOLD does it go both ways. The hub states each such identifier of its suite as a text of its own,
refused for MARKS_IN_A_ROW, in `choice-marks-in-a-row.identifier-read`, and the tests ask each. That is the one
exception: a write chooses no spelling, so a length bound, which elsewhere in the family can refuse the spelling a
write chooses, never refuses here what was read. `minLength` and `maxLength` count the identifier, which is the same
for the text as given and for the identifier written itself, and `readString` with `write` always goes both ways.

A refusal is by default an `IdentifierParserException`, an `IllegalArgumentException`, and one of three kinds, none a
kind of another. The base is sealed, so a switch over it needs no `default`, and a new kind is a change a caller sees:
it breaks that switch. A read and a write of the same text throw the same exception.

- `IdentifierSyntaxException`: the text is no identifier of the profile. `rule()` is the `Violation.Rule`, one of
  `EMPTY`, `NOT_START_CHARACTER`, `JOINER_OUT_OF_CONTEXT`, `MEDIAL_AFTER_MEDIAL`, `NOT_IDENTIFIER_CHARACTER` and
  `MEDIAL_AT_END`. `index()` is where the character refused starts in the text you passed. Where the profile's form
  changed the text, the character refused may be one the text does not hold, a space of `U+FDFA` in NFKC, and the index
  is the start of the character you wrote that the form made it of. A lone surrogate is refused before anything else of
  the text, whatever the form would make of it.
  A minor version may add a reason; a caller that matches every reason keeps a default arm.
- `IdentifierConstraintException`: the format declines the length of the value, the text in the profile's form, and has
  judged nothing else of it; a refusal of your own is asked for it by `length`. `constraint()` is `MIN_LENGTH` or
  `MAX_LENGTH`, `bound()` the format's `minLength` or `maxLength` that it names, the figure the length was held to,
  and `count()` the value's length in code points, the count that was held to it: of a read and of a write alike, the
  `count` your own refusal's `length` is handed. `U+FDFA` under a profile in NFKC and a `maxLength` of 17 is refused
  with a `count()` of 18. `count()` is -1 on a constraint that bounds no length, of which there is none yet. The
  message states the bound and no count. A minor version may add a constraint; a caller that matches every constraint
  keeps a default arm.
- `IdentifierLimitException`: the text passes a limit no option moves, and was put in no form. `limit()` is
  `INPUT_LENGTH` where it is longer than any format reads, 8,192 code points, with `bound()` 8,192 and `index()` where
  the 8,193rd code point starts; or `MARKS_IN_A_ROW` where it has more than 30 marks in a row, with `bound()` 30 and
  `index()` where the run's first mark starts. Store the text another way, or read it with another reader. A minor
  version may add a limit; a caller that matches every limit keeps a default arm.

Refusals are not meant to be serialized; no serialized form is kept between versions.

**A length is in code points**, so that every port of the library refuses the same texts, and two are counted.
`minLength` and `maxLength` count the value, what you keep and compare: a value may hold 256 code points unless
`maxLength` says otherwise, from 1 to 2,048, and `minLength` is 0 unless it is set. A format answers that 2,048 as
`maxLengthCeiling()`, and a value past it is refused for `MAX_LENGTH` like any other. A `MAX_LENGTH` refusal whose
`bound()` is the format's `maxLengthCeiling()` cannot be moved by raising the option. `e` and U+0301 are one code point
under a profile in NFC, and `U+FDFA` eighteen in NFKC. The text as it is given may hold 8,192 code points at most,
whatever the options: that is the limit `INPUT_LENGTH`, of the text before its form, and no ceiling of an option. It is
told from the text's length in UTF-16 units wherever that settles it, and a text past it is put in no form. A lone
surrogate counts one toward it, and a text that holds one has no value, so is refused for the surrogate whatever its
length.

**Nor may the text hold more than 30 marks in a row**, UAX #15's Stream-Safe figure, whatever the form, `NONE` and
`ASCII_CASEFOLD` included. The run is counted in the text as you wrote it: a mark counts one, and so do U+FF9E and
U+FF9F, which NFKC makes marks; a default ignorable that is no mark neither counts nor ends a run, since
`NFKC_CASEFOLD` removes it; anything else ends it. The JDK puts a run of marks in order in time that grows with the
square of the run, and a letter and 8,191 marks took a tenth of a second in NFC.

With the two limits, a form takes time linear in the text. The marks limit bounds the sort: a form puts in order no
run longer than those the limit passes, which a form may lengthen, since U+1F82 and 30 U+0344 are 63 marks in a row in
NFD. What costs most is what a form makes of the text, not the sort. On Apple silicon, under JDK 26, at 8,192 code
points: `NFKC_CASEFOLD` makes U+FDFA eighteen code points, and takes about 11 ms over 8,192 of them, and U+3300 about
7 ms; the other forms take at most about half a millisecond over the texts measured. The slowest read measured is a
refusal at the end of a long text that `NFKC_CASEFOLD` changes, U+1F82 and tag characters it removes, say, whose index
into the text is found by putting prefixes in the form: 20 to 25 ms. A text of 30 UTF-16 units or fewer is not read
for marks at all, and a longer one costs under 1 ns a character for them, which adds about a quarter to the time
of reading 2,040 characters of Devanagari or Han. The order is the length limit, a lone surrogate, marks in a row,
`minLength`, `maxLength`, and then the profile.

**How do I build my own value, or word my own refusal?** Give a read a value function, an `IdentifierValue`, and give
the builder a refusal, an `IdentifierFormat.ReadRefusal`, nested in the format, which answers the exception a refused
read throws:

```java
import io.ltr8.unicode.identifier.IdentifierFormat.ReadRefusal;

record Column(String name, int at) {}

IdentifierFormat columns = IdentifierFormat.builder().profile(names).maxLength(64).readRefusal(new ReadRefusal() {
    public RuntimeException syntax(CharSequence text, int from, int to, IdentifierFormat format, Violation.Rule rule,
                                   int index, Optional<String> value, int valueIndex) {
        return new BadColumn("the column " + ReadRefusal.detail(rule, index));
    }
    public RuntimeException length(CharSequence text, int from, int to, IdentifierFormat format,
                                   Constraint constraint, long count, long bound) {
        return new BadColumn("the column is " + count + " characters, longer than " + bound);
    }
    public RuntimeException limit(CharSequence text, int from, int to, IdentifierFormat format, Limit limit,
                                  long bound, int index) {
        return new BadColumn(switch (limit) {
            case INPUT_LENGTH -> "the column is longer than " + bound + " characters, the most read";
            case MARKS_IN_A_ROW -> "the column has more than " + bound + " marks in a row";
            default -> "the column passes a limit of " + bound;
        });
    }
}).build();
IdentifierValue<Column> column = (text, from, to, value) -> new Column(value, from);

columns.readValue("total, 2nd", 0, 5, column);    // Column[name=total, at=0]
columns.readValue("total, 2nd", 7, 10, column);   // BadColumn: the column has a character at index 7 that cannot
                                                  // start an identifier
columns.tryReadValue("2nd", column);              // Optional.empty, and no BadColumn is made
```

- **The value function** is given the text, its range and the identifier in the profile's form. It is called once for a
  text that `readValue` or `tryReadValue` reads, and never for one refused, nor by `isValid`. A rule of your own, a
  pattern or a list of names, is judged there. One format serves every value function.
- **The read refusal** is given the very sequence the read was given, the same reference and not a copy, its range, the
  format that refused, whose options it can read back, and what the exception would carry. `syntax` is given the rule
  and the index into the text, from its start and not from the range's; `length` the constraint, the value's length in
  code points and the bound it breaks; and `limit` the limit, its figure and its index. Every figure is a `long`. Where
  the form changed the text it is given what the form made, `value`, and the index of the character refused in it,
  `valueIndex`, which a message that shows the character reads it at. Where the form emptied the text the refusal is
  `EMPTY`, `value` is `Optional.of("")` and `valueIndex` 0. Elsewhere, and wherever the text holds a lone surrogate,
  which is refused before any form, `value` is `Optional.empty()` and `valueIndex` -1.
  `ReadRefusal.detail` words a refusal with neither, as the exception's `detail()` and message do.
  `ReadRefusal.throwing()` answers the library's exceptions, which a format given none throws. Only a read that throws
  calls it: a try read answers a refusal empty, and `isValid` false.
- **The write refusal**, an `IdentifierFormat.WriteRefusal`, given by `writeRefusal`, is given the same reasons and
  indexes as the read's. Its `syntax` and `limit` are given the caller's own `String`, the same reference, each index
  into it, and its `length` is given no text, as in every format of the family: the format, the constraint, the
  value's length and the bound. Nothing is spelled or copied to hand anything over, so a refused write allocates what
  judging the text does, as a refused read of it does. `WriteRefusal.throwing()` answers what a read of the text
  throws.
- **A message of your own**, one that quotes the text, say, takes its reason from the profile:
  `profile.explain(rule, codePoint)` is what the library's messages say after their subject, such as
  `cannot start an identifier -- its Start characters are XID_Start and '_'`. It names the profile's characters and
  none of the text; the code point refused chooses the reason a refused start is given, and is not named.
- **A refusal answers every kind**, `syntax`, `length` and `limit`, since every format has a bound on a length and a
  limit whatever you set, and none of its methods has a default.
- **The options read back are those in force.** `profile()`, `minLength()` and `maxLength()` answer what the builder
  was given, or the default where it was given none: the default identifier in NFC, 0 and 256 code points.

What a value function returns or throws is the read's. A value function may not answer null: every read through it,
`readValue` and `tryReadValue` alike, throws a `NullPointerException` whose message is `the value function answered
null`.
What a refusal answers is thrown, and what it throws itself is thrown in its place. A format is immutable, and safe to
share between threads where its refusals are.

**Is this character space, or invisible?** The properties `java.lang.Character` lacks are static methods of `Unicode`.
`isWhitespace(cp)` is Unicode's White_Space, which `Character.isWhitespace` is not; `isPatternWhitespace(cp)` is the
eleven characters a syntax following UAX #31 reads as space between tokens, a set that never changes; and
`isDefaultIgnorable(cp)` is a character rendered as nothing where it is not supported, so that text holding one can
read as the text without it. `joiningType(cp)` is Joining_Type, how a character joins its neighbours in a cursive
script, and `isVirama(cp)` the sign that joins an Indic conjunct: the two properties a rule about a joiner's context
reads.

```java
Unicode.isWhitespace('\u00A0');          // true: no-break space, which Character.isWhitespace refuses
Unicode.isPatternWhitespace('\u00A0');   // false
Unicode.isPatternWhitespace('\u200E');   // true: LEFT-TO-RIGHT MARK
Unicode.isDefaultIgnorable('\u00AD');    // true: soft hyphen
Unicode.joiningType('\u0628');           // DUAL_JOINING: ARABIC LETTER BEH
Unicode.isVirama('\u094D');              // true: DEVANAGARI SIGN VIRAMA
```

**Which form do I compare in?** `Normalization` is `NONE`, `NFC`, `NFD`, `NFKC`, `NFKD`, `NFKC_CASEFOLD` or
`ASCII_CASEFOLD`. `apply(text)` puts text into the form and `isNormalized(text)` says whether it already is. A form
is a `UnaryOperator<String>`, so it stands where a function over text is wanted, as in
`names.map(Normalization.NFKC_CASEFOLD)`. `Unicode.nfc`, `Unicode.nfkc` and `Unicode.nfkcCasefold` are the same
forms as static calls. `NFKC_CASEFOLD` folds the text in NFD, as the Unicode Standard's identifier caseless match
does (D147), so two spellings of one text fold to one string whatever form each arrives in.

```java
Normalization.NFKC.apply("\uFB01le");                // "file", from the fi ligature
Normalization.NFKC_CASEFOLD.apply("Stra\u00DFe");    // "strasse"
Normalization.ASCII_CASEFOLD.apply("Content-Type");  // "content-type"
Normalization.NFC.isNormalized("cafe\u0301");        // false: e and a combining acute
Normalization.NFKC.apply("x = \uFB01le;", 4, 7);     // "file", of the range [4, 7) alone
```

`apply(text, from, to)` puts a range of any `CharSequence` into the form, and answers what `apply` answers of the
range's own text: nothing outside the range is read, and a whole `String` already in the form is answered itself.

**Does this name read like another?** `unicode.skeleton(text)` is UTS #39's skeleton: two strings are confusable
exactly when their skeletons are equal. `unicode.confusable(first, second)` asks it of two strings, a string never
being confusable with itself, `unicode.firstCollision(names)` checks a whole set, and a `ConfusableScope` takes names
one at a time: `add(name)` reports the earlier name it reads alike with, `lookAlike(name)` asks the same and adds
nothing, and `size()` counts the names held. A skeleton folds no case, so `PayPal` and `paypal` are not confusable:
fold names compared without regard to case first, with `NFKC_CASEFOLD`. From Unicode 15.1 a skeleton leaves out the
characters that render as nothing, as UTS #39 does from that version, so a soft hyphen or a joiner inside a name does
not tell it from the name without one.

```java
ConfusableScope keys = Unicode.runtime().confusableScope();
keys.add("l0g");   // Optional.empty
keys.add("I0g");   // Optional[Collision[first=l0g, second=I0g]]
```

**Should this character be in a name at all?** `unicode.isIdentifierAllowed(cp)` is UTS #39's General Security
Profile, which drops obsolete, technical and limited-use characters. `unicode.restrictedCharacter(text, profile)`
applies it to a name, counting the profile's own additions as allowed.

**Does this text mix scripts?** `unicode.scriptExtensions(cp)` is the set of scripts a character is used with: its
Script_Extensions where the version lists one, as U+0640 ARABIC TATWEEL is used with Arabic, Syriac and others, and its
Script otherwise. `RestrictionLevel` is UTS #39 §5.2's levels, from `ASCII_ONLY` to `UNRESTRICTED`, and
`unicode.admits(level, text)` judges text by one, from those sets as §5.1 resolves them: Han with kana is one script,
Japanese, and Latin with U+064B ARABIC FATHATAN two. `admits(level, text, alsoAdmitted)` adds script combinations
the caller allows, `restrictionLevel(text)` names the tightest level the text meets in one scan, and `scripts(text)`
names the scripts a refusal mixed. They judge scripts alone: §5.2
also asks that every character be `Identifier_Status=Allowed` at each level but `UNRESTRICTED`
(`level.restrictsCharacters()`), which is `restrictedCharacter(text, profile)`. `admits(level, text, profile)` and
`restrictionLevel(text, profile)` judge the level entire, and only the second answers `UNRESTRICTED`:

```java
Unicode unicode = Unicode.runtime();
String name = "id_\u043F\u043E\u043B\u044C";   // Latin and Cyrillic
unicode.admits(RestrictionLevel.MODERATELY_RESTRICTIVE, name);                       // false
unicode.admits(RestrictionLevel.MODERATELY_RESTRICTIVE, name,
        List.of(Set.of(UnicodeScript.LATIN, UnicodeScript.CYRILLIC)));               // true
unicode.restrictionLevel(name);                                                      // MINIMALLY_RESTRICTIVE
unicode.scripts(name);                                                               // [LATIN, CYRILLIC]
```

A level judges one string alone and refuses every mixed-script name it does not admit; where the names of a set are
known, a `ConfusableScope` refuses only a real collision.

## Moving from 1.1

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

## Rules a newcomer meets

- **A code point is an `int`, text is a `CharSequence`, and an index counts UTF-16 units.** The ranges a method judges,
  the position `Unicode.joinerPermitted` takes, and a `Violation`'s `index` are all into the sequence passed. What is
  kept, or is configuration, is a `String`: the names of a `ConfusableScope` and of `firstCollision`, the characters a
  profile's builder adds, and a version's text.
- **A check returns a `Violation`; it does not throw.** `IdentifierProfile.violation` and
  `Unicode.restrictedCharacter` return `Optional<Violation>`, empty when the text passes, and
  `IdentifierProfile.Builder.incoherence` a `List<Violation>`. Its `rule`, `index` and `codePoint` are the contract: a
  caller routes on the rule and points at the index and code point, each -1 where a refusal has no place, as an
  empty text has none. Its `message` is not: it is English for a person, and may change. It names the character by its
  index alone, and a profile's own characters as `U+XXXX`.
- **A profile judges text already in its form.** `violation` refuses text that is not in the profile's `Normalization`
  rather than normalising it. Put the text into the form first and store it that way; equal names are then equal
  strings. An `IdentifierFormat` does it for you, and the identifier it answers is the one to store.
- **ZWNJ and ZWJ are `XID_Continue`, and a profile admits them only where they shape text.** `violation` admits a joiner
  only in UTS #39 §3.1.1.1's contexts: under an NFC profile, a Persian word that needs ZWNJ passes and `ad`, U+200C,
  `min` does not. `NFKC_CASEFOLD` removes both joiners, so a profile in that form admits neither. The property holds
  the joiners from Unicode 15.1; `isXidContinue` and `isIdContinue` answer the same on Java 21, whose Unicode is 15.0.
- **Data never throws, but at a format's read and write; a caller's error does, at once.** `IdentifierFormat`'s reads
  and its write throw for a text they refuse, and the try reads and `isValid` are there for a caller who wants no
  exception.
  Other input that is data has an answer, and where a rule cannot hold on it the answer is the refusing one. An `int`
  outside 0..10FFFF is no code point: every predicate answers false and `Unicode.joiningType` answers `NON_JOINING`.
  Empty text has an answer, and an identifier profile's `violation("")` is an `EMPTY` violation with no place. An index
  in bounds that is not at the character a rule is about answers false, so `Unicode.joinerPermitted` is false off a
  joiner. `null`, or a collection holding `null`, throws `NullPointerException`, and an index or range outside the text
  `IndexOutOfBoundsException`, each before any other effect. Text not in the form a method requires, NFC for
  `Unicode.joinerPermitted`, stays a precondition, since a check on every call would undo the cheap valid path: the
  answer is unspecified, and never an exception. `UnicodeVersion.of` parses configuration, so a version not carried is
  an `IllegalArgumentException`, and so is an incoherent profile to `IdentifierProfile.Builder.build` and a length to
  `IdentifierFormat.Builder.build`.
- **Everything is immutable and thread-safe, save one.** The classes are static functions and immutable values; a
  `ConfusableScope` is a mutable set for one thread.
- **Text already in a form comes back as itself.** Every form's `apply` returns the same instance when nothing
  changes, so a caller that normalises before every comparison keeps the one string. `NFC.isNormalized` allocates
  nothing on text with no character at or above U+0300, which is most names.

## Text is read in place

A text to judge may stand in a larger one, a parser's buffer for one. Every method that judges text takes any
`CharSequence`, whole or as a range `[from, to)`, and reads it there by index: `IdentifierProfile.violation` and
`identifierEnd`, `IdentifierFormat.isValid`, `Normalization.isNormalized` and `apply`, and `Unicode`'s
`joinerPermitted`, `restrictedCharacter`, `admits`, `restrictionLevel` and `scripts`.

```java
StringBuilder buffer = new StringBuilder("{ total_count: 3 }");
int end = names.identifierEnd(buffer, 2, buffer.length());   // 13
names.violation(buffer, 2, end);                             // Optional.empty, and nothing was copied
names.violation(buffer, 2, 14).orElseThrow().index();        // 13: the colon's place in the buffer
```

- A range is judged as its substring would be, and nothing outside it is read: not the other half of a surrogate pair
  the range cuts, nor a letter beside it that would have put a joiner in context. An index answered, in a `Violation`
  and in its message, is into the sequence passed.
- The sequence must not change during a call, and nothing retains it after the call returns.
- **A refusal holds nothing of the text, and is safe to log.** The message of an exception, of a `Violation` and of
  `UnicodeVersion.of` states the rule and the index, and holds no character of the text or of what its form made,
  quoted, named or otherwise. An exception has no cause. A caller that shows the text quotes it itself, with
  ltr8-unicode-units' `io.ltr8.unicode.units.Quote`, which reads it in place.
- **What copies.** `java.text.Normalizer`
  takes a whole `String`, so `isNormalized`, and with it `violation`, copies a range, or a sequence that is not a
  `String`, where only the JDK can tell the form:

  | Form                             | Copies a range that holds        |
  |----------------------------------|----------------------------------|
  | `NONE`, `ASCII_CASEFOLD`         | nothing: it is never copied      |
  | `NFC`                            | a character at or above U+0300   |
  | `NFD`, `NFKC`, `NFKD`            | a character beyond ASCII         |
  | `NFKC_CASEFOLD`                  | a character beyond ASCII, unless an ASCII capital before it settles the answer |

  `IdentifierFormat.isValid` copies as `violation` does, and copies a range that is not in the form, to normalize it.
  Every other read of a text that passes is without a copy, and allocates nothing but the set `scripts` answers.
- **In place is not always faster.** In a program that passes several kinds of sequence, copying a short text to a
  `String` first can be: with three kinds in use beside `String`, `violation` of a 21-character name in a
  `StringBuilder` took about 160 to 190 ns in place and 40 ns copied. A `String`
  keeps most of its speed whatever else is passed.
- `IdentifierFormat`'s reads answer a `String`, and so copy a range they read. A whole `String` in the form already is
  answered itself, by `readIdentifier`, and a whole `String` by `readString` whatever its form; a text of more than
  8,192 code points, or with more than 30 marks in a row, is refused with no copy. A value function that captures
  nothing and builds nothing, and a refusal that answers an exception it holds, add nothing to what a read allocates,
  and a write of a `String` in the form into a sink of room enough allocates nothing (`./gradlew parseAllocation`).
- `Normalization.apply(text, from, to)` copies the range once where the form is told without the JDK's normalizer,
  as the table above has it, and that copy is the answer: a whole `String` in the form is answered itself, with no
  copy. Any other range is copied into a `String` and put in the form as `apply(String)` puts it, since the JDK's
  normalizer takes the `toString()` of what it is given, and a view of the range would be copied just the same.
- A method that answers a text otherwise takes it whole: `Unicode.nfc`, `nfkc`, `nfkcCasefold`, `skeleton` and
  `confusable`. It copies a sequence that is not a `String` into one first.

## Unicode version

Most properties are read from the running JDK: `java.lang.Character` (General_Category, Script, the identifier
properties) and `java.text.Normalizer`. A table that differs between versions only at newly assigned code
points is carried at the newest version and read only where the JDK assigns. UTS #39's two data files,
`IdentifierStatus.txt` and `confusables.txt`, and `ScriptExtensions.txt`, whose property the JDK does not expose,
change for characters that already existed, so they are carried for each `UnicodeVersion` (15.0, 15.1, 16.0, 17.0 and
18.0, what Java 21 to 28 ship), and a `Unicode` answers from one version's three: `isIdentifierAllowed(cp)`,
`skeleton(text)` and `scriptExtensions(cp)`, and `admits(level, text)`, which judges a restriction level's script
conditions by them.

`Unicode.runtime()` is the JDK's version. The JDK states none, and one code point does not prove it: an update release
may carry a single character of a later version, as the updates of Java 8 and 11 took U+32FF from Unicode 12.1. So the
first call compares the JDK's General_Category at every code point with a fingerprint of each carried version, a pass
of about 15 ms, once; an exact match is the version.

A JDK that matches none, one newer than every table or one with a character backported, gets the newest version all
of whose newly assigned characters it assigns (the oldest, if none), and one warning through `System.Logger` naming
that version.

`Unicode.ofVersion(UnicodeVersion.V16_0)` forces a version. It changes those three tables and the rules a skeleton
and a restriction level apply, and nothing else: a rule is its version's, as the tables are -- whether a skeleton
removes the default ignorable code points (from 15.1), the writing systems UTS #39 §5.1 adds to a script set (Hntl
from 18.0) and UAX #31 Table 5's Recommended scripts (Bopomofo until 16.0). General_Category, Script, the identifier
properties and normalization stay the JDK's. A version newer than the JDK's names scripts the JDK's `UnicodeScript`
has no constant for, and `scriptExtensions` leaves those out.

**A forced version answers as that version does only for text whose every character both it and the JDK assign.**
Where the two disagree about a character, the tables are the forced version's and its Script and decomposition the
JDK's, and the answer is neither version's own:

- **Forced newer than the JDK.** A character the JDK does not assign has the Script Unknown, whatever the forced
  tables say of it. On Java 21 forcing 15.1, U+2EBF0, a Han ideograph new in 15.1, is `Identifier_Status=Allowed`
  and Han text holding it is not single-script; and two scripts the JDK cannot name are one script, Unknown. A
  script set cut to the scripts the JDK names can part two characters that share only a script it lacks: U+0CE6 and
  U+A8F1 share Tulu-Tigalari from 16.0, and are mixed-script on Java 21. A character that gained a decomposition
  after the JDK's version is its own skeleton.
- **Forced older than the JDK.** A character newer than the forced version keeps the JDK's Script and
  decomposition, so text holding one can meet a level that version would refuse. No such character is
  `Identifier_Status=Allowed` in the forced version, so `restrictedCharacter` and the forms that take a profile
  refuse it.

For the same answer on every Java, force a version no newer than the oldest Java's and admit only the characters
that version allows: each of them is assigned on every one of those Javas. `Unicode.latest()` forces the newest
version carried, 18.0, which is the same tables on every Java and is newer than every released Java's own.

## What it implements

| Type                             | Implements                                                         | Data                            |
|----------------------------------|--------------------------------------------------------------------|---------------------------------|
| `Unicode` (static)               | UAX #31 `XID_Start`, `XID_Continue`, `ID_Start`, `ID_Continue`      | JDK, less two carried lists     |
| `Unicode` (static)               | UAX #15 NFC; `toNFKC_Casefold` (The Unicode Standard §3.13)        | JDK, carried default ignorables |
| `Unicode` (static)               | UCD `Default_Ignorable_Code_Point`                                 | carried                         |
| `Unicode` (static)               | UCD `White_Space` and `Pattern_White_Space`                        | carried                         |
| `Unicode`, `JoiningType`         | UCD Joining_Type and `Canonical_Combining_Class=9`                 | carried, JDK General_Category   |
| `Normalization`                  | UAX #15 NFC, NFD, NFKC, NFKD; `toNFKC_Casefold`; ASCII case folding | JDK                             |
| `IdentifierProfile`              | UAX #31 R1 default identifier syntax, with a profile               | the rows above and below        |
| `IdentifierFormat`               | the profile over a text it normalizes, of a limited length         | the row above                   |
| `Unicode`, `UnicodeVersion`      | UTS #39 §3.1 `Identifier_Status=Allowed` and §4 `skeleton()`       | carried, per version            |
| `Unicode`, `UnicodeVersion`      | UAX #24 Script_Extensions                                          | carried per version, JDK Script |
| `Unicode` (static)               | UTS #39 §3.1.1.1 limited contexts for ZWNJ and ZWJ                 | carried, JDK General_Category   |
| `ConfusableScope`                | UTS #39 §4 distinctness over a set of names                        | `Unicode`                       |
| `Unicode`, `RestrictionLevel`    | UTS #39 §5.1 resolved script set and §5.2 restriction levels       | Script_Extensions, per version  |

Not covered: UAX #31's immutable identifiers (R2), pattern syntax (R3) and hashtags; and UTS #39's
`Identifier_Type`, `bidiSkeleton()`, mixed-number detection and whole-script confusable sets. Without
`bidiSkeleton()` a skeleton reads text in the order it is stored, which UTS #39 names `internalSkeleton` from 16.0.
General_Category and Script are `java.lang.Character`'s and are not wrapped here.

## Building

```
scripts/fetch-references.sh      # fetches the Unicode data files and the stated cases the tests read
./gradlew build                  # compiles, generates the Javadoc and runs the tests
./gradlew publishToMavenLocal    # installs io.ltr8:ltr8-unicode-identifier:1.1.1-SNAPSHOT in ~/.m2
./gradlew generateUnicodeTables  # rewrites the carried tables from the Unicode data files
```

The build compiles for Java 21 on whichever JDK runs it, 21 or later, and the tests run on that JDK and against its
Unicode version. To test on another, run the build with `JAVA_HOME` set to it.

The Unicode data files the tables are generated from, and the tests hold them to, are in `ucd/` of
[ltr8-io/ltr8-unicode-identifier](https://github.com/ltr8-io/ltr8-unicode-identifier), the repository of what this
library's implementations in each language share: each file as unicode.org serves it, and `SOURCES.txt` there names
where each came from. `conformance/cases/` there states texts and the answer a parser of identifiers gives each,
worked out from the standards, and the tests ask this library every one that a `CharSequence` can hold.
`scripts/fetch-references.sh` checks both directories out into `.references/`, at the commit the script pins. The
tests need them, and the table generator the first, and the build says so where one is absent; compiling and the jars
need only what is committed. Neither is any part of the published jar.

## Issues and contributions

Every port of the project answers the same questions, and the ports agree on a version's `MAJOR.MINOR`, which means the
same answers in each on hosts of one Unicode version, but for the
[differences the hub lists](https://github.com/ltr8-io/ltr8-unicode-identifier/blob/main/docs/differences.md). The patch
is each port's own: a fix to that port alone, which changes no answer the suite asks for and moves no other port's
number. The project's conformance suite at version `MAJOR.MINOR` is the hub at the tag `vMAJOR.MINOR.0`.

A problem with this library, or with the project, is reported at the hub's
[issues](https://github.com/ltr8-io/ltr8-unicode-identifier/issues), whichever port it concerns. Pull requests are
not accepted here: the ports must answer alike, so a change is made by the project across every port at once, from
an issue at the hub, which a pull request to one port cannot do. The hub's
[CONTRIBUTING.md](https://github.com/ltr8-io/ltr8-unicode-identifier/blob/main/CONTRIBUTING.md) gives the policy in
full.

## Origin

ltr8-unicode-identifier was written for [TSON](https://tson.io) (Typed Schema Object Notation), whose names are
identifiers under a profile and are checked for look-alikes. It was developed as the module `ltr8-unicode` of TSON's
Java implementation, [litterat/ltr8-io-tson-java](https://github.com/litterat/ltr8-io-tson-java), and moved here
with its history because it knows nothing of TSON and is useful without it.

## Licence

Copyright (c) 2026, [Litterat Pty Ltd](https://litterat.io).

Apache License 2.0; see [LICENSE](LICENSE).

The tables the library carries are derived from data files of the Unicode Character Database and of UTS #39, which
are Copyright © 1991-2026 Unicode, Inc. and published under the
[Unicode License V3](https://www.unicode.org/license.txt). [NOTICE](NOTICE) says so, and each jar the build makes
carries the licence, the notice and the Unicode License's own notice as `META-INF/LICENSE`, `META-INF/NOTICE` and
`META-INF/LICENSE-unicode.txt`.
