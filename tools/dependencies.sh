#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
mkdir -p .deps
cd .deps
download(){
  local target="$1" sha="$2" url="$3"
  if [[ ! -s "$target" ]] || ! echo "$sha  $target" | sha256sum --status -c -; then
    curl -fsSL --retry 3 "$url" -o "$target.new"
    echo "$sha  $target.new" | sha256sum -c -
    mv "$target.new" "$target"
  fi
}
download json.jar 3cf6cd6892e32e2b4c1c39e0f52f5248a2f5b37646fdfbb79a66b46b618414ed https://repo.maven.apache.org/maven2/org/json/json/20240303/json-20240303.jar
if [[ "${1:-}" == tests ]]; then exit; fi
download ocr.aar 5bcff63c12baf46bfad9776292c93df62421cec3fe52eb62f03202f49bda8c34 https://jitpack.io/cz/adaptech/tesseract4android/tesseract4android/4.8.0/tesseract4android-4.8.0.aar
download rus.traineddata e16e5e036cce1d9ec2b00063cf8b54472625b9e14d893a169e2b0dedeb4df225 https://raw.githubusercontent.com/tesseract-ocr/tessdata_fast/main/rus.traineddata
download eng.traineddata 7d4322bd2a7749724879683fc3912cb542f19906c83bcc1a52132556427170b2 https://raw.githubusercontent.com/tesseract-ocr/tessdata_fast/main/eng.traineddata
unzip -p ocr.aar classes.jar > tess.jar
