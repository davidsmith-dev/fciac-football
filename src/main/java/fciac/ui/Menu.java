package fciac.ui;

import fciac.dao.*;
import fciac.db.Database;
import fciac.model.*;
import fciac.service.*;
import java.nio.file.Path;
import java.sql.SQLException;
import java.util.*;

public class Menu {
    private static final List<String> POSITIONS =
            List.of("QB", "RB", "WR", "TE", "OL", "DL", "LB", "DB", "K", "P", "ATH");

    private final Scanner in = new Scanner(System.in);
    private final TeamDAO teams = new TeamDAO();
    private final PlayerDAO players = new PlayerDAO();
    private final GameDAO games = new GameDAO();
    private final StatDAO stats = new StatDAO();
    private final RatingService ratings = new RatingService();

    public void run() {
        while (true) {
            System.out.println("""

                === FCIAC Football ===
                 1) Standings          2) Player leaderboard   3) Search players
                 4) List teams         5) Add team             6) Update coach      7) Delete team
                 8) Add player         9) Update player       10) Delete player
                11) List games        12) Add game            13) Add player stats
                14) Predicted rankings                        15) Predict a matchup
                16) Reset database    17) View roster         18) Import games from CSV
                19) Import players from CSV                    0) Exit""");
            int choice = readInt("Choose: ");
            try {
                switch (choice) {
                    case 1 -> standings();
                    case 2 -> leaderboard();
                    case 3 -> searchPlayers();
                    case 4 -> listTeams();
                    case 5 -> addTeam();
                    case 6 -> updateCoach();
                    case 7 -> deleteTeam();
                    case 8 -> addPlayer();
                    case 9 -> updatePlayer();
                    case 10 -> deletePlayer();
                    case 11 -> listGames();
                    case 12 -> addGame();
                    case 13 -> addStats();
                    case 14 -> predictedRankings();
                    case 15 -> predictMatchup();
                    case 16 -> { Database.rebuild(); System.out.println("Database rebuilt."); }
                    case 17 -> viewRoster();
                    case 18 -> importGames();
                    case 19 -> importPlayers();
                    case 0 -> { System.out.println("Goodbye!"); return; }
                    default -> System.out.println("Invalid choice.");
                }
            } catch (NoSuchElementException e) {
                System.out.println("Input closed. Exiting.");
                return;
            } catch (SQLException e) {
                System.out.println("Database error: " + e.getMessage());
            } catch (RuntimeException e) {
                System.out.println("Something went wrong: " + e.getMessage());
            }
        }
    }

    // ---------- read-only reports ----------
    private void standings() throws SQLException {
        int season = readInt("Season (e.g. 2026): ");
        List<StandingRow> rows = games.standings(season);
        if (rows.isEmpty()) { System.out.println("No games for that season."); return; }
        System.out.printf("%-24s %3s %3s %5s %5s%n", "Team", "W", "L", "PF", "PA");
        for (StandingRow r : rows)
            System.out.printf("%-24s %3d %3d %5d %5d%n",
                    r.team(), r.wins(), r.losses(), r.pointsFor(), r.pointsAgainst());
    }

    private void leaderboard() throws SQLException {
        String[] keys = {"rush", "pass", "rec", "td", "tackles"};
        System.out.println("1) Rushing yds  2) Passing yds  3) Receiving yds  4) Touchdowns  5) Tackles");
        int pick = readInt("Stat: ");
        if (pick < 1 || pick > keys.length) { System.out.println("Invalid stat."); return; }
        int minGames = readInt("Minimum games played: ");
        List<LeaderRow> rows = stats.leaderboard(keys[pick - 1], minGames);
        if (rows.isEmpty()) { System.out.println("No results."); return; }
        int rank = 1;
        for (LeaderRow r : rows)
            System.out.printf("%2d. %-22s %-18s GP:%-3d %5d%n", rank++, r.player(), r.team(), r.games(), r.total());
    }

    private void searchPlayers() throws SQLException {
        String name = readText("Last name contains: ", false);
        String pos = readText("Position (blank = any): ", false).toUpperCase();
        List<Player> found = players.search(name, pos.isEmpty() ? null : pos);
        if (found.isEmpty()) System.out.println("No players found.");
        for (Player p : found)
            System.out.printf("#%-3d %-10s %-14s %-3s %-20s class of %d  (id %d)%n", p.jersey(),
                    p.firstName(), p.lastName(), p.position(), p.teamName(), p.gradYear(), p.id());
    }

    private void viewRoster() throws SQLException {
        listTeams();
        int id = readInt("Team id: ");
        List<Player> roster = players.findByTeam(id);
        if (roster.isEmpty()) { System.out.println("No players on file for that team."); return; }
        for (Player p : roster)
            System.out.printf("#%-3d %-10s %-14s %-3s class of %d%n",
                    p.jersey(), p.firstName(), p.lastName(), p.position(), p.gradYear());
    }

    private void listGames() throws SQLException {
        int season = readInt("Season: ");
        List<Game> found = games.findBySeason(season);
        if (found.isEmpty()) System.out.println("No games for that season.");
        for (Game g : found)
            System.out.printf("Wk %-2d %-24s %3d  @  %-24s %3d  (id %d)%n", g.week(),
                    g.awayName(), g.awayScore(), g.homeName(), g.homeScore(), g.id());
    }

    // ---------- teams CRUD ----------
    private void listTeams() throws SQLException {
        for (Team t : teams.findAll())
            System.out.printf("%3d  %-24s %-14s coach: %s%n", t.id(), t.name(), t.town(),
                    t.headCoach() == null ? "-" : t.headCoach());
    }

    private void addTeam() throws SQLException {
        String name = readText("Team name: ", true);
        String town = readText("Town: ", true);
        String coach = readText("Head coach (optional): ", false);
        teams.insert(new Team(0, name, town, coach.isEmpty() ? null : coach));
        System.out.println("Team added.");
    }

    private void updateCoach() throws SQLException {
        listTeams();
        int id = readInt("Team id: ");
        String coach = readText("New head coach: ", true);
        System.out.println(teams.updateCoach(id, coach) ? "Updated." : "No team with that id.");
    }

    private void deleteTeam() throws SQLException {
        listTeams();
        int id = readInt("Team id to delete: ");
        if (!confirm()) return;
        System.out.println(teams.delete(id) ? "Deleted." : "No team with that id.");
    }

    // ---------- players CRUD ----------
    private void addPlayer() throws SQLException {
        listTeams();
        int teamId = readInt("Team id: ");
        String first = readText("First name: ", true);
        String last = readText("Last name: ", true);
        int jersey = readInt("Jersey number: ");
        String pos = readText("Position " + POSITIONS + ": ", true).toUpperCase();
        if (!POSITIONS.contains(pos)) { System.out.println("Not a valid position."); return; }
        int year = readInt("Graduation year: ");
        players.insert(new Player(0, teamId, first, last, jersey, pos, year, null));
        System.out.println("Player added.");
    }

    private void updatePlayer() throws SQLException {
        int id = readInt("Player id: ");
        int jersey = readInt("New jersey number: ");
        String pos = readText("New position " + POSITIONS + ": ", true).toUpperCase();
        if (!POSITIONS.contains(pos)) { System.out.println("Not a valid position."); return; }
        System.out.println(players.update(id, jersey, pos) ? "Updated." : "No player with that id.");
    }

    private void deletePlayer() throws SQLException {
        int id = readInt("Player id to delete: ");
        if (!confirm()) return;
        System.out.println(players.delete(id) ? "Deleted." : "No player with that id.");
    }

    // ---------- games + stats ----------
    private void addGame() throws SQLException {
        listTeams();
        int season = readInt("Season: ");
        int week = readInt("Week (1-15): ");
        int home = readInt("Home team id: ");
        int away = readInt("Away team id: ");
        int hs = readInt("Home score: ");
        int as = readInt("Away score: ");
        games.insert(season, week, home, away, hs, as);
        System.out.println("Game added.");
    }

    private void addStats() throws SQLException {
        int pid = readInt("Player id: ");
        int gid = readInt("Game id: ");
        int pass = readInt("Passing yds: ");
        int rush = readInt("Rushing yds: ");
        int rec = readInt("Receiving yds: ");
        int td = readInt("Touchdowns: ");
        int tkl = readInt("Tackles: ");
        stats.insert(new PlayerStat(pid, gid, pass, rush, rec, td, tkl));
        System.out.println("Stats saved.");
    }

    // ---------- CSV import ----------
    private void importGames() throws SQLException {
        String path = readText("Path to games CSV: ", true);
        int n = new CsvImporter().importGames(Path.of(path));
        System.out.println("Imported " + n + " games.");
    }

    private void importPlayers() throws SQLException {
        String path = readText("Path to players CSV: ", true);
        int n = new CsvImporter().importPlayers(Path.of(path));
        System.out.println("Imported " + n + " players.");
    }

    // ---------- algorithm ----------
    private List<TeamRating> currentRatings() throws SQLException {
        return ratings.rank(teams.findAll(), games.findAllChronological(),
                new fciac.dao.AdjustmentDAO().all());
    }

    private void predictedRankings() throws SQLException {
        int rank = 1;
        for (TeamRating r : currentRatings())
            System.out.printf("%2d. %-24s %7.1f%n", rank++, r.getName(), r.getRating());
    }

    private void predictMatchup() throws SQLException {
        listTeams();
        int homeId = readInt("Home team id: ");
        int awayId = readInt("Away team id: ");
        TeamRating home = null, away = null;
        for (TeamRating r : currentRatings()) {
            if (r.getTeamId() == homeId) home = r;
            if (r.getTeamId() == awayId) away = r;
        }
        if (home == null || away == null || home == away) {
            System.out.println("Pick two different valid teams.");
            return;
        }
        double[] hAvg = games.averages(homeId);
        double[] aAvg = games.averages(awayId);
        if (hAvg == null || aAvg == null) {
            System.out.println("Not enough game data for one of those teams.");
            return;
        }
        double p = RatingService.homeWinProbability(home, away);
        int[] score = ScorePredictor.predict(hAvg, aAvg, p);
        System.out.printf("Predicted: %s %d, %s %d%n", home.getName(), score[0], away.getName(), score[1]);
        System.out.printf("%s has a %.0f%% chance to win.%n", home.getName(), p * 100);
    }

    // ---------- input helpers (validation so bad input never crashes) ----------
    private int readInt(String prompt) {
        while (true) {
            System.out.print(prompt);
            try {
                return Integer.parseInt(in.nextLine().trim());
            } catch (NumberFormatException e) {
                System.out.println("Please enter a whole number.");
            }
        }
    }

    private String readText(String prompt, boolean required) {
        while (true) {
            System.out.print(prompt);
            String s = in.nextLine().trim();
            if (!s.isEmpty() || !required) return s;
            System.out.println("This can't be empty.");
        }
    }

    private boolean confirm() {
        return readText("Are you sure? (y/n): ", true).equalsIgnoreCase("y");
    }
}
