package fciac.dao;

import fciac.db.Database;
import java.sql.*;
import java.util.*;

/** Manual rating boosts, one row per team (see migrate_1.sql). */
public class AdjustmentDAO {
    /** team id -> boost in rating points (teams with no row have no boost). */
    public Map<Integer, Integer> all() throws SQLException {
        String sql = "SELECT team_id, points FROM rating_adjustments";
        try (Connection c = Database.connect();
             PreparedStatement ps = c.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            Map<Integer, Integer> out = new HashMap<>();
            while (rs.next()) out.put(rs.getInt(1), rs.getInt(2));
            return out;
        }
    }

    public void set(int teamId, int points) throws SQLException {
        String sql = """
            INSERT INTO rating_adjustments (team_id, points) VALUES (?, ?)
            ON CONFLICT(team_id) DO UPDATE SET points = excluded.points""";
        try (Connection c = Database.connect(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, teamId);
            ps.setInt(2, points);
            ps.executeUpdate();
        }
    }
}
