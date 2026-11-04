#!/bin/bash
# Runs the desktop app inside Docker, showing the window on a Mac via XQuartz.
# One-time setup: brew install --cask xquartz, open XQuartz, Settings > Security >
# tick "Allow connections from network clients", then quit and reopen XQuartz.
cd "$(dirname "$0")"
open -a XQuartz
xhost +localhost >/dev/null
docker build -f Dockerfile.gui -t fciac-football-gui .
docker run --rm -e DISPLAY=host.docker.internal:0 -v fciac-gui-data:/app/.fciac-football fciac-football-gui
