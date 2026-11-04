-- FCIAC football database schema (SQLite)
CREATE TABLE teams (
  team_id    INTEGER PRIMARY KEY AUTOINCREMENT,
  name       TEXT NOT NULL UNIQUE,
  town       TEXT NOT NULL,
  head_coach TEXT
);

CREATE TABLE players (
  player_id     INTEGER PRIMARY KEY AUTOINCREMENT,
  team_id       INTEGER NOT NULL REFERENCES teams(team_id) ON DELETE CASCADE,
  first_name    TEXT NOT NULL,
  last_name     TEXT NOT NULL,
  jersey_number INTEGER NOT NULL CHECK (jersey_number BETWEEN 0 AND 99),
  position      TEXT NOT NULL CHECK (position IN ('QB','RB','WR','TE','OL','DL','LB','DB','K','P','ATH')),
  grad_year     INTEGER NOT NULL CHECK (grad_year BETWEEN 2024 AND 2032),
  UNIQUE (team_id, jersey_number)
);

CREATE TABLE games (
  game_id      INTEGER PRIMARY KEY AUTOINCREMENT,
  season       INTEGER NOT NULL,
  week         INTEGER NOT NULL CHECK (week BETWEEN 1 AND 15),
  home_team_id INTEGER NOT NULL REFERENCES teams(team_id),
  away_team_id INTEGER NOT NULL REFERENCES teams(team_id),
  home_score   INTEGER NOT NULL CHECK (home_score >= 0),
  away_score   INTEGER NOT NULL CHECK (away_score >= 0),
  CHECK (home_team_id <> away_team_id),
  UNIQUE (season, week, home_team_id)
);

-- Junction table: many players <-> many games
CREATE TABLE player_game_stats (
  player_id  INTEGER NOT NULL REFERENCES players(player_id) ON DELETE CASCADE,
  game_id    INTEGER NOT NULL REFERENCES games(game_id) ON DELETE CASCADE,
  pass_yds   INTEGER NOT NULL DEFAULT 0 CHECK (pass_yds >= 0),
  rush_yds   INTEGER NOT NULL DEFAULT 0 CHECK (rush_yds >= 0),
  rec_yds    INTEGER NOT NULL DEFAULT 0 CHECK (rec_yds >= 0),
  touchdowns INTEGER NOT NULL DEFAULT 0 CHECK (touchdowns >= 0),
  tackles    INTEGER NOT NULL DEFAULT 0 CHECK (tackles >= 0),
  PRIMARY KEY (player_id, game_id)
);
