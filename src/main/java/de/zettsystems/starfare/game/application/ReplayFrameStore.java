package de.zettsystems.starfare.game.application;

import de.zettsystems.starfare.game.values.GameId;
import de.zettsystems.starfare.game.values.ReplayFrame;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

/**
 * The replay frames of running games, one row per round in {@code game_replay_frames} (V2_18), outside the snapshot
 * in {@code game_sessions}: a save writes only the frames that are new or changed, not all rounds again. Reading is
 * tolerant like the snapshot's: an unreadable frame costs only that round of the replay. Writing joins the save's
 * transaction and opens its own otherwise, because the connections do not commit by themselves.
 */
@Repository
class ReplayFrameStore {
    private static final Logger LOG = LoggerFactory.getLogger(ReplayFrameStore.class);
    private static final String UPSERT = "insert into game_replay_frames (game_id, turn, frame_json) values (?, ?, ?)"
            + " on conflict (game_id, turn) do update set frame_json = excluded.frame_json";
    private final JdbcTemplate jdbc;
    private final ObjectMapper objectMapper;

    ReplayFrameStore(JdbcTemplate jdbc, ObjectMapper objectMapper) {
        this.jdbc = jdbc;
        this.objectMapper = objectMapper;
    }

    /** The stored frames of a game by round; empty for a game whose frames are still in its snapshot. */
    @Transactional(readOnly = true)
    public Map<Integer, ReplayFrame> load(GameId game) {
        Map<Integer, ReplayFrame> frames = new TreeMap<>();
        jdbc.query("select turn, frame_json from game_replay_frames where game_id = ?", row -> {
            int turn = row.getInt(1);
            try {
                frames.put(turn, objectMapper.readValue(row.getString(2), ReplayFrame.class));
            } catch (JacksonException | IllegalArgumentException e) {
                LOG.error("Skipping replay frame {} of game {}: it could not be read", turn, game.value(), e);
            }
        }, game.value());
        return frames;
    }

    /** Writes these frames, replacing stored ones of the same rounds. */
    @Transactional
    public void write(GameId game, Map<Integer, ReplayFrame> frames) {
        if (frames.isEmpty()) { return; }
        List<Object[]> rows = new ArrayList<>(frames.size());
        frames.forEach((turn, frame) -> rows.add(new Object[] {game.value(), turn, objectMapper.writeValueAsString(frame)}));
        jdbc.batchUpdate(UPSERT, rows);
    }

    /** Removes the frames of these rounds, after a game was set back. */
    @Transactional
    public void delete(GameId game, Collection<Integer> turns) {
        if (turns.isEmpty()) { return; }
        List<Object[]> rows = turns.stream().map(turn -> new Object[] {game.value(), turn}).toList();
        jdbc.batchUpdate("delete from game_replay_frames where game_id = ? and turn = ?", rows);
    }
}
