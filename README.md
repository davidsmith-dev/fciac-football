# FCIAC Football Database

A Java desktop app (Swing window) backed by a SQLite database, plus a console menu version. It stores
football teams, players, game results, and player stats; shows standings, rosters, and search; and
predicts rankings and matchup scores with a rating algorithm written in Java (Elo-style, not SQL).

Built for the APCS-A Capstone: Java + Relational Database.

**Target user:** a coach, player, or fan who wants to look up standings, rosters, and leaders, and
see which team a matchup favors.

## Features

- Standings by season, player leaderboards (rushing, passing, receiving, TDs, tackles)
- Player search by last name and position, and roster view for any team
- Full CRUD on teams and players; add games and player stats
- Predicted rankings (Elo with margin-of-victory bonus and home-field edge)
- Pick two teams and see a predicted score and win probability
- Import games and players from CSV files (all-or-nothing transaction)
- Desktop window: add, edit, and delete players on the Rosters tab (double-click a player to edit)
- **Trends tab:** a line chart of every team's power rating week by week; hover to read the values
- **Power boosts:** a manual adjustment per team (Rankings tab, Adjust power...) shown in its own column and
  included in rankings, trends, and matchup predictions. The "Include power boosts" checkbox shows the
  raw game-based ratings instead
- **Head-to-Head tab:** pick two teams to see every game they played each other, the series record, and the
  average margin (one SQL query joining games to teams twice). It also compares the two teams through the
  opponents they have in common, which helps when they never met
- Light/dark and color themes: buttons in the header bar (sun/moon and palette), or the View menu. Six color
  themes plus a custom color, remembered between launches
- The Standings page has a **Power** column showing each team's rank on the Rankings tab (boosts included);
  the win-loss records themselves are always the real results

## Run it

You need Java 17+ and Maven.

### Desktop app (a real window)

```bash
mvn -q package
java -jar target/fciac-football-1.0.jar      # or ./run-gui.sh, or double-click the jar
```

On first launch a welcome dialog offers to load the FCIAC teams and the CSV files in `import/`
(or sample data). The database is stored at `~/.fciac-football/fciac.db`. The window has tabs for
Standings, Rankings, Trends, Rosters, Player Search, Leaders (shown only once player stats exist), Games,
Matchup, and Head-to-Head. The File menu imports CSVs or starts over.

To make a real Mac app you can double-click (and drag to Applications):

```bash
./make-mac-app.sh        # creates dist/FCIAC Football.app
```

It is unsigned, so on another Mac use right-click, then Open the first time.

### Console menu version

```bash
java -cp target/fciac-football-1.0.jar fciac.App
```

This builds a **sample database** (`data/fciac.db`) from `schema.sql` + `seed.sql`. All names and
scores in `seed.sql` are made up. Menu option 16 resets it. The console menu is also where you add,
edit, and delete teams and players, and enter player stats; the desktop window is for viewing and
importing.

### Run with real data

Real team, game, and player data lives in `import/` (not committed to GitHub). Run:

```bash
./run-real.sh
```

or, by hand:

```bash
DB_PATH=data/real.db SEED_FILE=/db/teams.sql java -cp target/fciac-football-1.0.jar fciac.App
```

Then choose **18** and enter `import/games.csv`, then **19** and enter `import/players.csv`.

### Run the desktop app in Docker (Mac)

```bash
brew install --cask xquartz     # one time; open XQuartz > Settings > Security >
                                # tick "Allow connections from network clients", restart XQuartz
./run-docker-gui.sh
```

The container runs the same Swing app and XQuartz shows its window on your Mac. GitHub Actions
(`.github/workflows/docker.yml`) rebuilds both Docker images on every push to check they still build.

### Run with Docker (console)

```bash
docker build -t fciac-football .
docker run -it --rm -v fciac-data:/app/data fciac-football
```

Docker runs the console version, because a container cannot open a desktop window. `-it` is required because it is interactive. To use real CSVs from a local `import/` folder:

```bash
docker run -it --rm \
  -e DB_PATH=/app/data/real.db -e SEED_FILE=/db/teams.sql \
  -v fciac-data:/app/data -v "$(pwd)/import:/app/import" \
  fciac-football
```

Then import from `/app/import/games.csv` and `/app/import/players.csv`.

## Schema

```mermaid
erDiagram
    TEAMS ||--o{ PLAYERS : "has roster"
    TEAMS ||--o{ GAMES : "plays home"
    TEAMS ||--o{ GAMES : "plays away"
    TEAMS ||--o| RATING_ADJUSTMENTS : "may have a boost"
    PLAYERS ||--o{ PLAYER_GAME_STATS : "records"
    GAMES ||--o{ PLAYER_GAME_STATS : "contains"
    TEAMS { int team_id PK
            string name UK
            string town
            string head_coach }
    PLAYERS { int player_id PK
              int team_id FK
              string first_name
              string last_name
              int jersey_number
              string position
              int grad_year }
    GAMES { int game_id PK
            int season
            int week
            int home_team_id FK
            int away_team_id FK
            int home_score
            int away_score }
    RATING_ADJUSTMENTS { int team_id PK
                         int points }
    PLAYER_GAME_STATS { int player_id PK
                        int game_id PK
                        int pass_yds
                        int rush_yds
                        int rec_yds
                        int touchdowns
                        int tackles }
```

- **teams**: one row per school. `name` is UNIQUE.
- **players**: many players per team (one-to-many, foreign key `team_id`). Jersey numbers are
  UNIQUE within a team; `position` and `grad_year` have CHECK constraints.
- **games**: one row per game with home and away team foreign keys. A CHECK stops a team playing itself.
- **rating_adjustments**: optional manual power boost per team (one-to-one with teams, `points` is
  CHECKed to -500..500). It is added by `migrate_1.sql`, which runs once per database (tracked with
  `PRAGMA user_version`), so databases made by older versions are upgraded without losing data.
- **player_game_stats**: junction table for the many-to-many relationship between players and games.

**Normalization (3NF):** every non-key column depends only on its table's key. Standings, records,
and ratings are not stored; they are computed from `games`, so nothing is duplicated and nothing can
get out of sync. There is no intentional denormalization.

## Questions my database can answer

1. **Who leads the conference in standings?** (aggregate, `GameDAO.standings`)
   ```sql
   SELECT t.name,
          SUM(CASE WHEN r.pf > r.pa THEN 1 ELSE 0 END) AS wins,
          SUM(CASE WHEN r.pf < r.pa THEN 1 ELSE 0 END) AS losses
   FROM teams t
   JOIN (SELECT home_team_id AS team_id, home_score AS pf, away_score AS pa FROM games WHERE season = 2026
         UNION ALL
         SELECT away_team_id, away_score, home_score FROM games WHERE season = 2026) r
     ON r.team_id = t.team_id
   GROUP BY t.team_id, t.name
   ORDER BY wins DESC;
   ```
2. **Who are the top rushers with at least N games?** (3-table JOIN, GROUP BY, HAVING)
   ```sql
   SELECT p.first_name || ' ' || p.last_name AS player, t.name AS team,
          COUNT(*) AS games, SUM(s.rush_yds) AS total
   FROM player_game_stats s
   JOIN players p ON p.player_id = s.player_id
   JOIN teams t ON t.team_id = p.team_id
   GROUP BY p.player_id
   HAVING COUNT(*) >= 3
   ORDER BY total DESC LIMIT 10;
   ```
3. **What were all the results in a season?** (3-table JOIN: games plus home and away teams)
   ```sql
   SELECT g.week, a.name AS away, g.away_score, h.name AS home, g.home_score
   FROM games g
   JOIN teams h ON h.team_id = g.home_team_id
   JOIN teams a ON a.team_id = g.away_team_id
   WHERE g.season = 2026
   ORDER BY g.week;
   ```
4. **Which players have a given last name or position?** (filtered search driven by user input)
   ```sql
   SELECT p.first_name, p.last_name, p.position, t.name
   FROM players p JOIN teams t ON t.team_id = p.team_id
   WHERE p.last_name LIKE ? AND (? IS NULL OR p.position = ?);
   ```
5. **How many points does a team score and allow on average?** (used by the score predictor)
   ```sql
   SELECT AVG(pf), AVG(pa) FROM (
     SELECT home_score AS pf, away_score AS pa FROM games WHERE home_team_id = ?
     UNION ALL
     SELECT away_score, home_score FROM games WHERE away_team_id = ?);
   ```

All user input goes through `PreparedStatement`. No SQL is built by string concatenation.

## Java algorithms (not SQL)

- `RatingService`: Elo ratings with a margin-of-victory bonus and home-field edge, plus a
  hand-written insertion sort. `Rankable` is the interface that `TeamRating` implements.
- `ScorePredictor`: expected score = average of a team's offense and the opponent's defense, with
  the Elo ratings deciding the winner. If the score averages disagree with the Elo win probability,
  the score is shifted (same total points) so the favorite wins narrowly, so the score and the win
  chance never contradict each other.

## Project layout

```
src/main/java/fciac/
  App.java            console entry point
  gui/                Swing desktop app (GuiApp, MainFrame, one panel per tab)
  db/Database.java    connection, builds DB from SQL scripts
  model/              Team, Player, Game, PlayerStat, StandingRow, LeaderRow
  dao/                TeamDAO, PlayerDAO, GameDAO, StatDAO (all SQL lives here)
  service/            RatingService, ScorePredictor, CsvImporter, Rankable, TeamRating
  ui/Menu.java        console menu and input validation
src/main/resources/db/  schema.sql, seed.sql (sample), teams.sql (real teams)
import/                 games.csv, players.csv (real data, not committed)
```

## About the data

- Game results and rosters were collected from public MaxPreps pages for a class project.
  Positions listed as blank on the source were set to `ATH` (athlete).
- 8 player records have placeholder values because the source was missing them: 4 graduation
  years were set to 2027 and 4 jersey numbers were reassigned to avoid duplicates.
- The sample `seed.sql` data is entirely fictional.
- Out-of-conference opponents appear as teams without rosters so their games count in standings
  and ratings.

## Reflection: what I would change if I started over

- Add a `seasons` table and a `conference` flag on teams instead of treating every team the same.
- Stop stats being entered for a player whose team did not play in that game (currently not checked).
- Handle ties in standings; only the rating code handles them now.
- Store per-season totals as well, since public sources often only list season totals.
- Add JUnit tests for the DAO layer.
