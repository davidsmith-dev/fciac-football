package fciac.dao;

import fciac.db.Database;
import fciac.model.LeaderRow;
import fciac.model.PlayerStat;
import java.sql.*;
import java.util.*;

public class StatDAO {
    public void insert(PlayerStat s) throws SQLException {
        String sql = """
            INSERT INTO player_game_stats
              (player_id, game_id, pass_yds, rush_yds, rec_yds, touchdowns, tackles)
            VALUES (?, ?, ?, ?, ?, ?, ?)""";
        try (Connection c = Database.connect(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, s.playerId()); ps.setInt(2, s.gameId()); ps.setInt(3, s.passYds());
            ps.setInt(4, s.rushYds()); ps.setInt(5, s.recYds());
            ps.setInt(6, s.touchdowns()); ps.setInt(7, s.tackles());
            ps.executeUpdate();
        }
    }

    /** statKey is one of: rush, pass, rec, td, tackles. 3-table JOIN + GROUP BY + HAVING. */
    public List<LeaderRow> leaderboard(String statKey, int minGames) throws SQLException {
        String sql = """
            SELECT p.first_name || ' ' || p.last_name AS player, t.name AS team,
                   COUNT(*) AS games,
                   SUM(CASE ? WHEN 'rush' THEN s.rush_yds WHEN 'pass' THEN s.pass_yds
                              WHEN 'rec' THEN s.rec_yds WHEN 'td' THEN s.touchdowns
                              WHEN 'tackles' THEN s.tackles END) AS total
            FROM player_game_stats s
            JOIN players p ON p.player_id = s.player_id
            JOIN teams t   ON t.team_id   = p.team_id
            GROUP BY p.player_id
            HAVING COUNT(*) >= ?
            ORDER BY total DESC
            LIMIT 10
            """;
        try (Connection c = Database.connect(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, statKey);
            ps.setInt(2, minGames);
            try (ResultSet rs = ps.executeQuery()) {
                List<LeaderRow> out = new ArrayList<>();
                while (rs.next()) {
                    out.add(new LeaderRow(rs.getString(1), rs.getString(2), rs.getInt(3), rs.getInt(4)));
                }
                return out;
            }
        }
    }
}
