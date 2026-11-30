package de.zettsystems.starfare.game.application;

import de.zettsystems.starfare.game.domain.GameSessionEntity;
import org.jspecify.annotations.Nullable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

interface GameSessionRepository extends JpaRepository<GameSessionEntity, String> {
    List<GameSessionEntity> findAllByOrderByCreatedAtAsc();

    /** Nur die Kennungen — ohne die Snapshot-JSONs aller Partien zu laden. */
    @Query("select session.id from GameSessionEntity session order by session.createdAt asc")
    List<String> findAllIdsOrderByCreatedAt();

    /**
     * Writes a new snapshot and host into an existing row without reading it first; reading the large snapshot back
     * (once to find the row, once more to merge it) cost two selects per save (platform measurement 30.11.2026).
     *
     * @return 1 if the row exists, 0 if the game is new
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Transactional
    @Query("update versioned GameSessionEntity session set session.stateJson = :stateJson, "
            + "session.hostPlayerId = :hostPlayerId where session.id = :id")
    int replaceSnapshot(String id, String stateJson, @Nullable String hostPlayerId);
}
