#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
mkdir -p build/test
if [ ! -s .deps/json.jar ]; then bash tools/dependencies.sh tests; fi
src=src/ru/zvonok/app
java -m jdk.compiler/com.sun.tools.javac.Main -encoding UTF-8 -cp .deps/json.jar -d build/test "$src"/{Book,Lang,Tables,IntentModel,Planner,Assistant,Advice,Moment,Office}.java tests/*.java
for suite in CheckModel Scenarios Documents TimeMatrix; do
  java -cp build/test:.deps/json.jar ru.zvonok.app.$suite
done
