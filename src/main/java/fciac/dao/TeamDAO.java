package fciac.dao;

import fciac.db.Database;
import fciac.model.Team;
import java.sql.*;
import java.util.*;

public class TeamDAO {
    public List<Team> findAll() throws SQLException {
        String sql = "SELECT team_id, name, town, head_coach FROM teams ORDER BY name";
        try (Connection c = Database.connect();
             PreparedStatement ps = c.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            List<Team> out = new ArrayList<>();
            while (rs.next()) {
                out.add(new Team(rs.getInt(1), rs.getString(2), rs.getString(3), rs.getString(4)));
            }
            return out;
        }
    }

    /** Names of teams that have at least one player on file (the FCIAC teams, as opposed to opponents). */
    public Set<String> namesWithRosters() throws SQLException {
        String sql = "SELECT DISTINCT t.name FROM teams t JOIN players p ON p.team_id = t.team_id";
        try (Connection c = Database.connect();
             PreparedStatement ps = c.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            Set<String> out = new HashSet<>();
            while (rs.next()) out.add(rs.getString(1));
            return out;
        }
    }

    public void insert(Team t) throws SQLException {
        String sql = "INSERT INTO teams (name, town, head_coach) VALUES (?, ?, ?)";
        try (Connection c = Database.connect(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, t.name());
            ps.setString(2, t.town());
            ps.setString(3, t.headCoach());
            ps.executeUpdate();
        }
    }

    public boolean updateCoach(int id, String coach) throws SQLException {
        String sql = "UPDATE teams SET head_coach = ? WHERE team_id = ?";
        try (Connection c = Database.connect(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, coach);
            ps.setInt(2, id);
            return ps.executeUpdate() > 0;
        }
    }

    public boolean delete(int id) throws SQLException {
        String sql = "DELETE FROM teams WHERE team_id = ?";
        try (Connection c = Database.connect(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, id);
            return ps.executeUpdate() > 0;   // fails with an FK error if the team has games
        }
    }
}
