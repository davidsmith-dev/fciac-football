package fciac.service;

import fciac.model.Game;
import fciac.model.Team;
import java.util.*;

/** Elo-style rating with a margin-of-victory bonus and a home-field edge, plus optional manual boosts. */
public class RatingService {
    private static final double START = 1500, K = 20, HOME_EDGE = 40;

    /** Ratings after each week, for drawing a trend chart. series[teamId][i] matches labels[i]. */
    public record History(List<String> labels, Map<Integer, double[]> series) {}

    /** Replays every game in order; returns teams ranked best to worst (no manual boosts). */
    public List<TeamRating> rank(List<Team> teams, List<Game> gamesInOrder) {
        return rank(teams, gamesInOrder, Map.of());
    }

    /**
     * Same, then adds each team's manual boost (team id -> points) to its final rating.
     * The boost is added after the replay so it never changes how other teams are rated.
     */
    public List<TeamRating> rank(List<Team> teams, List<Game> gamesInOrder, Map<Integer, Integer> boosts) {
        Map<Integer, TeamRating> byId = start(teams);
        for (Game g : gamesInOrder) play(byId, g);
        for (TeamRating r : byId.values()) r.adjust(boosts.getOrDefault(r.getTeamId(), 0));

        List<TeamRating> ranked = new ArrayList<>(byId.values());
        sortDescending(ranked);
        return ranked;
    }

    /** Rating of every team at the start and after each week of games (boosts included in every point). */
    public History history(List<Team> teams, List<Game> gamesInOrder, Map<Integer, Integer> boosts) {
        Map<Integer, TeamRating> byId = start(teams);
        boolean manySeasons = gamesInOrder.stream().map(Game::season).distinct().count() > 1;

        List<String> labels = new ArrayList<>(List.of("Start"));
        Map<Integer, List<Double>> points = new HashMap<>();
        for (Team t : teams) points.put(t.id(), new ArrayList<>());
        snapshot(byId, boosts, points);

        for (int i = 0; i < gamesInOrder.size(); i++) {
            Game g = gamesInOrder.get(i);
            play(byId, g);
            Game next = i + 1 < gamesInOrder.size() ? gamesInOrder.get(i + 1) : null;
            boolean weekOver = next == null || next.season() != g.season() || next.week() != g.week();
            if (weekOver) {
                labels.add((manySeasons ? "'" + (g.season() % 100) + " " : "") + "W" + g.week());
                snapshot(byId, boosts, points);
            }
        }
        Map<Integer, double[]> series = new HashMap<>();
        points.forEach((id, list) -> series.put(id, list.stream().mapToDouble(Double::doubleValue).toArray()));
        return new History(labels, series);
    }

    private static Map<Integer, TeamRating> start(List<Team> teams) {
        Map<Integer, TeamRating> byId = new HashMap<>();
        for (Team t : teams) byId.put(t.id(), new TeamRating(t.id(), t.name(), START));
        return byId;
    }

    private static void snapshot(Map<Integer, TeamRating> byId, Map<Integer, Integer> boosts,
                                 Map<Integer, List<Double>> points) {
        for (TeamRating r : byId.values()) {
            points.get(r.getTeamId()).add(r.getRating() + boosts.getOrDefault(r.getTeamId(), 0));
        }
    }

    /** Applies one game's result to both teams. */
    private static void play(Map<Integer, TeamRating> byId, Game g) {
        TeamRating home = byId.get(g.homeId());
        TeamRating away = byId.get(g.awayId());

        double expectedHome = winProbability(home.getRating() + HOME_EDGE, away.getRating());
        double actualHome = g.homeScore() > g.awayScore() ? 1.0
                          : g.homeScore() < g.awayScore() ? 0.0 : 0.5;

        int margin = Math.abs(g.homeScore() - g.awayScore());
        double marginBoost = 1 + Math.log(Math.max(margin, 1));   // blowouts count more, diminishing returns

        double delta = K * marginBoost * (actualHome - expectedHome);
        home.adjust(delta);
        away.adjust(-delta);
    }

    /** Standard Elo: probability that A beats B. */
    public static double winProbability(double ratingA, double ratingB) {
        return 1.0 / (1.0 + Math.pow(10, (ratingB - ratingA) / 400.0));
    }

    public static double homeWinProbability(TeamRating home, TeamRating away) {
        return winProbability(home.getRating() + HOME_EDGE, away.getRating());
    }

    /** Custom insertion sort (instead of Collections.sort), highest score first. */
    public static <T extends Rankable> void sortDescending(List<T> list) {
        for (int i = 1; i < list.size(); i++) {
            T key = list.get(i);
            int j = i - 1;
            while (j >= 0 && list.get(j).getScore() < key.getScore()) {
                list.set(j + 1, list.get(j));
                j--;
            }
            list.set(j + 1, key);
        }
    }
}
