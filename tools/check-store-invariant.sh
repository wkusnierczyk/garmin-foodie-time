#!/usr/bin/env bash
# The store editions' invariant: files that are not an edition's must not change its build.
#
#   tools/check-store-invariant.sh <product>...
#
# SDK_BIN, DEV_KEY and APP_COMMIT come from the environment; "make check-store" passes them, and
# DEVICE as the product list. From Matrix Time's check-lite-invariant.sh
# (wkusnierczyk/garmin-matrix-time#135), with the development build added.
#
# For each product, Lite and Premium are each built twice as a release build: from this tree, and
# from a copy of it without the files that are not theirs. The two PRGs must be identical. What that
# catches is premium/, dev/, sample/ or capture/ on a store edition's sourcePath or resourcePath, or
# a resource of theirs overriding its own, which nothing else would report: the edition still
# compiles and still runs.
#
# Release builds, because only they are comparable: a debug build embeds the absolute build path and
# line numbers. The signature is deterministic for a given key.
#
# What this does NOT catch is an annotated declaration in a shared file leaking into an edition that
# should exclude it: the copy has the same file and the same jungle. The compiler does, where the
# declaration has a twin (a redefinition) or names something of dev/'s (undefined), as all the
# (:dev) ones do; source/tests/EditionTest.mc holds the (:premium) ones.
set -eu

# Every file the build reads that exists for one build alone. A new one belongs on its list.
DEV_ONLY=(dev dev.jungle manifest-dev.xml sample capture graphics.jungle)
PREMIUM_ONLY=(premium premium.jungle manifest-premium.xml)

cd "$(dirname "$0")/.."

if [ $# -eq 0 ]; then
    echo "usage: $0 <product>..." >&2
    exit 2
fi
: "${SDK_BIN:?SDK_BIN is not set; run this through \"make check-store\"}"
: "${DEV_KEY:?DEV_KEY is not set; run this through \"make check-store\"}"
# The commit every build is stamped with: the copies have no .git to read one from.
: "${APP_COMMIT:?APP_COMMIT is not set; run this through \"make check-store\"}"

# Absolute, because the second build runs from the copy.
key="$(cd "$(dirname "$DEV_KEY")" && pwd)/$(basename "$DEV_KEY")"
test -f "$key" || { echo "Developer key not found: $DEV_KEY" >&2; exit 1; }

work=$(mktemp -d "${TMPDIR:-/tmp}/store-invariant.XXXXXX")
trap 'rm -rf "$work"' EXIT

# What git would commit from here, tracked files and new ones as they are on disk, without the
# files given. safe.directory, because in a CI container the checkout belongs to another user.
copy_without() {  # <directory> <file>...
    local to=$1 f
    shift
    mkdir "$to"
    git -c safe.directory="$PWD" ls-files -z --cached --others --exclude-standard |
        while IFS= read -r -d '' f; do
            if [ -e "$f" ] || [ -L "$f" ]; then printf '%s\0' "$f"; fi
        done |
        tar --null -T - -cf - | tar -xf - -C "$to"
    for f in "$@"; do
        test -e "$to/$f" || { echo "$f, on this script's list, does not exist." >&2; exit 1; }
        rm -rf "${to:?}/$f"
    done
}

build() {  # <directory> <edition> <product> <output>
    make -C "$1" --no-print-directory build EDITION="$2" RELEASE=1 DEVICE="$3" \
         SDK_BIN="$SDK_BIN" DEV_KEY="$key" APP_COMMIT="$APP_COMMIT" OUTPUT="$4" > "$4.log" 2>&1 || {
        cat "$4.log"
        echo "FAIL  $3: the $2 build failed in $1" >&2
        exit 1
    }
}

copy_without "$work/lite" "${DEV_ONLY[@]}" "${PREMIUM_ONLY[@]}"
copy_without "$work/premium" "${DEV_ONLY[@]}"

echo "Building each store edition with and without the files that are not its own..."
status=0
for edition in lite premium; do
    for product in "$@"; do
        with=$work/$edition-$product-with.prg
        without=$work/$edition-$product-without.prg
        build . "$edition" "$product" "$with"
        build "$work/$edition" "$edition" "$product" "$without"
        if cmp -s "$with" "$without"; then
            printf "  OK    %-8s %-16s %s bytes\n" "$edition" "$product" "$(wc -c < "$with" | tr -d ' ')"
        else
            printf "  FAIL  %-8s %-16s %s\n" "$edition" "$product" "files that are not its own change its release build"
            status=1
        fi
    done
done

if [ $status -ne 0 ]; then
    echo
    echo "A store edition compiles something it must not: see \"Editions\" in docs/development.md."
fi
exit $status
