# Backlog — ltr8-unicode-identifier

Outstanding work on the library and nothing else: every entry is something someone could pick up. An item that ships
comes out entirely, and a won't-do is not an entry.

## The first release

- [ ] **Nothing is on Maven Central.** The build makes the signed bundle of a release and a script uploads it
  (`CLAUDE.md`, Releasing), as `ltr8-iregex`'s do, and this library's have not met Maven Central. The first release,
  1.0.0 of `io.ltr8:ltr8-unicode-identifier`, waits on its owner's word, and the artifact's name is permanent from
  it. The repository the POM names, `ltr8-io/ltr8-unicode-identifier-java`, is private, and the release gives its
  address to every reader of the POM.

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
