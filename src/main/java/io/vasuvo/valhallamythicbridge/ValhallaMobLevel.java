package io.vasuvo.valhallamythicbridge;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;

/**
 * Gives a mob its level through ValhallaMMO, the way ValhallaMMO levels vanilla mobs: the level is stored on the mob,
 * ValhallaMMO's {@code EntityUpdateLevelEvent} fires (its MythicMobs hook copies the level to the MythicMobs mob), and
 * the mob's ValhallaMMO stats from {@code mob_stats.yml} are applied. Those stats reach MythicMobs mobs only with our
 * ValhallaMMO build (its C81).
 */
final class ValhallaMobLevel {

    private final MethodHandle setLevel;
    private final MethodHandle uncache;

    /** @throws ReflectiveOperationException if a ValhallaMMO update renamed something used here */
    ValhallaMobLevel(ClassLoader valhalla) throws ReflectiveOperationException {
        MethodHandles.Lookup lookup = MethodHandles.publicLookup();
        Class<?> manager = Class.forName(NetherLevels.MANAGER, true, valhalla);
        setLevel = lookup.findStatic(manager, "setLevel", MethodType.methodType(void.class, LivingEntity.class, int.class));
        uncache = lookup.findStatic(Class.forName(NetherLevels.STATS, true, valhalla), "uncache",
                MethodType.methodType(void.class, Entity.class));
    }

    /** Sets the level and fills the mob's health up to its new maximum. Main thread only. */
    void apply(LivingEntity mob, int level) {
        try {
            uncache.invokeExact((Entity) mob); // or ValhallaMMO keeps the stats it cached before the mob had a level
            setLevel.invokeExact(mob, level);
        } catch (RuntimeException | Error e) {
            throw e;
        } catch (Throwable t) {
            throw new IllegalStateException("Calling ValhallaMMO failed", t);
        }
        AttributeInstance max = mob.getAttribute(Attribute.MAX_HEALTH);
        if (max != null) mob.setHealth(max.getValue());
    }
}
