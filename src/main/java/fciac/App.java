package fciac;

import fciac.db.Database;
import fciac.ui.Menu;

public class App {
    public static void main(String[] args) {
        Database.init();
        new Menu().run();
    }
}
