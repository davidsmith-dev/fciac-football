package fciac.dao;

import fciac.db.Database;
import fciac.model.Player;
import java.sql.*;
import java.util.*;

public class PlayerDAO {
    private static final String SELECT = """
        SELECT p.player_id, p.team_id, p.first_name, p.last_name, p.jersey_number,
               p.position, p.grad_year, t.name
        FROM players p JOIN teams t ON t.team_id = p.team_id
        """;

    private static List<Player> readAll(ResultSet rs) throws SQLException {
        List<Player> out = new ArrayList<>();
        while (rs.next()) {
            out.add(new Player(rs.getInt(1), rs.getInt(2), rs.getString(3), rs.getString(4),
                    rs.getInt(5), rs.getString(6), rs.getInt(7), rs.getString(8)));
        }
        return out;
    }

    /** Filtered search driven by user input. Null position = any position. */
    public List<Player> search(String lastName, String position) throws SQLException {
        String sql = SELECT + " WHERE p.last_name LIKE ? AND (? IS NULL OR p.position = ?)"
                            + " ORDER BY p.last_name, p.first_name";
        try (Connection c = Database.connect(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, "%" + lastName + "%");   // wildcard goes in the VALUE, not the SQL
            ps.setString(2, position);
            ps.setString(3, position);
            try (ResultSet rs = ps.executeQuery()) {
                return readAll(rs);
            }
        }
    }

    /** Everyone on one team, ordered by jersey number. */
    public List<Player> findByTeam(int teamId) throws SQLException {
        String sql = SELECT + " WHERE p.team_id = ? ORDER BY p.jersey_number";
        try (Connection c = Database.connect(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, teamId);
            try (ResultSet rs = ps.executeQuery()) {
                return readAll(rs);
            }
        }
    }

    public void insert(Player p) throws SQLException {
        String sql = """
            INSERT INTO players (team_id, first_name, last_name, jersey_number, position, grad_year)
            VALUES (?, ?, ?, ?, ?, ?)""";
        try (Connection c = Database.connect(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, p.teamId());
            ps.setString(2, p.firstName());
            ps.setString(3, p.lastName());
            ps.setInt(4, p.jersey());
            ps.setString(5, p.position());
            ps.setInt(6, p.gradYear());
            ps.executeUpdate();
        }
    }

    public boolean update(int id, int jersey, String position) throws SQLException {
        String sql = "UPDATE players SET jersey_number = ?, position = ? WHERE player_id = ?";
        try (Connection c = Database.connect(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, jersey);
            ps.setString(2, position);
            ps.setInt(3, id);
            return ps.executeUpdate() > 0;
        }
    }

    /** Changes every editable field of an existing player. */
    public boolean updateAll(Player p) throws SQLException {
        String sql = """
            UPDATE players SET first_name = ?, last_name = ?, jersey_number = ?, position = ?, grad_year = ?
            WHERE player_id = ?""";
        try (Connection c = Database.connect(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, p.firstName());
            ps.setString(2, p.lastName());
            ps.setInt(3, p.jersey());
            ps.setString(4, p.position());
            ps.setInt(5, p.gradYear());
            ps.setInt(6, p.id());
            return ps.executeUpdate() > 0;
        }
    }

    public boolean delete(int id) throws SQLException {
        String sql = "DELETE FROM players WHERE player_id = ?";
        try (Connection c = Database.connect(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, id);
            return ps.executeUpdate() > 0;
        }
    }
}
