package fciac.model;

public record PlayerStat(int playerId, int gameId, int passYds, int rushYds,
                         int recYds, int touchdowns, int tackles) {}
