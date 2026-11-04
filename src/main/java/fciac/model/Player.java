package fciac.model;

public record Player(int id, int teamId, String firstName, String lastName,
                     int jersey, String position, int gradYear, String teamName) {}
