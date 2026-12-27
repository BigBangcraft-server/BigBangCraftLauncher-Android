#!/usr/bin/env bash
set -euo pipefail
: "${ANDROID_HOME:?Defina ANDROID_HOME}"
tmp=$(mktemp -d)
trap 'rm -rf -- "$tmp"' EXIT
apk="$tmp/amethyst.apk"
curl --fail --location --proto '=https' --proto-redir '=https' --output "$apk" \
  https://github.com/AngelAuraMC/Amethyst-Android/releases/download/1.1.7/Amethyst-Debug.apk
echo "8c6b438ea2a3319adaf673d639adfb779dfb15d694d940814cd1c6b099d323a2  $apk" | sha256sum -c -
"$ANDROID_HOME/build-tools/36.0.0/apksigner" verify "$apk"
unzip -qo "$apk" 'assets/components/jre/*' -d app_pojavlauncher/src/main
gradle --no-daemon --max-workers=1 -Pandroid.builder.sdkDownload=false :app_pojavlauncher:assembleDebug
out=app_pojavlauncher/build/outputs/apk/debug/app_pojavlauncher-debug.apk
"$ANDROID_HOME/build-tools/36.0.0/apksigner" verify --print-certs "$out"
sha256sum "$out"
