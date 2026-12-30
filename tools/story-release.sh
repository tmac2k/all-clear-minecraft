#!/bin/sh
# Story worktree release: bump to VERSION, build the jar, swap it into pack/mods, commit what's staged
# plus the version files, tag, rebase onto origin/main and push to main.
#   sh tools/story-release.sh 0.0.X "All Clear 0.0.X: ..."
# Write the VERSIONS.md entry and stage your files first.
set -e
VERSION=$1
TITLE=$2
cd "$(dirname "$0")/.."
sed -i "s/^version = \"[0-9.]*\"/version = \"$VERSION\"/" pack/pack.toml
sed -i "s/^mod_version=.*/mod_version=$VERSION/" mod/gradle.properties
sed -i "s/modpackVersion = .*/modpackVersion = \"$VERSION\"/" pack/config/bcc-common.toml
(cd mod && cmd //c ".\\gradlew.bat build -x test --quiet" > /dev/null 2>&1)
old=$(ls pack/mods/allclear-*.jar | grep -v allclear_loading || true)
[ -n "$old" ] && git rm -q --cached $old && rm -f $old
cp "mod/build/libs/allclear-$VERSION.jar" pack/mods/
(cd pack && "$USERPROFILE/go/bin/packwiz.exe" refresh > /dev/null)
git add pack/mods/allclear-$VERSION.jar pack/config/bcc-common.toml pack/index.toml pack/pack.toml mod/gradle.properties VERSIONS.md
git commit -q -m "$TITLE"
git fetch -q origin
git rebase -q --rebase-merges origin/main
git tag -a "v$VERSION" -m "All Clear $VERSION (beta)"
git push -q origin HEAD:main
echo "Released $VERSION at $(git rev-parse --short HEAD)"
