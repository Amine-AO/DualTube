#!/bin/bash
# Merges the newest SmartTube release into DualTube, tests it and builds the APK.
# It never touches the TV.
#
#   dualtube/update.sh          newest release
#   dualtube/update.sh 32.93    a particular release
#
# After solving a merge conflict and committing it, run the script again to build.
set -euo pipefail

cd "$(dirname "$0")/.."

stop() { echo "STOPPED: $*" >&2; exit 1; }

[ "$(git symbolic-ref --short HEAD 2>/dev/null)" = "dualtube" ] || stop "switch to the dualtube branch first."
[ ! -f "$(git rev-parse --git-dir)/MERGE_HEAD" ] || stop "a merge is unfinished. Solve the conflicts, then: git commit"
[ -z "$(git status --porcelain --untracked-files=no --ignore-submodules=all)" ] || stop "commit your changes first."
[ -z "$(git submodule --quiet foreach --recursive 'git status --porcelain --untracked-files=no --ignore-submodules=all')" ] ||
    stop "a submodule has local changes."

echo "== Fetching SmartTube releases"
git fetch --quiet upstream --tags

release="${1:-$(git tag --sort=-v:refname | grep -E '^[0-9]+\.[0-9]+$' | head -1)}"
git rev-parse --quiet --verify "refs/tags/$release" >/dev/null || stop "there is no release $release."

if git merge-base --is-ancestor "refs/tags/$release" HEAD; then
    echo "Release $release is already merged."
else
    base="$(git merge-base HEAD "refs/tags/$release")"

    # Files where an upstream change may not show up as a conflict: the ones we edited,
    # and the originals of the resources our build flavor replaces.
    watched="$(git diff --name-only --diff-filter=M "$base" HEAD)"
    for ours in $(git ls-files smarttubetv/src/stdual/res); do
        resource="${ours#smarttubetv/src/stdual/res/}"
        watched="$watched smarttubetv/src/main/res/$resource common/src/main/res/$resource leanback-1.0.0/src/main/res/$resource"
    done
    # shellcheck disable=SC2086
    changed="$(git diff --stat "$base" "refs/tags/$release" -- $watched smarttubetv/src/ststable)"

    echo "== Upstream changes to files DualTube edits or replaces"
    echo "${changed:-none}"
    echo "(details: git diff ${base:0:9} $release -- <file>)"

    echo "== Merging $release"
    git merge --no-edit "refs/tags/$release" ||
        stop "merge conflict. Fix the files listed by 'git status', 'git add' them, 'git commit', then run this again."
fi

echo "== Updating submodules"
git submodule update --init

export JAVA_HOME="$(/usr/libexec/java_home -v 17)"

# Two separate runs: a task name containing "Ststable" switches on a plugin that breaks our build.
echo "== Testing"
./gradlew :common:testStstableDebugUnitTest --tests 'net.umnia.dualtube.*' --console=plain --quiet
echo "== Building"
# Release, not debug: the debug build logs all web traffic and starts videos far more slowly.
./gradlew assembleStdualRelease --console=plain --quiet

apk="$(ls -t smarttubetv/build/outputs/apk/stdual/release/*armeabi-v7a.apk | head -1)"
echo
echo "Done: $PWD/$apk"
echo "To install on the TV (closes DualTube if it is open):"
echo "  adb connect 192.168.178.25:5555"
echo "  adb -s 192.168.178.25:5555 install -r \"$PWD/$apk\""
