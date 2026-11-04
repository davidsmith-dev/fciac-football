package fciac.gui;

import java.sql.SQLException;

/** A screen that can refresh itself from the database (after an import, for example). */
interface Reloadable {
    void reload() throws SQLException;
}
