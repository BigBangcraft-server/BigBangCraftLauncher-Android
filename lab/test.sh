#!/bin/bash
set -eu
tmp=$(mktemp -d)
trap 'rm -rf -- "$tmp"' EXIT
json=${JSON_JAR:?Informe o caminho do JAR org.json em JSON_JAR}
: "${ANDROID_HOME:?Defina ANDROID_HOME}"
src=app_pojavlauncher/src/main/java/net/kdt/pojavlaunch
javac --release 8 -classpath "$ANDROID_HOME/platforms/android-34/android.jar" -d "$tmp" "$src/BigMonPack.java" "$src/authenticator/microsoft/JavaOwnership.java"
javac -cp "$json" -d "$tmp" "$src/BigMonPack.java" "$src/authenticator/microsoft/JavaOwnership.java" lab/PackTest.java
java -Xmx192m -cp "$tmp:$json" net.kdt.pojavlaunch.PackTest "$tmp/pack" "$1" "$2" "$3"
