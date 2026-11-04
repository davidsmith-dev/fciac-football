#!/bin/bash
# Builds a real double-clickable "FCIAC Football.app" into dist/ (needs JDK 17+ and Maven).
set -e
cd "$(dirname "$0")"
mvn -q package
rm -rf dist build-input
mkdir -p dist build-input
cp target/fciac-football-1.0.jar build-input/
jpackage --type app-image --name "FCIAC Football" \
  --input build-input --main-jar fciac-football-1.0.jar \
  --main-class fciac.gui.GuiApp --dest dist
echo "Done. Double-click dist/FCIAC\ Football.app (or drag it to Applications)."
