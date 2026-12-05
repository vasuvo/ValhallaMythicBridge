package io.vasuvo.valhallamythicbridge;

import java.util.OptionalInt;
import java.util.function.IntUnaryOperator;

/**
 * Decides which level a MythicMobs mob gets. Plain Java, so it is unit tested without a server.
 *
 * <p>Same eligibility rules as ValhallaMMO's own (broken) MythicMobs hook: only natural spawns, and
 * never mobs in the "Animals" faction.
 *
 * @param offset added to the rounded area level
 * @param spread each mob gets a random whole number in [-spread, spread] added
 * @param minLevel the result never goes below this
 */
public record LevelPolicy(int offset, int spread, int minLevel) {

    public static final String ANIMALS_FACTION = "Animals";

    public LevelPolicy {
        if (spread < 0) throw new IllegalArgumentException("level-spread must be 0 or more, got " + spread);
    }

    /** Whether a spawn is one the bridge levels. */
    public boolean appliesTo(boolean naturalSpawn, String faction) {
        return naturalSpawn && (faction == null || !faction.equalsIgnoreCase(ANIMALS_FACTION));
    }

    /**
     * The level for a mob, or empty if the area level isn't a usable number.
     *
     * @param areaLevel ValhallaMMO's area difficulty level at the spawn spot
     * @param randomBelow returns a random int in [0, bound) for the given bound
     */
    public OptionalInt levelFor(double areaLevel, IntUnaryOperator randomBelow) {
        // ValhallaMMO divides by the nearby player count; with nobody in survival nearby that is 0/0.
        if (!Double.isFinite(areaLevel)) return OptionalInt.empty();
        long level = Math.round(areaLevel) + offset;
        if (spread > 0) level += randomBelow.applyAsInt(2 * spread + 1) - spread;
        return OptionalInt.of((int) Math.max(minLevel, Math.min(Integer.MAX_VALUE, level)));
    }
}
