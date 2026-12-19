#!/usr/bin/env bash
# Build + run.  Usage: ./run.sh [--demo]   |   ./run.sh test
set -e
mkdir -p out
javac -d out $(find src -name '*.java')
if [ "$1" = "test" ]; then java -cp out bloodbank.TestRunner; else java -cp out bloodbank.Main "$@"; fi
