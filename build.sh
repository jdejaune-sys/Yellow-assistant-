#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
bt=${BUILD_TOOLS:-"$ANDROID_HOME/build-tools/35.0.0"}
api=${ANDROID_JAR:-"$ANDROID_HOME/platforms/android-35/android.jar"}
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
mkdir -p "$work/classes" out
assets=assets
if [[ -n "${YELLOW_LIDL_QR_PNG:-}${YELLOW_FRANPRIX_PNG:-}" ]]; then
  assets="$work/assets"
  cp -R assets "$assets"
  python3 - "$assets/app.js" "${YELLOW_LIDL_QR_PNG:-}" "${YELLOW_FRANPRIX_PNG:-}" <<'PYTHON'
import base64, pathlib, sys
script = pathlib.Path(sys.argv[1])
code = script.read_text()
for symbol, filename in zip(("bundledLidlQr", "bundledFranprix"), sys.argv[2:]):
    if filename:
        marker = f'const {symbol} = "";'
        assert code.count(marker) == 1
        data = base64.b64encode(pathlib.Path(filename).read_bytes()).decode("ascii")
        code = code.replace(marker, f'const {symbol} = "data:image/png;base64,{data}";')
script.write_text(code)
PYTHON
fi
"$bt/aapt" package -f -M AndroidManifest.xml -S res -A "$assets" -I "$api" -F "$work/base.apk"
if [[ -n "${ECJ:-}" ]]; then
 java -jar "$ECJ" -nowarn -1.8 -encoding UTF-8 -classpath "$api" -d "$work/classes" src/fr/jour/assistant/*.java
else
 javac -encoding UTF-8 -source 8 -target 8 -classpath "$api" -d "$work/classes" src/fr/jour/assistant/*.java
fi
(cd "$work/classes" && zip -q -r "$work/classes.jar" .)
"$bt/d8" --min-api 28 --lib "$api" --output "$work" "$work/classes.jar"
(cd "$work" && zip -q base.apk classes.dex)
"$bt/zipalign" -f 4 "$work/base.apk" out/Yellow-Assistant-unsigned.apk
