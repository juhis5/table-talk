#!/usr/bin/env bash
# Formats the staged version of the given Kotlin files with Spotless and writes the result back to
# the index, so a partly staged file never pulls its unstaged hunks into the commit. The working
# copy is rewritten only when it has no unstaged changes. Used by the pre-commit hook (lefthook.yml).
set -euo pipefail

root="$(git rev-parse --show-toplevel)"
cd "$root"
tmp="$(mktemp -d)"
trap 'rm -rf "$tmp"' EXIT

for file in "$@"; do
    git show ":$file" > "$tmp/staged"
    # The IDE hook formats stdin for the Spotless target that covers the path; it prints nothing
    # when no target does, which leaves the file as it is.
    ./gradlew -q spotlessApply "-PspotlessIdeHook=$root/$file" -PspotlessIdeHookUseStdIn \
        -PspotlessIdeHookUseStdOut < "$tmp/staged" > "$tmp/formatted" 2> "$tmp/errors" \
        || { cat "$tmp/errors" >&2; echo "format-staged: Spotless failed on $file" >&2; exit 1; }
    if [ ! -s "$tmp/formatted" ] || cmp -s "$tmp/staged" "$tmp/formatted"; then continue; fi

    # Checked before the index changes, or the formatting itself would count as unstaged.
    unstaged=true
    git diff --quiet -- "$file" && unstaged=false
    mode="$(git ls-files -s -- "$file" | cut -d' ' -f1)"
    git update-index --cacheinfo "$mode,$(git hash-object -w "$tmp/formatted"),$file"
    if [ "$unstaged" = false ]; then
        cp "$tmp/formatted" "$file"
    else
        echo "format-staged: formatted the staged $file; its unstaged changes were left alone" >&2
    fi
done
