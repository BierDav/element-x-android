#!/usr/bin/env bash
# Runs the Overdub CLI in the version that this checkout is built with. The version and the hash are in fork-kit.yml.
set -euo pipefail
workflow="$(dirname "${BASH_SOURCE[0]}")/../../.github/workflows/fork-kit.yml"
version=$(sed -n 's/^ *overdub_version=//p' "$workflow")
sha=$(sed -n "s/^ *echo '\([0-9a-f]\{64\}\)  cli.zip'.*/\1/p" "$workflow")
folder="${XDG_CACHE_HOME:-$HOME/.cache}/overdub/$sha"
if [[ ! -d $folder ]]; then
  mkdir -p "$(dirname "$folder")"
  new=$(mktemp -d "$folder.XXXXXX")
  trap 'rm -rf "$new"' EXIT
  curl -fsSL --retry 3 "https://github.com/BierDav/overdub/releases/download/v$version/overdub-cli-$version.zip" -o "$new/cli.zip"
  echo "$sha  $new/cli.zip" | shasum -a 256 -c - >&2
  unzip -q "$new/cli.zip" -d "$new"
  rm "$new/cli.zip"
  # Another checkout can have been faster.
  mv "$new" "$folder" 2>/dev/null || [[ -d $folder ]]
fi
"$folder/overdub-cli-$version/bin/overdub" "$@"
