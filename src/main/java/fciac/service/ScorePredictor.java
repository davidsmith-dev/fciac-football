package fciac.service;

/**
 * Predicts a final score. Each team's expected points = average of its own
 * offense and the opponent's defense, plus a small home-field bump.
 *
 * The win probability comes from the Elo ratings, and the two can disagree. To keep the
 * answer consistent, the ratings decide the winner: if the score averages are tied or
 * point the other way, the score is shifted so the favorite wins narrowly, keeping the
 * same total number of points. (Football has no ties.)
 */
public class ScorePredictor {
    private static final double HOME_POINTS = 2.0;

    /** home/away = {avgPointsFor, avgPointsAgainst}; returns {homeScore, awayScore}. */
    public static int[] predict(double[] home, double[] away, double homeWinProb) {
        double homePts = (home[0] + away[1]) / 2 + HOME_POINTS / 2;
        double awayPts = (away[0] + home[1]) / 2 - HOME_POINTS / 2;
        int h = (int) Math.round(homePts);
        int a = (int) Math.round(awayPts);

        boolean homeFavored = homeWinProb >= 0.5;
        boolean homeAhead = h > a;
        if (h == a || homeAhead != homeFavored) {
            int total = h + a;
            int loser = total % 2 == 1 ? (total - 1) / 2 : Math.max(0, total / 2 - 1);
            int winner = Math.max(total - loser, loser + 1);
            h = homeFavored ? winner : loser;
            a = homeFavored ? loser : winner;
        }
        return new int[] { h, a };
    }
}
