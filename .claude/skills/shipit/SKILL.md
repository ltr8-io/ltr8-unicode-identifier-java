---
name: shipit
description: Take finished code work in this repo from working tree to an open, CI-green pull request - the pre-PR
  checklist (tests and build on Java 21 and the latest Java, line length, comments, README, the hub's open issues),
  then the hub issue, branch, commit, PR, and a CI result verified against the HEAD commit. Use when the user says
  "ship it", "same flow", "issue, branch, PR", or asks to open a PR for a change touching Java sources, tests or the
  build.
---

# Ship a change

The flow for **code work** — anything touching Java sources, tests or the build. A small doc-only tidy (`README.md`,
`CLAUDE.md`, `CONTRIBUTING.md`) skips all of it: commit directly on `main` when asked to commit.

Two stops are built in, and neither is optional:

- **Stop before each commit.** Report what was verified and wait for the word. An earlier "commit" covered the earlier
  commit.
- **Stop at the open PR.** Green CI is the moment to report and stop, never the signal to merge. A merge needs the
  user's instruction *for that PR*; previous merges, a plan you narrated, or "waiting on CI" authorise nothing. Write
  "ready to merge on your word", not "I'll merge when CI passes".

## 1. Before the commit

Run these and report the results; fix what fails.

1. **Tests for the area, then `./gradlew build`, on Java 21 and on the latest Java installed.** The build compiles for
   21 whichever JDK runs it, and the tests run on that JDK: `JAVA_HOME=<jdk> ./gradlew build` for each. `build` runs
   javadoc, so a dangling `{@link}` fails here. Count the tests that ran from `build/test-results`, not the last line.
2. **A fix's test fails without the fix.** Undo the main-code change in the working tree, rerun the new test, watch it
   fail, restore. Say in the report that you did. A test that passes either way guards nothing.
3. **`scripts/check-line-length.sh`** — added lines over 125 *characters*. Long lines already in a touched file are not
   this change's to fix.
4. **Comments in every edited class say why, never what** — the ones the edit made untrue or unnecessary are deleted,
   and none was added to describe the change (`CLAUDE.md`, Conventions).
5. **`README.md` says what the library now does.** A change a caller can see changes the README in the same commit:
   the public types, the rules a newcomer meets, the refusals, the versions carried and what is implemented.
6. **`CLAUDE.md`'s invariants are updated only if an invariant changed**, and each still names the test that holds it.
7. **A change to a table, the generator, a data file or version detection is run on every carried Unicode version.**
   `./gradlew generateUnicodeTables` leaves `git status` clean, the generated files being committed, and the build
   passes on a Java of each version (`UnicodeVersion` says which Java ships which), not on 21 and the latest alone.
8. **Check the hub's open issues**, which are the outstanding work (`gh issue list -R ltr8-io/ltr8-unicode-identifier`).
   Ask of *each* "does this branch settle it, or make it false?" — not only the issue the work started from — and
   name each one that it does in the report, for the manager. Closing an issue is the hub's.

## 2. Issue, branch, commit, PR

1. The issue at the hub that the work starts from (`gh issue view <n> -R ltr8-io/ltr8-unicode-identifier`): the defect
   or the goal, with the reproduction, and the durable record of *why*. It exists before the work does. No issue is
   opened in this repository; where the work has none at the hub, say so and wait for it.
2. Branch off `main`.
3. One commit (or the cadence the user set); message ends `Refs ltr8-io/ltr8-unicode-identifier#N`, then the co-author
   line. Never a closing keyword (`Closes`, `Fixes`), in the commit or in the pull request: it would close the hub
   issue at the merge, and an issue that names ports closes when its fix is released in every port it names.
4. `git push -u origin <branch>`, then `gh pr create --base main`.

## 3. CI, verified against HEAD

`gh pr checks --watch` can return at once with the *previous* commit's finished run. Match the run to the commit:

```
SHA=$(git rev-parse HEAD)
gh run list --branch "$(git branch --show-current)" --json headSha,databaseId,status,conclusion \
  --jq ".[] | select(.headSha == \"$SHA\")"
gh run watch <id> --exit-status        # never piped: a pipe reports the last command's status
gh run view <id> --json headSha,status,conclusion
```

Report the PR link and the conclusion for that SHA. Then stop.

## 4. On the user's word to merge

`gh pr merge <n> --merge` — a merge commit, which keeps the branch visible in history. The hub issue stays open, the
pull request linked from it: closing it is the hub's, at the release.
