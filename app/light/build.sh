#!/bin/bash
# Builds the light app with Ubuntu's own packages only: no Gradle, no Android Studio, no Google download.
#   sudo apt-get install aapt apksigner zipalign libandroid-23-java android-sdk-platform-23 dalvik-exchange openjdk-17-jdk-headless
# usage: PB_KS_PASS=... app/light/build.sh <keystore> <key name> <output folder> [https://your-site.example/]
# Run scripts/build.py first. The password is only read from PB_KS_PASS and never written anywhere.
set -euo pipefail
KS=$(realpath "$1"); KEY=$2; OUT=$(realpath -m "$3"); SITE=${4:-}; : "${PB_KS_PASS:?set PB_KS_PASS first}"
cd "$(dirname "$0")"; ROOT=$(realpath ../..); JAR=/usr/lib/android-sdk/platforms/android-23/android.jar; W=$(mktemp -d); trap 'rm -rf "${W:?}"' EXIT
mkdir -p "$W"/{assets,gen,stub,cls} "$OUT"; unset JAVA_TOOL_OPTIONS _JAVA_OPTIONS
python3 "$ROOT/scripts/www.py" light "$W/assets/public" $SITE
W=$W ROOT=$ROOT python3 - <<'P'
import json,os
e=os.environ;v=json.load(open(e['ROOT']+'/VERSION.json'));t=open('AndroidManifest.xml').read()
for a,b in(('%%CODE%%',str(v['lightCode'])),('%%NAME%%',v['light']),('%%ID%%','app.pocketbench'),('%%SHARE%%\n',open('../share-filters.xml').read())):assert t.count(a)==1,a;t=t.replace(a,b)
open(e['W']+'/AndroidManifest.xml','w').write(t)
# one date for every file, so the same source gives the same APK
import time,calendar;d=calendar.timegm(time.strptime(v['date'],'%Y-%m-%d'))
for r,_,fs in os.walk(e['W']+'/assets'):
    for f in fs:os.utime(os.path.join(r,f),(d,d))
P
RES="-S res -S ../shared/res"
aapt package -f -m --auto-add-overlay -J "$W/gen" -M "$W/AndroidManifest.xml" $RES -I "$JAR"
JC="javac -nowarn -source 8 -target 8 -bootclasspath $JAR -encoding UTF-8 -Xlint:-options"
$JC -d "$W/stub" $(find stubs -name '*.java' | sort)
$JC -Xlint:all,-options,-deprecation -cp "$W/stub" -d "$W/cls" $(find ../shared/java java "$W/gen" -name '*.java' | sort)
dalvik-exchange --dex --min-sdk-version=26 --output="$W/classes.dex" "$W/cls"
aapt package -f --auto-add-overlay -M "$W/AndroidManifest.xml" $RES -A "$W/assets" -I "$JAR" -F "$W/a.apk"
(cd "$W" && aapt add -k a.apk classes.dex >/dev/null)
zipalign -f -p 4 "$W/a.apk" "$W/b.apk"
apksigner sign --ks "$KS" --ks-key-alias "$KEY" --ks-pass env:PB_KS_PASS --v1-signing-enabled false --v2-signing-enabled true --v3-signing-enabled true --out "$OUT/pocket-bench-light.apk" "$W/b.apk"
rm -f "$OUT/pocket-bench-light.apk.idsig"; apksigner verify --min-sdk-version 26 "$OUT/pocket-bench-light.apk"
python3 "$ROOT/scripts/version.py" light "$OUT/pocket-bench-light.apk" pocket-bench-light.apk | tee "$OUT/version-light.json"
