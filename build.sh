#!/usr/bin/env bash
#
# Build ChikoChikoMachine v3 without Maven.
# Requires: a JDK (javac) and the path to your Fiji's ij.jar.
#
# Usage:
#   ./build.sh /path/to/Fiji.app/jars/ij-1.54x.jar
#
# Then copy the produced ChikoChikoMachine_v3.jar into Fiji.app/plugins/
# and restart Fiji. The command appears under: Plugins > Tracking > ChikoChikoMachine v3
#
set -e

IJ_JAR="${1:-}"
if [[ -z "$IJ_JAR" || ! -f "$IJ_JAR" ]]; then
    echo "Locating ij.jar in common Fiji paths..."
    for c in \
        /Applications/Fiji.app/jars/ij-*.jar \
        "$HOME"/Fiji.app/jars/ij-*.jar \
        /opt/Fiji.app/jars/ij-*.jar; do
        if [[ -f $c ]]; then IJ_JAR="$c"; break; fi
    done
fi

if [[ -z "$IJ_JAR" || ! -f "$IJ_JAR" ]]; then
    echo "ERROR: ij.jar not found. Pass it explicitly:"
    echo "  ./build.sh /path/to/Fiji.app/jars/ij-1.54x.jar"
    exit 1
fi

echo "Using ImageJ jar: $IJ_JAR"

ROOT="$(cd "$(dirname "$0")" && pwd)"
OUT="$ROOT/target/classes"
rm -rf "$OUT"
mkdir -p "$OUT"

find "$ROOT/src/main/java" -name "*.java" > "$ROOT/srcs.txt"
echo "Compiling $(wc -l < "$ROOT/srcs.txt") source files (Java 8 target)..."
javac --release 8 -cp "$IJ_JAR" -d "$OUT" -encoding UTF-8 @"$ROOT/srcs.txt"

cp "$ROOT/src/main/resources/plugins.config" "$OUT/"

JAR="$ROOT/ChikoChikoMachine_v3.jar"
( cd "$OUT" && jar cf "$JAR" . )
echo "Built: $JAR"
echo "Copy it into Fiji.app/plugins/ and restart Fiji."
