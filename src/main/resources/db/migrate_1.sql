-- Version 1: manual power boosts. A team's boost (in rating points) is added on top of the
-- rating computed from its games. It is shown in the app and can be changed on the Rankings tab.
CREATE TABLE IF NOT EXISTS rating_adjustments (
  team_id INTEGER PRIMARY KEY REFERENCES teams(team_id) ON DELETE CASCADE,
  points  INTEGER NOT NULL CHECK (points BETWEEN -500 AND 500)
);

-- Starting boost for Brien McMahon (the app's own team).
INSERT OR IGNORE INTO rating_adjustments (team_id, points)
SELECT team_id, 150 FROM teams WHERE name = 'Brien McMahon';
