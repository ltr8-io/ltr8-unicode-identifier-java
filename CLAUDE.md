# ltr8-unicode-identifier — Unicode identifiers and their security

A Java library, `io.ltr8.unicode.identifier`: Unicode Character Database properties and the algorithms over them,
each to its Unicode standard: identifier properties and profiles (UAX #31), normalization forms (UAX #15,
NFKC_Casefold) and UTS #39's security mechanisms — identifier status, confusable skeletons over a set,
joining-control contexts and restriction levels. It has one dependency, of the ltr8 family: ltr8-unicode-units 1.0.0
(`io.ltr8:ltr8-unicode-units`, module `io.ltr8.unicode.units`). A text's length in code points, the
first lone surrogate of a range and a code point's `U+` name are that library's, and
this one holds no copy of them; where the JDK answers one alike and faster, ltr8-unicode-units takes the JDK's answer
itself, and this library does not go round it. The one copy is the step from a code point to the next within a range,
`TextRange.codePointAt` and `codePointBefore`, held to `CodePoints.at` and `before` by a test: those check their index
on every call, and a loop over a name that passes takes twice as long through them. IDNA2008 is not here: it is a
protocol over this library's public properties, and belongs to whatever implements host names. What a format chooses —
its own profile, the policy it applies, the words of a refusal — belongs to the format.

`README.md` is the account a consumer reads. Outstanding work is the hub's issues, and this repository keeps no list
of its own.

This repository is the Java port of the ltr8-unicode-identifier project, one library in several languages, managed
from its hub, `../ltr8-unicode-identifier` (`ltr8-io/ltr8-unicode-identifier`). The hub holds what every port
shares: the issues, the Unicode data files (`ucd/`), the comparison of the ports' answers (`conformance/`), each
question's name in each language (`docs/surface.md`), the differences that are deliberate (`docs/differences.md`)
and the rules of a release (`docs/releasing.md`).

- **No port is the reference.** Two ports that differ are settled by the standards, UAX #31, UAX #15 and UTS #39,
  for the Unicode version asked, and never by what another port answers.
- **A change starts from an issue at the hub**, which commits and pull requests reference as
  `Refs ltr8-io/ltr8-unicode-identifier#N` and never close: an issue that names ports is closed at the hub, when its
  fix is released in every port it names. No issue is opened in this repository, and no pull request is taken from
  outside the project: a change is made across every port at once.
- **The ports agree on `MAJOR.MINOR`, and the patch is this port's own.** Every port at `X.Y` gives the answers of the
  conformance suite at `X.Y`, which is the hub at the tag `vX.Y.0`, on hosts of one Unicode version, but for the
  differences `docs/differences.md` lists. A minor or major version changes what a caller sees, and is released in
  every port together. A patch fixes this port alone: a defect against the suite, the cost, the build, or packaging
  that Java alone needs and that breaks no dependent. It changes no answer the suite asks for, and moves no other
  port's number. A prerelease, `-SNAPSHOT`, is this port's own and claims no alignment.

The library was developed as the module `ltr8-unicode` of the TSON Java implementation, and the commits before the
build stood alone are that module's, with its files at the root: an issue or pull request such a message names is
that repository's (`litterat/ltr8-io-tson-java#N`). A bare `#N` in a message since is this repository's own.

## Build

```
scripts/fetch-references.sh      # the Unicode data files and the stated cases, into .references/, at the commit it pins
./gradlew build                  # compiles, generates the Javadoc (doclint) and runs the tests
./gradlew test --tests "io.ltr8.unicode.identifier.RestrictionLevelTest"
./gradlew generateUnicodeTables  # rewrites io.ltr8.unicode.identifier.data from the fetched data files
./gradlew parseAllocation        # what each read and write of an identifier allocates, in the interpreter; `test` runs it
./gradlew publishToMavenLocal    # unsigned, and needs no key
scripts/check-line-length.sh     # lines this working tree adds over 125 characters
```

The build compiles for Java 21 on whichever JDK runs it, the tests and the table generator included. The tests run
on that JDK and judge its Unicode version, so a change is tested on Java 21 and on the latest by running the build
under each (`JAVA_HOME`); a change to a table or to version detection is run on a Java of every carried version.

JDKs on the development machine are installed with SDKMAN, one directory a version under
`~/.sdkman/candidates/java/` (list it for what is there): `JAVA_HOME=~/.sdkman/candidates/java/<version> ./gradlew build`.

The Unicode data files are not in this repository. They are in `ucd/` of `ltr8-io/ltr8-unicode-identifier`, the
repository of what the ports of this library share: each file as unicode.org serves it, one directory a Unicode
version, and a data file is added there and never here. `scripts/fetch-references.sh` checks out its `ucd/` and its
`conformance/cases/`, and nothing else of it, into the gitignored `.references/` at one commit, a full SHA which the
script states and nothing else does, so the files a table is generated from, and the cases this library is held to,
change with that line. It fetches nothing where the commit is already checked out, and `--force` fetches from scratch.

`conformance/cases/` states texts and the answer a parser of identifiers gives each, worked out from the standards
and never taken from a port. `HubVectorsTest` asks every case through every public read, try read, check and write of
an `IdentifierFormat` of the case's options, and of `STANDARD` where the case sets none: whole and of a range of a
larger text, of a `String` and of a `CharSequence` that records what is read of it, with the library's exceptions, with
a caller's refusals and with refusals that fail where a quiet read calls them; and every form of the case's
`Normalization` of an identifier read. Every call goes through `Entries`, one handle a public method, looked up by its
signature. It reads through `io.ltr8.vectors.HubSuite`, this port's copy, with changes of its own, of the reader that
the ltr8 libraries with cases of this format share, and is written to version 3 of the case format, the contract in
the `README.md` there; it refuses a suite of any other version. It skips the cases of octets alone, which no
`CharSequence` holds and the hub's `docs/differences.md` declares, and asserts how many it ran and skipped, how many
cases' counts it compared, how many values refused for a length it wrote again, and how often it asked each entry
point. `HubRunnerTest` and `HubVectorsEntryTest` prove each comparison by an answer planted wrong. Without the cases,
or with a checkout at another commit than the pin, it fails and says to run the script. Moving the pin changes those
figures where it brings new cases. Where a case and this library differ, the standards say which is right, and the
case is never changed here.

Gradle fetches nothing. The tests and `generateUnicodeTables` read the files, and without them fail before they
start, naming the script; no test is skipped for want of a file. Everything else builds from what is committed, the
tables and `LICENSE-unicode.txt`: `./gradlew classes`, the jars and `publishToMavenLocal`. CI fetches before it
builds.

Three source sets: `main` is the library, `tables` the generator, with the fetched data files as its resources,
which no jar carries, and `test` reads the data files through the generator's parser. The generator's output is
committed, and CI fails where a committed table is not what the generator writes.

## Shipping a change

Every change reaches `main` through a pull request, prose included, and nothing is committed to `main` directly.
`main` is protected: it takes only a pull request whose checks passed, and the checks required are CI's jobs by the
names its matrix gives them, `Java 21` and `Java 27`, which move when the matrix does. A commit to a branch waits for
nothing; only a release waits for the owner's word (Releasing).

1. The hub issue the work starts from (`gh issue view <n> -R ltr8-io/ltr8-unicode-identifier`): the defect or the
   goal, with its reproduction, and the record of why. It exists before the work does. No issue is opened in this
   repository; where the work has none at the hub, say so and wait for it.
2. A branch off an up-to-date `main`.
3. The checks below, all passing, before the pull request is opened.
4. Each commit's message ends `Refs ltr8-io/ltr8-unicode-identifier#N`, then the co-author line, and the pull
   request names the issue the same way. Never a closing keyword (`Closes`, `Fixes`), in a commit or in the pull
   request: it would close the hub issue at the merge, and an issue that names ports closes when its fix is released
   in every port it names.
5. `git push -u origin <branch>`, then `gh pr create --base main`.
6. A CI result is believed only once it is matched to the head commit's SHA. `gh pr checks --watch` can return at once
   with the previous commit's finished run:

   ```
   SHA=$(git rev-parse HEAD)
   gh run list --branch "$(git branch --show-current)" --json headSha,databaseId,status,conclusion \
     --jq ".[] | select(.headSha == \"$SHA\")"
   gh run watch <id> --exit-status        # never piped: a pipe reports the last command's status
   gh run view <id> --json headSha,status,conclusion
   ```

7. A pull request of code is assessed by an agent that did not write it, given the project and the pull request and
   nothing else: not the writer's session, nor the manager's brief or conclusions. A finding goes back to the writer,
   and the pull request is assessed again. A pull request of documentation alone needs no assessment.
8. The manager merges it, once its assessment is clean, with a merge commit, which keeps the branch visible in
   history: `gh pr merge <n> --merge`. Whoever wrote the change does not merge it. The hub issue stays open, the pull
   request linked from it: closing it is the hub's, at the release, and the merged branch is deleted once it is
   closed.

The checks before a pull request is opened:

- `scripts/fetch-references.sh`, then the tests for the area and `./gradlew build`, on Java 21 and on the newest Java
  installed, `JAVA_HOME` set to each. The build compiles for 21 whichever JDK runs it, runs Javadoc under doclint, so
  a dangling `{@link}` fails it, and runs the tests on that JDK. The count of tests that ran comes from
  `build/test-results`, not the last line of the output.
- A fix's test fails without the fix: undo the change to the main code in the working tree, run the new test and see
  it fail, then restore the change. The pull request says this was done. A test that passes either way guards nothing.
- `scripts/check-line-length.sh main` reports no line the branch adds over 125 characters. A long line already in a
  touched file is not the change's to fix.
- The comments of every edited class say why, never what (Conventions): those the edit made untrue or needless are
  deleted, and none describes the change.
- `README.md` says what the library now does. A change a caller can see changes the README in the same pull request:
  the public types, the rules a newcomer meets, the refusals, the versions carried and what is implemented.
- `CHANGELOG.md` has an entry for a change a user of the library sees, under `## Unreleased`, naming its hub issue. What
  breaks comes first. A change to the tests, the build or the documents alone has none.
- The invariants below hold, each still naming the test that holds it, and change only where an invariant changed.
- A change to a table, the generator, the commit the data files are pinned at or version detection is run on every
  carried Unicode version: `./gradlew generateUnicodeTables` leaves `git status` clean, the generated files being
  committed, and the build passes on a Java of each version (`UnicodeVersion` says which Java ships which), not on 21
  and the newest alone.
- The hub's open issues, which are the outstanding work, are swept (`gh issue list -R ltr8-io/ltr8-unicode-identifier`):
  of each, not only the one the work started from, whether the branch settles it or makes it false. The pull request
  names each one it does, for the manager; closing an issue is the hub's.

## Releasing

A release goes to Maven Central as one signed archive, and once published it is permanent: a release waits for the
owner's word for that version of this port, its tag and its publishing alike, and publishing is the owner's own act.
A minor or major version is the project's: every port releases it together, each by its own steps, under the rules
of the hub's `docs/releasing.md`, and a port with nothing to change still releases the number. A patch is this port's
own: it is released here alone, by the same steps, and moves no other port's number. Only Gradle's own plugins take
part; the upload is `curl`.

1. A pull request, by Shipping a change, sets `version` in `build.gradle.kts` to the release and heads the
   `Unreleased` section of `CHANGELOG.md` with that version and the day, and on the owner's word its merge commit is
   tagged `v<version>`. The day is the one Maven Central publishes the version on, and is corrected where it turns out
   another.
2. `./gradlew centralBundle`, on that tag, makes `build/central/ltr8-unicode-identifier-<version>-central-bundle.zip`:
   the jars, the POM and the module metadata, each with its signature and checksums. It refuses a snapshot. The
   signer is the `gpg` on the path, with its default key or the one `signing.gnupg.keyName` names in
   `~/.gradle/gradle.properties`. A machine with no keyring passes the private key, ascii-armoured, in
   `ORG_GRADLE_PROJECT_signingKey` and its passphrase in `ORG_GRADLE_PROJECT_signingPassword`. The bundle is made
   from what is committed and needs nothing fetched: CI, which fetches the data files, holds the tables and
   `LICENSE-unicode.txt` to them on the commit the tag names.
3. `scripts/upload-central-bundle.sh <the zip>` uploads it, with a Central Portal user token in
   `CENTRAL_TOKEN_USERNAME` and `CENTRAL_TOKEN_PASSWORD`. Maven Central validates the bundle and holds it.
4. The owner publishes the held deployment in the Central Portal. Nothing else publishes it.
5. A pull request sets `version` to the next snapshot, and the README's coordinates name the version released.

## Conventions

- Java 21, and one runtime dependency, ltr8-unicode-units, required and not transitively: no type of it is in this
  surface (`ModuleTest`). JUnit (Jupiter) for tests only.
- **A comment says why, never what.** The code says what it does and a test's name says what must hold. A comment
  earns its place with the invariant a reader would break or the reason the obvious alternative is wrong. Present
  tense, current contract: no dates, no "used to", no "no longer". An edit deletes the comments it makes untrue.
- Public API (the exported package) is the one place a comment says what: what a caller may pass and what comes back.
- A behaviour is pinned by a test that asserts results exactly, and a fix's test is shown to fail without the fix.
- A test holds on every supported Java: it names no constant newer than Java 21, and where an answer is the JDK's
  version's it states the answer for each (`UnicodeTest.theRuntimeIsTheJdksVersion`).
- Lines are at most 125 characters, comments and code. Java and Kotlin indent by four spaces, Markdown, shell and
  YAML by two; files are UTF-8 with LF line ends, a final newline and no trailing whitespace. `.editorconfig` states
  the same for an editor.
- Every jar carries `LICENSE`, `NOTICE` and the Unicode License, `LICENSE-unicode.txt`, in its `META-INF`: the
  tables are derived from Unicode's data files. All three are committed, so that a jar waits on no fetch, and the
  build makes no jar where one is absent. `LICENSE-unicode.txt` is the `license.txt` beside the data files
  (`UcdTablesTest.theUnicodeLicenseTheJarsCarryIsTheDataFiles`).

## Invariants

- Every answer is the running JDK's Unicode version's, which `Unicode.runtime()` detects (`VersionDetectionTest`),
  unless the caller forces a `Unicode`, and that changes three tables, UTS #39's two and Script_Extensions, and the
  rules a skeleton and a restriction level apply, and nothing else: a rule is its version's, as the tables are
  (`Unicode.skeleton`, which removes the default ignorables from 15.1, and `ScriptResolution`). Script and
  normalization stay the JDK's, so a forced version is that version's answer only for text both assign.
- Text to judge is a `CharSequence`, read by `charAt` within `[from, to)`, and never by `toString()`, `subSequence()` or
  a copy but for `java.text.Normalizer`, which takes a whole `String`, and for the `String` an `IdentifierFormat`
  answers (`TextRange.string`). The unranged form is the ranged one over `[0, length)`, and no
  `String` overload stands beside either. What is kept or is configuration is a `String`. `CharSequenceInputTest` holds
  it with a sequence that throws on a copy or an out-of-range read, and a new method that judges text joins its
  `entries`.
- A range form judges `text[from, to)` as it judges the substring, and reads nothing outside it: a range that cuts a
  surrogate pair holds a lone surrogate, and a joiner's context ends where the range does. An index, in a violation and
  in its message, is into the caller's sequence
  (`CharSequenceInputTest.aRangeIsJudgedAsTheTextItHoldsAndIsIndexedInTheWhole`, `aJoinersContextIsWithinTheRange`). So
  a code point is read through `TextRange`, never `Character.codePointAt`.
- A character of a text is read by `TextRange.charAt`, never by the sequence's own, which is a virtual call in a program
  that has passed three kinds of sequence and made a `String` several times slower to judge
  (`CharSequenceInputTest.everyCharacterIsReadThroughTextRange`). Its steps from one code point to the next answer as
  ltr8-unicode-units' `CodePoints.at` and `before` do, which a refusal asks itself (`TextRangeTest`).
- `Normalization` has `apply(String)` alone, which `UnaryOperator<String>` asks for. An `apply(CharSequence)` beside it
  would stop source that compiles from compiling: `Comparator.comparing(Normalization.NFC::apply).reversed()` could no
  longer infer its type.
- A table that changes for existing characters (UTS #39's two, Script_Extensions) is carried per version; one that
  changes only at new code points is carried at the newest and read only where the JDK assigns. The shared `ucd/`
  holds a data file for a version only where what is read from it changes, for a character that already existed,
  against the next copy held, so a test reads the oldest copy at or after the JDK's version. `UcdTablesTest` holds
  each table to its files, and `./gradlew generateUnicodeTables` writes them all.
- A generated table is a whole file in `io.ltr8.unicode.identifier.data`, which is not exported; the generator edits no
  hand-written file. The class path does not hide that package, so no public member there exposes an array or a
  mutable collection: what crosses to `io.ltr8.unicode.identifier` is a lookup, which may answer an immutable set per code
  point.
- A JDK property is used only where it agrees with the JDK's Unicode version; where it does not, or the JDK lacks
  the property, the table is carried here. One answer is not the JDK's version's: U+200C and U+200D are
  `ID_Continue` and `XID_Continue` on a JDK of Unicode 15.0 as from 15.1, so that a joiner is judged alike on every
  Java (`UcdTablesTest.xidContinueIsTheProperty`).
- `Unicode` is the way in: a static method where the JDK answers or the value made holds no version, an instance method
  where the version's tables are read. No other type takes a `Unicode`, or has a public constructor or factory, save a
  value a caller states (the records `Violation` and `ConfusableScope.Collision`), `UnicodeVersion.of`, the version's
  own parser, and `IdentifierFormat.builder`, whose profile needs no version. An exception's constructor is the
  package's, and a caller who wants one thrown passes `IdentifierFormat.ReadRefusal.throwing()` or
  `IdentifierFormat.WriteRefusal.throwing()`. The format's three kinds are all that the sealed
  `IdentifierParserException` permits (`everyRefusalIsOneOfTheKindsTheBasePermits`), and the base has no accessor: a
  kind added is a change a caller sees. No class declares a `serialVersionUID` (`-Xlint:-serial`); no serialized form is
  kept.
- An `IdentifierFormat` reads what the hub's `docs/parser.md` says a parser reads, and answers the hub's stated cases as
  they state (`HubVectorsTest`): `readIdentifier` the identifier, `readString` the text as given where the identifier
  reads, and `write` of a `String` appends it where `readString` reads it and refuses it as the read does
  (`aWriteIsReadBackAndAnIdentifierIsItsOwn`). The other methods do not normalize a text or bound its length.
  It judges the text's length first, against the limit of 8,192 code points that no option moves, before it
  normalizes or copies, since the JDK's normalizer takes seconds over a long text: ltr8-unicode-units'
  `CodePoints.isLongerThan` settles it from the length in UTF-16 units wherever it can, and a text past it is read only
  to the 8,193rd code point, the limit's index (`IdentifierFormatTest.aLongTextIsPutInNoForm`,
  `theLimitIsOfTheTextAndNotTheValue`). `minLength` and `maxLength` are the value's, counted once the form is applied,
  as TSON's `min_length` and `max_length` are (`aLengthIsTheValuesAndNotTheTexts`), and after a lone surrogate, which
  leaves a text no value (`aLoneSurrogateIsRefusedBeforeTheValuesLength`). Between the two, before the form, it refuses
  more than 30 marks in a row, counted in the text as written by `MarksInARow` in one pass that allocates nothing,
  under every form, `NONE` included: the JDK sorts a run in time that grows with the square of its length, and a run
  of 30 as written, which a form makes at most 63 (U+1F82 and 30 U+0344 in NFD), bounds the sort, so that a form is
  linear in the text. The largest costs left are expansion, NFKC_CASEFOLD's of U+FDFA, about 11 ms over 8,192, and
  the refusal through `WrittenIndex` below (`aTextWithMoreThanThirtyMarksInARowIsPutInNoForm`,
  `marksInARowAreJudgedAfterALoneSurrogateAndBeforeTheValue`, `MarksInARowTest`). The scan is no public method: the
  format's refusal is the answer the hub's cases ask for. Its ways in agree with each other and with
  `violation` of the normalized text (`everyWayInAgreesWithTheViolationOfTheNormalizedText`), but for a lone surrogate,
  which it refuses before the form is applied, whatever the form and the profile
  (`aLoneSurrogateIsRefusedBeforeAnythingElseOfTheText`).
  It applies the form once, and does not ask whether the value is in it, which a well-formed text's is
  (`theValueOfAWellFormedTextIsInTheForm`). A refusal's index is always into the caller's sequence
  (`inARangeAnIndexIsIntoTheLargerText`). Where the form changed the text, the refusal function is given the value and
  the index into it as well (`aRefusalIsGivenTheValueOnlyWhereTheFormChangedTheText`), and the index into the text is
  the start of the character written whose form holds the one refused: the last boundary whose prefix normalizes to a
  prefix of the value ending at or before the value's index (`WrittenIndexTest`, and every hub case, `HubVectorsTest`,
  which holds the exception's index to the case's and the function's value and index into it by property: no case
  carries a value). `WrittenIndex` finds it by bisecting the boundaries, a text of n code points normalized
  O(log n) times and not once a prefix: a refusal at the end of a text of 8,192 code points that NFKC_CASEFOLD
  shortens to 2,048 or fewer takes 15 to 25 ms, where the scan of every prefix takes 4.7 s. It answers as that scan
  does, which `WrittenIndexTest` keeps to judge it by (`aRandomTextIsRefusedWhereTheScanOfEveryPrefixRefusesIt`). The
  length of a prefix's form is not monotone (`theFormOfALongerPrefixCanBeShorter`), and the bisection is exact only
  by the two properties of the forms that `theFormsOfPrefixesAreWhatTheBisectionAssumes` holds: a JDK whose forms
  break either is a change to the algorithm, not to the test. The exception carries the rule and the index alone, and
  no value.
- **A format answers its ceiling.** `maxLengthCeiling()` answers the greatest `maxLength` the builder takes, 2,048, the
  same constant the builder holds the option to: a bound on the option, of the value, and not the limit of the text. A
  `MAX_LENGTH` refusal whose `bound()` is the format's `maxLengthCeiling()` cannot be moved by raising the option
  (`aFormatAnswersItsCeilingWhichIsOfTheValueAndNotTheLimitOfTheText`).
- The format's functions are the family's other Java formats': the refusals, an `IdentifierFormat.ReadRefusal` and an
  `IdentifierFormat.WriteRefusal`, nested in the format as in every format of the family
  (`theRefusalsAreNestedInTheFormat`), answer the exception to throw. A read's refusal is handed the very sequence and
  range read; a write's `syntax` and `limit` the caller's own `String`, and its `length` no text, as in every format of
  the family (`aRefusalIsHandedTheVerySequenceItWasGiven`). The refusals are bound on the builder, and a value function,
  an `IdentifierValue`, is given at the read (`readValue`), with names and an order of parameters that are theirs. A
  value function is called by `readValue` and `tryReadValue` for a text that reads and no other; no try read and no
  `isValid` calls a refusal, and `isValid` calls no value function; and what a function returns or throws is the read's
  (`IdentifierFormatTest.theFunctionsOfTheCallersMakeTheValueAndAnswerARefusal`,
  `whatAFunctionReturnsOrThrowsIsTheReads`). A value function may not answer null: every read through it, `readValue`
  and `tryReadValue` alike, throws a `NullPointerException` whose message is `the value function answered null`
  (`aValueFunctionMayNotAnswerNull`). A value function that builds nothing, and a refusal that answers an
  exception it holds, add nothing to what a read allocates (`IdentifierFormatParseAllocationTest`). `ReadRefusal.detail`
  is the one wording of a refusal, the exception's too (`aRefusalsDetailIsTheWordsOfTheException`). Why a rule refuses
  is worded once, by `IdentifierProfile.explain`, which every `Violation`'s message and a caller wording its own refusal
  take; `detail` has no profile, and takes the part that is every profile's, `predicate`, without the reason a refused
  start is given (`aRefusalIsExplainedInTheProfilesOwnTerms`). A caller's own rule, a pattern or a list of names, is
  judged in its value function, and is no option of the format. No method of either refusal has a default, so that a
  caller answers each kind itself, the length and the limit included, which every format has whatever is set
  (`IdentifierFormatSurfaceTest`, `aRefusalAnswersALongText`).
- A refusal holds nothing of the text, and is safe to log: no message, accessor or cause of an exception, no
  `Violation`'s message and no message of `UnicodeVersion.of` holds a character of the text or of the value, quoted,
  named or otherwise; a `Violation` carries its code point as a field alone (`RefusalHoldsNothingOfTheTextTest`). A
  code point a profile's incoherence names is the caller's own, and is `CodePoints.name`'s `U+` name.
- A type is one question a caller asks, named for the question and not for the section of a standard.
- No policy: the caller chooses the profile, the level and the form; this module answers what that choice admits.
- A check is written for the text that passes: the valid path allocates nothing and does the least work, over a range of
  any sequence too (`CharSequenceInputTest.aRangeThatPassesAllocatesNothing`), and a refusal may allocate and be slow.
- Input that is data never throws, save in a format's read and write, whose exception is its refusal, and where a rule
  cannot hold the answer is the refusing one; a caller's error (`null`, an index out of bounds) throws at entry, before
  any other effect. Text not in a form a method requires is a stated precondition, unchecked, whose answer is
  unspecified and never an exception. `InvalidInputTest` holds it over every public method.
