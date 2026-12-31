#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT
main=src/client/java/com/donutsmp/client
javac -d "$tmp" "$main/Module.java" "$main/Preferences.java" tests/PreferencesSmoke.java
java -cp "$tmp" com.donutsmp.client.PreferencesSmoke "$tmp"
