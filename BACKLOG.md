# Backlog — ltr8-unicode-identifier

Outstanding work on the library and nothing else: every entry is something someone could pick up. An item that ships
comes out entirely, and a won't-do is not an entry.

## The first release

- [ ] **Nothing is on Maven Central.** The build makes the signed bundle of a release and a script uploads it
  (`CLAUDE.md`, Releasing), as `ltr8-iregex`'s do, and this library's have not met Maven Central. The first release,
  1.0.0 of `io.ltr8:ltr8-unicode-identifier`, waits on the repository the POM names,
  `ltr8-io/ltr8-unicode-identifier-java`, with its CI green on Java 21 and the latest, on the entries below, and on
  its owner's word. The artifact's name is permanent from that release.

## Before the first release

- [ ] **A Start set emptied by `exclude` still builds.** `Builder.incoherence()` reports an empty Start set only for
  base `NONE` with nothing added, so `startBase(NONE).startAdd("a").exclude("a")` builds a profile that admits no
  identifier, and so does a base whose every member is excluded where that can be decided. Report the first as
  `EMPTY_START_SET`: the additions less the exclusions are empty.
- [ ] **`Unicode.isIdStart` and `isIdContinue` admit U+2E2F VERTICAL TILDE.** It is Pattern_Syntax, so it is in
  neither `ID_Start` nor `ID_Continue` (16.0, and 15.1 and 17.0 alike); the JDK documents its own Start as
  `ID_Start + U+2E2F`, kept for compatibility, and both methods return the JDK's answer while `Xid`'s Javadoc says
  "exactly". `IdentifierProfile.Base.ID` inherits it. Subtract U+2E2F from both, with a test.
- [ ] **`Normalization`'s Javadoc promises an identity it does not keep.** It says `apply` and `isNormalized` "return the
  input itself" when the text is in the form; `NFKC_CASEFOLD.apply` returns a new `String` for text beyond ASCII
  already folded (`NfkcCasefold.apply` always ends in `Normalizer.normalize`). `NFC.isNormalized` calls
  `Normalizer.isNormalized` on every text, skipping `Nfc`'s allocation-free path. Return the input when the result
  equals it, route `NFC.isNormalized` through the fast path, and pin both with `assertSame`.
- [ ] **The Javadoc speaks in one consumer's terms.** `IdentifierProfile.invisible` keeps U+0020 as "how a name
  type holds words", `Normalization.NONE` is "the value", and `ASCII_CASEFOLD` says the value "still compares in
  NFC, as every text value does". A reader who has never seen the format these describe cannot follow them. Restate
  each in this module's own terms.

## At any time

- [ ] **A forced version does not reach General_Category.** `ltr8-iregex` takes a function from a code point to its
  `Character.getType` constant (`IRegex.parse(String, IntUnaryOperator)`), so that a caller can judge `\p{..}` by one
  Unicode version on every Java, and carries no table. This library carries `DerivedGeneralCategory.txt` for every
  version, to detect the JDK's, and offers no lookup. Generate a table per version, about 4,100 runs each, which
  `UcdTablesTest` holds to its file, and add `Unicode.generalCategories()`, an instance method returning the one
  `IntUnaryOperator` of its `Unicode`, since `IRegex` compares sources by `equals`. A forced version then changes UTS
  #39's two tables and this lookup, and the library's own algorithms still read the JDK, which `CLAUDE.md` and
  `Unicode`'s Javadoc must say. It pays off when TSON's five `IRegex.parse` calls (`TextParser`, `EmailParser`,
  `UriParser`, `RegexParser`, `TextType`) pass it, and those hold no `Unicode` today.
- [ ] **A test says its source holds no character beyond ASCII, and it does.** The class comment of
  `InvalidInputTest` says every such character is an escape; the file holds literal non-ASCII text, and literal
  U+200C and U+200D, which no reviewer can see. Write them as escapes.
- [ ] **A tokenizer has no call for where an identifier ends.** `IdentifierProfile` exposes `isStart`, `isContinue`
  and `isMedial`, and a scanner writes the loop over them. Add `int identifierEnd(String text, int from)`: the end of
  the longest identifier at `from`, or `from` where there is none.
- [ ] **`Normalization` is not a `UnaryOperator<String>`.** `apply(String)` has the signature already; implementing
  the interface lets a form stand wherever a function over text is wanted, as in `stream.map(NFKC_CASEFOLD)`.
- [ ] **A `ConfusableScope` cannot be asked without being added to.** Add a lookup that answers the earlier look-alike
  of a candidate name and leaves the scope as it was, and `size()`.
- [ ] **`Unicode` has no `latest()` and no `nfkc`.** A caller wanting the same answer on every Java names a
  `UnicodeVersion` constant and edits it at each release; `Unicode.latest()` is the newest version carried.
  `Unicode.nfc` and `nfkcCasefold` have no `nfkc` beside them.
