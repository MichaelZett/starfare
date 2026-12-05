package de.zettsystems.starfare.simulation;

import java.util.List;

record MatchResult(Scenario scenario, List<Strategy> strategies, String experiment, String outcome,
                   int winner, List<RoundMetric> metrics, List<String> orders, String digest, List<Integer> winners, Integer allianceId,
                   List<SeatActivity> activity) {
    MatchResult(Scenario scenario, List<Strategy> strategies, String experiment, String outcome,
                int winner, List<RoundMetric> metrics, List<String> orders, String digest) {
        this(scenario, strategies, experiment, outcome, winner, metrics, orders, digest,
                winner == 0 ? List.of() : List.of(winner), null, List.of());
    }
    record RoundMetric(int round, int player, int systems, long ships, long capacity,
                       long produced, long lost, long invested) { }

    /**
     * How often one seat sent fleets, counted when it planned: attacks go to a system another empire held at that
     * moment, reference attacks to one of seat 1.
     *
     * @param activeRounds        rounds in which the seat held a system and could plan
     * @param firstReferenceAttack round of the first attack on seat 1, 0 without one
     * @param deepSpaceSends      sends through Deep Space
     * @param raids               attacks on the hinterland of another empire (behind the front it shows the seat)
     * @param raidHits            raids after whose arrival the seat held the target
     */
    record SeatActivity(int player, int activeRounds, int sends, int attacks, long attackShips, int referenceAttacks,
                        int firstReferenceAttack, int deepSpaceSends, int raids, int raidHits) {
        SeatActivity(int player) {
            this(player, 0, 0, 0, 0, 0, 0, 0, 0, 0);
        }

        SeatActivity withSend(int round, boolean attack, boolean onReference, int ships, boolean deepSpace) {
            return new SeatActivity(player, activeRounds, sends + 1, attacks + (attack ? 1 : 0),
                    attackShips + (attack ? ships : 0), referenceAttacks + (onReference ? 1 : 0),
                    firstReferenceAttack == 0 && onReference ? round : firstReferenceAttack,
                    deepSpaceSends + (deepSpace ? 1 : 0), raids, raidHits);
        }

        SeatActivity withRaids(int started) {
            return new SeatActivity(player, activeRounds, sends, attacks, attackShips, referenceAttacks, firstReferenceAttack,
                    deepSpaceSends, raids + started, raidHits);
        }

        SeatActivity withRaidHit() {
            return new SeatActivity(player, activeRounds, sends, attacks, attackShips, referenceAttacks, firstReferenceAttack,
                    deepSpaceSends, raids, raidHits + 1);
        }

        SeatActivity active() {
            return new SeatActivity(player, activeRounds + 1, sends, attacks, attackShips, referenceAttacks, firstReferenceAttack,
                    deepSpaceSends, raids, raidHits);
        }
    }

    MatchResult {
        strategies = List.copyOf(strategies);
        winners = List.copyOf(winners);
        metrics = List.copyOf(metrics);
        orders = List.copyOf(orders);
        activity = List.copyOf(activity);
    }
    int rounds() { return metrics.getLast().round(); }
}
