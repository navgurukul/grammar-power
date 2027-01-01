#!/usr/bin/env bash
# Publishes the built web app at grammar.navgurukul.org: replaces the files of navgurukul/grammar-power-site, which GitHub Pages serves.
#   ./gradlew :web:wasmJsBrowserDistribution && bash tools/publish_web.sh
# Give a folder to publish a build made elsewhere (for example the "website" artifact of web.yml).
# Back to an earlier version: git revert in grammar-power-site, then push.
set -euo pipefail
site="${1:-web/build/dist/wasmJs/productionExecutable}"
for f in index.html app.html privacy.html content/files.txt .well-known/assetlinks.json; do test -s "$site/$f" || { echo "missing $f"; exit 1; }; done
ls "$site"/*.wasm > /dev/null
from="$(git rev-parse --short HEAD)"
[ -z "$(git status --porcelain)" ] || { echo "Commit first: the site names the commit it was built from."; exit 1; }
to="$(mktemp -d)"
trap 'rm -rf "$to"' EXIT
git clone -q --depth 1 git@github.com:navgurukul/grammar-power-site.git "$to"
# Everything goes except what belongs to the site's own repository.
find "$to" -mindepth 1 -maxdepth 1 ! -name .git ! -name CNAME ! -name .nojekyll ! -name .gitattributes ! -name .gitignore ! -name README.md ! -name .claude -exec rm -rf {} +
cp -r "$site/." "$to/"
find "$to" -name '*.map' -not -path '*/.git/*' -delete
cd "$to"
git add -A
git diff --cached --quiet && { echo "Nothing changed."; exit 0; }
git commit -qm "Website built from $from"
git push -q
echo "Published. https://grammar.navgurukul.org/app.html shows it in a minute or two."
