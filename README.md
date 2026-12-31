# FCIAC Football Database

A desktop app for looking up FCIAC high school football teams, players and scores. You can also pick any two teams and see who the app thinks would win.

I play football in this conference, and I built this for my computer science capstone.

**Built with:** Java, SQLite and Swing (Java's window toolkit)

## What it does

- Shows standings, rosters, game results and player leaders
- Lets you search for players by last name and position
- Ranks every team with a rating formula called Elo (beating a good team is worth more than beating a weak one)
- Predicts the score and win chance for any matchup
- Charts how each team's rating changes week by week

## How to run it

You need [Java 17 or newer](https://adoptium.net) and [Maven](https://maven.apache.org/install.html).

1. Download this repo (green **Code** button, then **Download ZIP**) and unzip it.
2. Open a terminal in that folder and run:

```bash
mvn -q package
java -jar target/fciac-football-1.0.jar
```

3. When the window opens, choose **Use sample data**.

The names and scores in the sample data are made up. I keep the real rosters off GitHub.

## Where to look in the code

- `src/main/java/fciac/service` has the ranking and score prediction
- `src/main/java/fciac/dao` has all the database queries
- `src/main/java/fciac/gui` has the window and its tabs

## What I would do next

I would add automated tests for the database code and handle tie games in the standings.

The database design, example queries and full write-up are in [docs/DETAILS.md](docs/DETAILS.md).
