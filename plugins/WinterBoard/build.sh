#!/usr/bin/env bash
set -euo pipefail
if [ "$#" -ne 2 ]; then
  echo 'Usage: build.sh <Paper API and dependency classpath> <absolute output JAR path>' >&2
  exit 1
fi
classes=$(mktemp -d)
trap 'rm -rf "$classes"' EXIT
cd -- "$(dirname -- "$0")"
mapfile -d '' -t sources < <(find src/main/java src/shared/java -name '*.java' -print0)
"${JAVA_HOME:+$JAVA_HOME/bin/}javac" -proc:none --release 21 -encoding UTF-8 -cp "$1" -d "$classes" "${sources[@]}"
"${JAVA_HOME:+$JAVA_HOME/bin/}jar" --create --file "$2" -C "$classes" . -C src/main/resources .
