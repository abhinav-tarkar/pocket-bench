#!/bin/bash
# Runs app/light/test on a computer. usage: scripts/java-test.sh [android.jar]
# With a new android.jar (from a real Android SDK) it also proves that both apps' shared code compiles without the stand-ins in app/light/stubs.
set -euo pipefail
cd "$(dirname "$0")/../app"; OLD=/usr/lib/android-sdk/platforms/android-23/android.jar; JAR=${1:-$OLD}; W=$(mktemp -d); trap 'rm -rf "${W:?}"' EXIT; unset JAVA_TOOL_OPTIONS _JAVA_OPTIONS
mkdir -p "$W/stub" "$W/cls"; CP=$JAR
if [ "$JAR" = "$OLD" ]; then javac -nowarn -cp "$JAR" -d "$W/stub" $(find light/stubs -name '*.java'); CP=$W/stub:$JAR; fi
javac -nowarn -cp "$CP" -d "$W/cls" $(find shared/java light/test -name '*.java') 2>&1 | { grep -v '^Note\|^Picked' || true; }
java -cp "$W/cls:$CP" app.pocketbench.Checks 2>&1 | { grep -v '^Picked' || true; }
[ -f "$W/cls/app/pocketbench/Checks.class" ]
