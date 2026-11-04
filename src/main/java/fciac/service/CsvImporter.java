package fciac.service;

import fciac.db.Database;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.*;
import java.util.List;

/** Loads games and players from CSV files. Each import is all-or-nothing (one transaction). */
public class CsvImporter {

    private static List<String> readLines(Path file) {
        try {
            return Files.readAllLines(file);
        } catch (IOException e) {
            throw new UncheckedIOException("Could not read " + file, e);
        }
    }

    /** CSV header: season,week,home_team,away_team,home_score,away_score */
    public int importGames(Path file) throws SQLException {
        List<String> lines = readLines(file);
        String sql = """
            INSERT INTO games (season, week, home_team_id, away_team_id, home_score, away_score)
            VALUES (?, ?, (SELECT team_id FROM teams WHERE name = ?),
                          (SELECT team_id FROM teams WHERE name = ?), ?, ?)""";
        int imported = 0;
        try (Connection c = Database.connect()) {
            c.setAutoCommit(false);
            try (PreparedStatement ps = c.prepareStatement(sql)) {
                for (int i = 1; i < lines.size(); i++) {
                    String line = lines.get(i).trim();
                    if (line.isEmpty()) continue;
                    String[] p = line.split(",");
                    if (p.length != 6) {
                        throw new IllegalArgumentException("Line " + (i + 1) + ": expected 6 columns");
                    }
                    try {
                        ps.setInt(1, Integer.parseInt(p[0].trim()));
                        ps.setInt(2, Integer.parseInt(p[1].trim()));
                        ps.setString(3, p[2].trim());
                        ps.setString(4, p[3].trim());
                        ps.setInt(5, Integer.parseInt(p[4].trim()));
                        ps.setInt(6, Integer.parseInt(p[5].trim()));
                        ps.executeUpdate();
                    } catch (SQLException | NumberFormatException e) {
                        throw new IllegalArgumentException("Line " + (i + 1) + ": " + e.getMessage(), e);
                    }
                    imported++;
                }
                c.commit();
            } catch (RuntimeException | SQLException e) {
                c.rollback();
                throw e;
            }
        }
        return imported;
    }

    /** CSV header: team,first_name,last_name,jersey,position,grad_year */
    public int importPlayers(Path file) throws SQLException {
        List<String> lines = readLines(file);
        String sql = """
            INSERT INTO players (team_id, first_name, last_name, jersey_number, position, grad_year)
            VALUES ((SELECT team_id FROM teams WHERE name = ?), ?, ?, ?, ?, ?)""";
        int imported = 0;
        try (Connection c = Database.connect()) {
            c.setAutoCommit(false);
            try (PreparedStatement ps = c.prepareStatement(sql)) {
                for (int i = 1; i < lines.size(); i++) {
                    String line = lines.get(i).trim();
                    if (line.isEmpty()) continue;
                    String[] p = line.split(",");
                    if (p.length != 6) {
                        throw new IllegalArgumentException("Line " + (i + 1) + ": expected 6 columns");
                    }
                    try {
                        ps.setString(1, p[0].trim());
                        ps.setString(2, p[1].trim());
                        ps.setString(3, p[2].trim());
                        ps.setInt(4, Integer.parseInt(p[3].trim()));
                        ps.setString(5, p[4].trim().toUpperCase());
                        ps.setInt(6, Integer.parseInt(p[5].trim()));
                        ps.executeUpdate();
                    } catch (SQLException | NumberFormatException e) {
                        throw new IllegalArgumentException("Line " + (i + 1) + ": " + e.getMessage(), e);
                    }
                    imported++;
                }
                c.commit();
            } catch (RuntimeException | SQLException e) {
                c.rollback();
                throw e;
            }
        }
        return imported;
    }
}
