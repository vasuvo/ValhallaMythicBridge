package io.vasuvo.valhallamythicbridge;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.OptionalInt;
import java.util.Set;
import java.util.function.IntUnaryOperator;
import org.junit.jupiter.api.Test;

class LevelPolicyTest {

    private static final IntUnaryOperator NO_RANDOM = bound -> { throw new AssertionError("random used"); };
    private static final LevelPolicy DEFAULTS = new LevelPolicy(0, 0, 1);

    @Test
    void onlyNaturalNonAnimalSpawnsAreLevelled() {
        assertTrue(DEFAULTS.appliesTo(true, null));
        assertTrue(DEFAULTS.appliesTo(true, "Undead"));
        assertFalse(DEFAULTS.appliesTo(false, null));
        assertFalse(DEFAULTS.appliesTo(true, "Animals"));
        assertFalse(DEFAULTS.appliesTo(true, "animals"));
    }

    @Test
    void areaLevelIsRoundedAndUsedAsIs() {
        // Power 19 player alone: ValhallaMMO's default regional formula gives 19 * 1.2 = 22.8.
        assertEquals(OptionalInt.of(23), DEFAULTS.levelFor(22.8, NO_RANDOM));
        assertEquals(OptionalInt.of(24), DEFAULTS.levelFor(24.0, NO_RANDOM));
    }

    @Test
    void neverBelowMinLevel() {
        assertEquals(OptionalInt.of(1), DEFAULTS.levelFor(0.0, NO_RANDOM));
        assertEquals(OptionalInt.of(1), new LevelPolicy(-10, 0, 1).levelFor(5.0, NO_RANDOM));
        assertEquals(OptionalInt.of(3), new LevelPolicy(0, 0, 3).levelFor(0.0, NO_RANDOM));
    }

    @Test
    void offsetIsAdded() {
        assertEquals(OptionalInt.of(15), new LevelPolicy(5, 0, 1).levelFor(10.0, NO_RANDOM));
    }

    @Test
    void spreadCoversTheFullRangeAndNothingElse() {
        LevelPolicy policy = new LevelPolicy(0, 2, 1);
        Set<Integer> seen = new HashSet<>();
        for (int roll = 0; roll < 5; roll++) {
            int fixed = roll;
            seen.add(policy.levelFor(20.0, bound -> {
                assertEquals(5, bound);
                return fixed;
            }).getAsInt());
        }
        assertEquals(Set.of(18, 19, 20, 21, 22), seen);
    }

    @Test
    void nonFiniteAreaLevelIsSkipped() {
        // ValhallaMMO divides by the nearby player count, which can be 0 (0/0 = NaN).
        assertTrue(DEFAULTS.levelFor(Double.NaN, NO_RANDOM).isEmpty());
        assertTrue(DEFAULTS.levelFor(Double.POSITIVE_INFINITY, NO_RANDOM).isEmpty());
    }

    @Test
    void netherAreaLevelHasAMinimum() {
        assertEquals(25.0, LevelPolicy.netherArea(3.6, 20, 5));
        assertEquals(25.0, LevelPolicy.netherArea(20.0, 20, 5));
        assertEquals(41.0, LevelPolicy.netherArea(36.0, 20, 5));
        assertEquals(25.0, LevelPolicy.netherArea(Double.NaN, 20, 5));
        assertEquals(3.6, LevelPolicy.netherArea(3.6, 0, 0));
    }

    @Test
    void netherLevelKeepsTheRandomPart() {
        // Area 12 with -5 and +5 rolled: 7 and 17. The area counts as 20, so 15 and 25, plus the bonus.
        assertEquals(20, LevelPolicy.netherLevel(7, 12.0, 20, 5));
        assertEquals(30, LevelPolicy.netherLevel(17, 12.0, 20, 5));
        assertEquals(37, LevelPolicy.netherLevel(32, 30.0, 20, 5)); // area above the minimum: only the bonus
        assertEquals(25, LevelPolicy.netherLevel(0, Double.NaN, 20, 5));
        assertEquals(27, LevelPolicy.netherLevel(6, 3.6, 20, 5)); // 3.6 counts as 4 in ValhallaMMO
    }

    @Test
    void negativeSpreadIsRejected() {
        assertThrows(IllegalArgumentException.class, () -> new LevelPolicy(0, -1, 1));
    }
}
