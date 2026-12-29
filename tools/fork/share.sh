#!/usr/bin/env bash
# Prints a link that opens this checkout in the installed app. See docs/skill/share-a-build.md.
#   tools/fork/share.sh "Camera in the composer"    builds it and uploads it
#   tools/fork/share.sh --live                      shows changes in fork/ at once, while this runs
set -euo pipefail
cd "$(dirname "${BASH_SOURCE[0]}")/../.."
server=https://overdub.quickme.at/element-x-android
title=${1:?Say in a few words what changes, such as: tools/fork/share.sh "Camera in the composer"}
if [[ $title == --live ]]; then
  export ORG_GRADLE_PROJECT_forkNightly=true
  GH_REPO=BierDav/element-x-android python3 -B tools/fork/baselines.py --keep
  exec tools/fork/overdub.sh dev --project fork --target android --link "$server" "${@:2}"
fi
./gradlew --quiet --console=plain -PforkTrack=true :app:assembleFdroidNightly >&2
tools/fork/overdub.sh track publish --server "$server" \
  --apk app/build/outputs/apk/fdroid/nightly/app-fdroid-nightly-unsigned.apk --title "$title"
