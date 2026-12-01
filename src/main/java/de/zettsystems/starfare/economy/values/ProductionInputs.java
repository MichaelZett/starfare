package de.zettsystems.starfare.economy.values;

import de.zettsystems.starfare.game.values.RelocationAdjustment;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;

/**
 * One map view's short-lived production input: the value being dragged, the focused control and the
 * latest save feedback. Every completed input is saved at once, so nothing here outlives a server
 * update except the view state.
 */
public final class ProductionInputs {
    private final Map<Integer, Input> inputs = new HashMap<>();
    private String game = "";

    public void reconcile(String gameId, int turn, Map<Integer, IndustryView> allowed) {
        if (!game.equals(gameId)) { inputs.clear(); game = gameId; }
        inputs.keySet().retainAll(allowed.keySet());
        allowed.forEach((id, industry) -> {
            Input existing = inputs.get(id);
            if (existing != null) { existing.observe(turn, industry); }
        });
    }

    public Input forSystem(int system, int turn, IndustryView industry) {
        return inputs.computeIfAbsent(system, _ -> new Input(turn, industry));
    }

    /** Save feedback: confirmation including shortened relocations, or a rejected change. */
    public enum Status { NONE, SAVED, NOT_SAVED }

    public static final class Input {
        private AllocationSplit savedSplit;
        private ExpansionPolicy saved;
        private ExpansionPolicy policy;
        private IndustryView industry;
        private int turn;
        private @Nullable Integer focus;
        private Status status = Status.NONE;
        private List<RelocationAdjustment> relocations = List.of();

        private Input(int turn, IndustryView industry) {
            this.turn = turn; this.industry = industry;
            savedSplit = AllocationSplit.saved(industry);
            saved = industry.policy(); policy = saved;
        }
        /** The split the current policy gives at the current capacity. */
        public AllocationSplit allocation() {
            int points = policy.points(industry.capacity(), industry.empireShare());
            return new AllocationSplit(industry.capacity() - points, points);
        }
        /** The split the server holds; a commit is only accepted on top of it. */
        public AllocationSplit saved() { return savedSplit; }
        public ExpansionPolicy policy() { return policy; }
        public IndustryView industry() { return industry; }
        public int turn() { return turn; }
        public boolean changed() { return !policy.equals(saved); }
        public @Nullable Integer focus() { return focus; }
        public void focus(@Nullable Integer control) { focus = control; }
        public Status status() { return status; }
        public List<RelocationAdjustment> relocations() { return relocations; }
        /** An own share in percent; the system no longer follows the empire. */
        public void share(int percent) {
            policy = new ExpansionPolicy(Math.clamp(percent, 0, ExpansionPolicy.MAX_SHARE), policy.target());
            status = Status.NONE;
        }
        /** Back to the empire's share, or an own share that starts at the empire's. */
        public void followEmpire(boolean follow) {
            policy = new ExpansionPolicy(follow ? null : industry.empireShare(), policy.target());
            status = Status.NONE;
        }
        /** Expand only up to this capacity; null expands without end. */
        public void target(@Nullable Integer capacity) {
            policy = policy.withTarget(capacity == null ? null : Math.clamp(capacity, 2, EconomyRules.MAX_CAPACITY));
            status = Status.NONE;
        }
        /** The server accepted the current policy; it is the expected base of the next save. */
        public void accepted(List<RelocationAdjustment> shortened) {
            saved = policy; savedSplit = allocation(); status = Status.SAVED; relocations = List.copyOf(shortened);
        }
        /** The server refused: show the stored plan again, never the refused wish. */
        public void rejected() { policy = saved; status = Status.NOT_SAVED; relocations = List.of(); }
        /** A server update always wins; a new round also clears the previous feedback. */
        public void observe(int currentTurn, IndustryView current) {
            if (currentTurn != turn) { status = Status.NONE; relocations = List.of(); focus = null; }
            turn = currentTurn; industry = current;
            savedSplit = AllocationSplit.saved(current); saved = current.policy(); policy = saved;
        }
    }
}
