#!/bin/bash
# Opens the desktop app window.
cd "$(dirname "$0")"
[ -f target/fciac-football-1.0.jar ] || mvn -q package
java -jar target/fciac-football-1.0.jar
