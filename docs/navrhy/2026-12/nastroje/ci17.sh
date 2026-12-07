#!/bin/bash
# Nácvik zostavenia vydania tak, ako ho robí GitHub (build-apk.yml): JDK 17, ./gradlew assembleFossRelease --stacktrace.
# Bez podpisových údajov vznikne nepodpísaný APK – ide len o to, či sa zostavenie na Jave 17 podarí.
# Použitie: ci17.sh <pracovná kópia> [ďalšie úlohy gradle…]
T="$(cd "$(dirname "$0")" && pwd)"; R="$1"; shift
export JAVA_HOME=/usr/lib/jvm/java-17-openjdk-amd64
export PATH="$JAVA_HOME/bin:$PATH"
"$T/gw.sh" "$R" --no-daemon -Pkotlin.compiler.execution.strategy=in-process "${@:-assembleFossRelease}" --stacktrace
echo "--- java, ktorou sa stavalo:"; "$JAVA_HOME/bin/java" -version 2>&1 | grep -i "openjdk version"
ls -la "$R"/app/build/outputs/apk/foss/release/ 2>/dev/null
