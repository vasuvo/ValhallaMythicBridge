package io.vasuvo.valhallamythicbridge;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import org.bukkit.Location;
import org.bukkit.entity.Player;

/**
 * Reads ValhallaMMO's area difficulty level. ValhallaMMO isn't on any Maven repo, so this binds to
 * {@code MonsterScalingManager.getAreaDifficultyLevel(Location, Player)} by reflection once at startup.
 * If a ValhallaMMO update renames it, the constructor throws and the plugin disables itself with a clear log.
 */
public final class ValhallaAreaLevel {

    static final String CLASS_NAME = "me.athlaeos.valhallammo.entities.MonsterScalingManager";
    static final String METHOD_NAME = "getAreaDifficultyLevel";

    private final MethodHandle handle;

    public ValhallaAreaLevel(ClassLoader valhallaLoader) throws ReflectiveOperationException {
        Class<?> manager = Class.forName(CLASS_NAME, true, valhallaLoader);
        this.handle = MethodHandles.publicLookup().findStatic(manager, METHOD_NAME,
                MethodType.methodType(double.class, Location.class, Player.class));
    }

    /** The area level at a location. Must run on the main thread (ValhallaMMO looks up nearby players). */
    public double at(Location location) {
        try {
            return (double) handle.invokeExact(location, (Player) null);
        } catch (RuntimeException | Error e) {
            throw e;
        } catch (Throwable t) {
            throw new IllegalStateException("ValhallaMMO area level lookup failed", t);
        }
    }
}
