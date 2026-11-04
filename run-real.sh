#!/bin/bash
# Console version against the real-data database (data/real.db).
cd "$(dirname "$0")"
DB_PATH=data/real.db SEED_FILE=/db/teams.sql java -cp target/fciac-football-1.0.jar fciac.App
