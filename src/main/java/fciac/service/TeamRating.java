package fciac.service;

public class TeamRating implements Rankable {
    private final int teamId;
    private final String name;
    private double rating;

    public TeamRating(int teamId, String name, double rating) {
        this.teamId = teamId;
        this.name = name;
        this.rating = rating;
    }

    public int getTeamId()           { return teamId; }
    public double getRating()        { return rating; }
    public void adjust(double delta) { rating += delta; }

    @Override public String getName()  { return name; }
    @Override public double getScore() { return rating; }
}
