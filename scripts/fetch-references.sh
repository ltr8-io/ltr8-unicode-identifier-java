#!/usr/bin/env bash
#
# Fetches what this port reads of ltr8-unicode-identifier, the repository the ports of this library share, into the
# gitignored .references/ directory:
#
# - ucd/, the Unicode data files, byte for byte as unicode.org serves them, one directory for each Unicode version,
#   with SOURCES.txt and license.txt beside them. ./gradlew generateUnicodeTables writes the tables of
#   io.ltr8.unicode.identifier.data from them, and the tests hold the tables to them.
# - conformance/cases/, the stated cases of the parser of identifiers, which HubVectorsTest asks this library.
#
# It is pinned to a commit, never a branch or a tag: the data a table is generated from, and the cases this library is
# held to, change with a deliberate commit here and with nothing else. The commit is stated here and nowhere else.
#
# Idempotent: a run that finds the commit checked out fetches nothing. Pass --force to fetch from scratch.

set -euo pipefail

REPO_ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
REF_DIR="$REPO_ROOT/.references"

SHARED_REPO="https://github.com/ltr8-io/ltr8-unicode-identifier"
SHARED_PIN="863ef287a1c69df5f642c4c51a617da12b08a6af"

if [ "${1:-}" = "--force" ]; then
  echo "==> --force: removing $REF_DIR"
  rm -rf "$REF_DIR"
fi

mkdir -p "$REF_DIR"

# fetch_pinned <dir> <url> <commit> <subdirectory>...
# Shallow-fetches exactly one commit into a checkout at <dir> that holds each <subdirectory> alone: what else the
# repository holds is its own instructions, skills and tools, and a copy of them inside this tree would be read as
# this repository's.
fetch_pinned() {
  local dir="$1" url="$2" ref="$3"
  shift 3
  local path="$REF_DIR/$dir"

  if [ ! -d "$path/.git" ]; then
    echo "==> cloning $dir"
    rm -rf "$path"
    git init --quiet "$path"
    git -C "$path" remote add origin "$url"
  fi
  # Set on every run: a checkout made when the list was shorter takes what it lacks.
  git -C "$path" sparse-checkout set --no-cone "$@"

  local head
  head="$(git -C "$path" rev-parse --verify --quiet HEAD || true)"
  if [ -n "$head" ] && [ "$head" = "$(git -C "$path" rev-parse --verify --quiet "$ref^{commit}" || true)" ]; then
    echo "==> $dir already at $ref"
    return
  fi

  echo "==> fetching $dir @ $ref"
  git -C "$path" fetch --depth 1 --quiet origin "$ref"
  git -C "$path" checkout --quiet --detach FETCH_HEAD
  echo "    $dir -> $(git -C "$path" rev-parse --short HEAD)"
}

fetch_pinned ltr8-unicode-identifier "$SHARED_REPO" "$SHARED_PIN" /ucd/ /conformance/cases/

echo
echo "References ready in .references/"
