#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT
main=src/client/java/com/donutsmp/client
javac -d "$tmp" "$main/Module.java" "$main/ModuleQuery.java" "$main/Preferences.java" "$main/RtpSurvey.java" "$main/SurveyHeading.java" "$main/DeepslateEntry.java" tests/PreferencesSmoke.java tests/RtpSurveySmoke.java tests/DeepslateEntrySmoke.java
java -cp "$tmp" com.donutsmp.client.PreferencesSmoke "$tmp"
java -cp "$tmp" com.donutsmp.client.RtpSurveySmoke
java -cp "$tmp" com.donutsmp.client.DeepslateEntrySmoke
