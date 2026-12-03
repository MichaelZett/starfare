-- The replay frames of a running game were 95 % of game_sessions.state_json and grew with every round, and every
-- save wrote all of them again (platform measurement 02.12.2026: 623,000 characters after 36 rounds). From 0.5.3 on
-- one row per round holds them, and a save writes only new or changed frames. Snapshots written before keep their
-- embedded frames until the game's next save moves them here; reading merges both, so no data is moved here.
-- Archives (game_archives) keep their frames in the snapshot: they are written once and read for the review.
CREATE TABLE game_replay_frames
(
    game_id    VARCHAR(36) NOT NULL,
    turn       INTEGER     NOT NULL,
    frame_json TEXT        NOT NULL,
    CONSTRAINT pk_game_replay_frames PRIMARY KEY (game_id, turn),
    CONSTRAINT fk_game_replay_frames_session FOREIGN KEY (game_id) REFERENCES game_sessions (id) ON DELETE CASCADE
);
