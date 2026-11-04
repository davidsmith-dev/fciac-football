package fciac.model;

public record Game(int id, int season, int week, int homeId, int awayId,
                   int homeScore, int awayScore, String homeName, String awayName) {}
