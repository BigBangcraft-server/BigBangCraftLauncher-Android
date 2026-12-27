#!/bin/bash
set -eu
tmp=$(mktemp -d)
trap 'rm -rf -- "$tmp"' EXIT
json=${JSON_JAR:?Informe o caminho do JAR org.json em JSON_JAR}
: "${ANDROID_HOME:?Defina ANDROID_HOME}"
gson=app_pojavlauncher/libs/gson-2.8.6.jar
src=app_pojavlauncher/src/main/java/net/kdt/pojavlaunch
javac --release 8 -classpath "$ANDROID_HOME/platforms/android-34/android.jar:$gson" -d "$tmp" "$src/BigMonPack.java" "$src/PackChannel.java" "$src/authenticator/microsoft/JavaOwnership.java"
javac -cp "$json:$gson" -d "$tmp" "$src/BigMonPack.java" "$src/PackChannel.java" "$src/authenticator/microsoft/JavaOwnership.java" lab/PackTest.java lab/ChannelTest.java
java -Xmx192m -cp "$tmp:$json:$gson" net.kdt.pojavlaunch.PackTest "$tmp/pack" "$1" "$2" "$3"
if [[ -n "${4:-}" ]]; then
    java -Xmx192m -cp "$tmp:$json:$gson" net.kdt.pojavlaunch.ChannelTest "$tmp/upgrade" "$4"
fi
