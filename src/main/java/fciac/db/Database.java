package fciac.db;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.*;

public class Database {
    private static String path = System.getenv().getOrDefault("DB_PATH", "data/fciac.db");
    private static final String SEED = System.getenv().getOrDefault("SEED_FILE", "/db/seed.sql");

    /** Lets the desktop app keep its database in the user's home folder instead of the working directory. */
    public static void setPath(String newPath) { path = newPath; }

    public static String getPath() { return path; }

    public static boolean exists() { return Files.exists(Path.of(path)); }

    public static Connection connect() throws SQLException {
        Connection c = DriverManager.getConnection("jdbc:sqlite:" + path);
        try (Statement st = c.createStatement()) {
            st.execute("PRAGMA foreign_keys = ON");   // SQLite ignores FKs unless you ask
        }
        return c;
    }

    /** Builds the DB from schema.sql + the default seed file if the DB file doesn't exist yet. */
    public static void init() {
        if (!exists()) create(SEED);
        else migrate();
    }

    /**
     * Brings an existing database up to date. PRAGMA user_version remembers which upgrades have run,
     * so each one happens exactly once (and a boost you later change is never reset).
     */
    public static void migrate() {
        try (Connection c = connect()) {
            int version;
            try (Statement st = c.createStatement(); ResultSet rs = st.executeQuery("PRAGMA user_version")) {
                version = rs.next() ? rs.getInt(1) : 0;
            }
            if (version < 1) {
                runScript("/db/migrate_1.sql");
                try (Statement st = c.createStatement()) {
                    st.execute("PRAGMA user_version = 1");
                }
            }
        } catch (IOException | SQLException e) {
            throw new RuntimeException("Could not update the database", e);
        }
    }

    /** Creates a fresh database from schema.sql plus the given seed resource (e.g. "/db/teams.sql"). */
    public static void create(String seedResource) {
        try {
            Path file = Path.of(path).toAbsolutePath();
            if (file.getParent() != null) Files.createDirectories(file.getParent());
            runScript("/db/schema.sql");
            runScript(seedResource);
            migrate();
        } catch (IOException | SQLException e) {
            throw new RuntimeException("Could not set up the database", e);
        }
    }

    public static void deleteFile() {
        try {
            Files.deleteIfExists(Path.of(path));
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }

    public static void rebuild() {
        deleteFile();
        init();
    }

    /** Deletes the current database and builds a new one from the given seed resource. */
    public static void reset(String seedResource) {
        deleteFile();
        create(seedResource);
    }

    private static void runScript(String resource) throws IOException, SQLException {
        try (InputStream is = Database.class.getResourceAsStream(resource)) {
            if (is == null) throw new IOException("Missing resource: " + resource);
            String sql = new String(is.readAllBytes(), StandardCharsets.UTF_8)
                    .replaceAll("(?m)^\\s*--.*$", "");        // strip comment lines
            try (Connection c = connect(); Statement st = c.createStatement()) {
                for (String part : sql.split(";")) {
                    if (!part.isBlank()) st.execute(part);
                }
            }
        }
    }
}
