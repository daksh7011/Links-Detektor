#!/bin/sh
# Writes the version config from the Gradle catalog, then generates the Xcode project from project.yml.
set -eu
cd "$(dirname "$0")/.."
./gradlew -q :client:writeIosVersionConfig
cd iosApp
xcodegen generate
