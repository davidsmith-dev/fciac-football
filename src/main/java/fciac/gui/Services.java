package fciac.gui;

import fciac.dao.*;
import fciac.service.RatingService;
import fciac.service.TeamRating;

import java.sql.SQLException;
import java.util.List;
import java.util.Map;

/** The data-access objects every screen uses. */
final class Services {
    final TeamDAO teams = new TeamDAO();
    final PlayerDAO players = new PlayerDAO();
    final GameDAO games = new GameDAO();
    final StatDAO stats = new StatDAO();
    final AdjustmentDAO adjustments = new AdjustmentDAO();
    final RatingService ratings = new RatingService();

    /** Teams ranked best to worst, with or without the manual boosts. */
    List<TeamRating> ranked(boolean withBoosts) throws SQLException {
        Map<Integer, Integer> boosts = withBoosts ? adjustments.all() : Map.of();
        return ratings.rank(teams.findAll(), games.findAllChronological(), boosts);
    }
}
