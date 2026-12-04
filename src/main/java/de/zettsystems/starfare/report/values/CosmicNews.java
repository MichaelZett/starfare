package de.zettsystems.starfare.report.values;

import java.util.List;

/** Kind of a SectorForces news item after Galactic Empire's "Hyperraum-Ticker". */
public enum CosmicNews {
    /** Every fleet in hyperspace arrives one round later. */
    STORM,
    /** Every fleet in hyperspace has its remaining travel time halved. */
    SPACETIME_QUAKE,
    /** An own fleet lost ships without a trace; {@code ships} lost, {@code remaining} still flying. */
    DISAPPEARANCE,
    /** A quake destroyed less than half of the garrison. */
    SPACEPORT_QUAKE_LIGHT,
    /** A quake destroyed at least half of the garrison. */
    SPACEPORT_QUAKE_HEAVY,
    /** The sun turned unstable and explodes when {@code round} is resolved. */
    SUN_UNSTABLE,
    /** The system is destroyed for good. */
    SUPERNOVA,
    /** The own garrison fled the supernova towards {@code targetName}. */
    REFUGEES,
    /** The neutral garrison fled the supernova as pirates towards {@code targetName}. */
    PIRATES_FLEE,
    /** An own fleet found its target destroyed and jumped to {@code targetName}. */
    PANIC_JUMP,
    /** Pirates took the own system; it is neutral now. */
    PIRATE_RAID_WON,
    /** The own system fought off pirates. */
    PIRATE_RAID_REPELLED,
    /** The game ends after {@code round}. */
    ROUND_LIMIT_NEAR,
    /** War fever: {@code ships} new ships at the own system, {@code remaining} there now. */
    WAR_FEVER,
    /** Volunteers: {@code ships} new ships at the own system, {@code remaining} there now. */
    VOLUNTEERS,
    /** Mercenaries: {@code ships} new ships at the own system, {@code remaining} there now. */
    MERCENARIES,
    /** New ore deposits: the own system produces {@code remaining} ships per round from now on, {@code ships} more. */
    ORE_DISCOVERY,
    /** Settlers: the own system produces {@code remaining} ships per round from now on, {@code ships} more. */
    SETTLERS,
    /** A new shipyard: the own system produces {@code remaining} ships per round from now on, {@code ships} more. */
    SHIPYARD,
    /** The neutral system defected to the own empire with its garrison of {@code ships}. */
    DEFECTORS,
    /** The neutral system voted to join the own empire with its garrison of {@code ships}. */
    REFERENDUM,
    /** Extended prosperity: the own system gained {@code ships} capacity points, {@code remaining} now. */
    CAPACITY_GAIN,
    /** Extended: the own system lost {@code ships} points of progress of its current level; capacity {@code remaining}. */
    INDUSTRIAL_ACCIDENT,
    /** Extended: the current level of the own system is finished at once; capacity {@code remaining} now. */
    TECHNOLOGY_BOOST,
    /** Extended: the system serves as no intermediate station up to and including {@code round}. */
    STATION_OUTAGE,
    /** Extended: the own fleet {@code fleetNo} skipped its remaining stations and reaches the system in {@code round}. */
    WORMHOLE;

    /** Kinds that bring the receiver ships, production or a system; one is drawn per event as its reason. */
    public static final List<CosmicNews> REINFORCEMENT_REASONS = List.of(WAR_FEVER, VOLUNTEERS, MERCENARIES);
    public static final List<CosmicNews> PROSPERITY_REASONS = List.of(ORE_DISCOVERY, SETTLERS, SHIPYARD);
    public static final List<CosmicNews> DEFECTION_REASONS = List.of(DEFECTORS, REFERENDUM);
}
