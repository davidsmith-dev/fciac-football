package fciac.dao;

import fciac.db.Database;
import fciac.model.Game;
import fciac.model.StandingRow;
import java.sql.*;
import java.util.*;

public class GameDAO {
    // JOIN across 3 tables: games + teams (home) + teams (away)
    private static final String SELECT = """
        SELECT g.game_id, g.season, g.week, g.home_team_id, g.away_team_id,
               g.home_score, g.away_score, h.name, a.name
        FROM games g
        JOIN teams h ON h.team_id = g.home_team_id
        JOIN teams a ON a.team_id = g.away_team_id
        """;

    /** Every season that has games, newest first. */
    public List<Integer> seasons() throws SQLException {
        String sql = "SELECT DISTINCT season FROM games ORDER BY season DESC";
        try (Connection c = Database.connect();
             PreparedStatement ps = c.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            List<Integer> out = new ArrayList<>();
            while (rs.next()) out.add(rs.getInt(1));
            return out;
        }
    }

    public List<Game> findBySeason(int season) throws SQLException {
        return query(SELECT + " WHERE g.season = ? ORDER BY g.week, g.game_id", season);
    }

    /** Every game in chronological order. The rating algorithm needs this order. */
    public List<Game> findAllChronological() throws SQLException {
        return query(SELECT + " ORDER BY g.season, g.week, g.game_id");
    }

    /** Every game the two teams played against each other (either one at home), oldest first. */
    public List<Game> headToHead(int teamA, int teamB) throws SQLException {
        return query(SELECT + """
             WHERE (g.home_team_id = ? AND g.away_team_id = ?)
                OR (g.home_team_id = ? AND g.away_team_id = ?)
             ORDER BY g.season, g.week, g.game_id""", teamA, teamB, teamB, teamA);
    }

    /** Every game one team played, home or away, oldest first. */
    public List<Game> findForTeam(int teamId) throws SQLException {
        return query(SELECT + """
             WHERE g.home_team_id = ? OR g.away_team_id = ?
             ORDER BY g.season, g.week, g.game_id""", teamId, teamId);
    }

    private List<Game> query(String sql, Integer... params) throws SQLException {
        try (Connection c = Database.connect(); PreparedStatement ps = c.prepareStatement(sql)) {
            for (int i = 0; i < params.length; i++) ps.setInt(i + 1, params[i]);
            try (ResultSet rs = ps.executeQuery()) {
                List<Game> out = new ArrayList<>();
                while (rs.next()) {
                    out.add(new Game(rs.getInt(1), rs.getInt(2), rs.getInt(3), rs.getInt(4), rs.getInt(5),
                            rs.getInt(6), rs.getInt(7), rs.getString(8), rs.getString(9)));
                }
                return out;
            }
        }
    }

    public void insert(int season, int week, int homeId, int awayId, int homeScore, int awayScore)
            throws SQLException {
        String sql = """
            INSERT INTO games (season, week, home_team_id, away_team_id, home_score, away_score)
            VALUES (?, ?, ?, ?, ?, ?)""";
        try (Connection c = Database.connect(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, season); ps.setInt(2, week); ps.setInt(3, homeId);
            ps.setInt(4, awayId); ps.setInt(5, homeScore); ps.setInt(6, awayScore);
            ps.executeUpdate();
        }
    }

    /** Aggregate query: GROUP BY + SUM, with each game counted once per team. */
    public List<StandingRow> standings(int season) throws SQLException {
        String sql = """
            SELECT t.name,
                   SUM(CASE WHEN r.pf > r.pa THEN 1 ELSE 0 END) AS wins,
                   SUM(CASE WHEN r.pf < r.pa THEN 1 ELSE 0 END) AS losses,
                   SUM(r.pf) AS points_for,
                   SUM(r.pa) AS points_against
            FROM teams t
            JOIN (
                SELECT home_team_id AS team_id, home_score AS pf, away_score AS pa
                  FROM games WHERE season = ?
                UNION ALL
                SELECT away_team_id, away_score, home_score
                  FROM games WHERE season = ?
            ) r ON r.team_id = t.team_id
            GROUP BY t.team_id, t.name
            ORDER BY wins DESC, (points_for - points_against) DESC
            """;
        try (Connection c = Database.connect(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, season);
            ps.setInt(2, season);
            try (ResultSet rs = ps.executeQuery()) {
                List<StandingRow> out = new ArrayList<>();
                while (rs.next()) {
                    out.add(new StandingRow(rs.getString(1), rs.getInt(2), rs.getInt(3),
                            rs.getInt(4), rs.getInt(5)));
                }
                return out;
            }
        }
    }

    /** Returns {avgPointsFor, avgPointsAgainst}, or null if the team has no games. */
    public double[] averages(int teamId) throws SQLException {
        String sql = """
            SELECT AVG(pf), AVG(pa) FROM (
                SELECT home_score AS pf, away_score AS pa FROM games WHERE home_team_id = ?
                UNION ALL
                SELECT away_score, home_score FROM games WHERE away_team_id = ?
            )""";
        try (Connection c = Database.connect(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, teamId);
            ps.setInt(2, teamId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next() || rs.getObject(1) == null) return null;
                return new double[] { rs.getDouble(1), rs.getDouble(2) };
            }
        }
    }
}
