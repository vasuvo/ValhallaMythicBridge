package io.vasuvo.valhallamythicbridge;

import com.destroystokyo.paper.event.entity.EntityAddToWorldEvent;
import io.lumine.mythic.bukkit.MythicBukkit;
import io.lumine.mythic.core.mobs.ActiveMob;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.Set;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityEvent;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;

/**
 * Raises the level of Nether mobs, and levels the ones ValhallaMMO leaves out. The area level there is never below a
 * base level, so weak players don't find weak mobs, and every mob gets a bonus on top.
 *
 * <p>ValhallaMMO gives a mob its level while it spawns, from the Power of players nearby. Mobs that were placed
 * with a structure or summoned by a datapack never get one, so they count as level 0: 30% less
 * damage and no extra health or armor. There may be no player around when a structure generates, so these wait for one here.
 */
final class NetherLevels implements Listener {

    static final String MANAGER = ValhallaAreaLevel.CLASS_NAME;
    static final String STATS = "me.athlaeos.valhallammo.playerstats.AccumulativeStatManager";

    /** Well inside the 128 blocks in which ValhallaMMO counts players for the area level. */
    private static final double RANGE = 64;
    private static final NamespacedKey LEVEL = new NamespacedKey("valhallammo", "entity_level");

    private final Plugin plugin;
    private final ValhallaAreaLevel areaLevel;
    private final int base;
    private final int bonus;
    private final MethodHandle newLevel;
    private final MethodHandle setLevel;
    private final MethodHandle uncache;
    private final MethodHandle eventLevel;
    private final MethodHandle setEventLevel;
    private final Class<? extends Event> eventClass;
    private final Set<Mob> waiting = new LinkedHashSet<>();

    /** @throws ReflectiveOperationException if a ValhallaMMO update renamed something used here */
    NetherLevels(Plugin plugin, ValhallaAreaLevel areaLevel, int base, int bonus, ClassLoader valhalla)
            throws ReflectiveOperationException {
        this.plugin = plugin;
        this.areaLevel = areaLevel;
        this.base = base;
        this.bonus = bonus;
        MethodHandles.Lookup lookup = MethodHandles.publicLookup();
        Class<?> manager = Class.forName(MANAGER, true, valhalla);
        newLevel = lookup.findStatic(manager, "getNewLevel", MethodType.methodType(int.class, LivingEntity.class));
        setLevel = lookup.findStatic(manager, "setLevel", MethodType.methodType(void.class, LivingEntity.class, int.class));
        uncache = lookup.findStatic(Class.forName(STATS, true, valhalla), "uncache", MethodType.methodType(void.class, Entity.class));
        eventClass = Class.forName(LevelTagger.VALHALLA_EVENT, true, valhalla).asSubclass(Event.class);
        eventLevel = lookup.findVirtual(eventClass, "getLevel", MethodType.methodType(int.class))
                .asType(MethodType.methodType(int.class, Event.class));
        setEventLevel = lookup.findVirtual(eventClass, "setLevel", MethodType.methodType(void.class, int.class))
                .asType(MethodType.methodType(void.class, Event.class, int.class));
    }

    void register(boolean levelStructureMobs) {
        // Before LevelTagger (MONITOR), so the nametag shows the raised level.
        plugin.getServer().getPluginManager().registerEvent(eventClass, this, EventPriority.HIGH, (listener, event) -> {
            if (!eventClass.isInstance(event)) return;
            // Only while the mob is spawning: /val spawn and our own call below set the level they mean.
            if (((EntityEvent) event).getEntity() instanceof Mob mob && !mob.isInWorld()) {
                call(() -> { // braces: invokeExact must be a statement to count as returning nothing
                    setEventLevel.invokeExact(event, raise((int) eventLevel.invokeExact(event), mob.getLocation()));
                });
            }
        }, plugin, true);
        if (!levelStructureMobs) return;
        plugin.getServer().getPluginManager().registerEvents(this, plugin);
        plugin.getServer().getScheduler().runTaskTimer(plugin, this::levelNearPlayers, 20L, 20L);
    }

    /** The area level to use for a mob here; outside the Nether that is ValhallaMMO's own. */
    double areaAt(Location location) {
        double area = areaLevel.at(location);
        return isNether(location.getWorld()) ? LevelPolicy.netherArea(area, base, bonus) : area;
    }

    private int raise(int level, Location location) {
        if (level < 0 || !isNether(location.getWorld())) return level; // below 0 means no level
        return LevelPolicy.netherLevel(level, areaLevel.at(location), base, bonus);
    }

    private static boolean isNether(World world) {
        return world.getEnvironment() == World.Environment.NETHER;
    }

    /** Also fires when a chunk loads, which is when structure mobs first appear. */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onAddToWorld(EntityAddToWorldEvent event) {
        if (isNether(event.getWorld())
                && event.getEntity() instanceof Mob mob && needsLevel(mob)) waiting.add(mob);
    }

    /** ValhallaMMO leaves mobs with a custom name alone, because they tend to belong to a player or another plugin. */
    private static boolean needsLevel(Mob mob) {
        return mob.customName() == null && !mob.getPersistentDataContainer().has(LEVEL, PersistentDataType.INTEGER);
    }

    private void levelNearPlayers() {
        for (Iterator<Mob> it = waiting.iterator(); it.hasNext();) {
            Mob mob = it.next();
            if (mob.isValid() && needsLevel(mob) && !isCustomMythicMob(mob)) {
                if (!playerNear(mob)) continue;
                call(() -> level(mob));
            }
            it.remove(); // gone, or done; it comes back through the event if its chunk loads again
        }
    }

    /** Not one that MythicMobs only gives other stats: an entry named after a vanilla mob (VanillaMobs.yml) covers all of them. */
    private static boolean isCustomMythicMob(Mob mob) {
        ActiveMob mythic = MythicBukkit.inst().getMobManager().getMythicMobInstance(mob);
        return mythic != null && !mythic.getType().getInternalName().equalsIgnoreCase(mob.getType().name());
    }

    /** A Survival or Creative player, the same ones ValhallaMMO's area level counts (its C80). */
    private static boolean playerNear(Mob mob) {
        for (Player player : mob.getWorld().getPlayers()) {
            GameMode mode = player.getGameMode();
            if ((mode == GameMode.SURVIVAL || mode == GameMode.CREATIVE)
                    && player.getLocation().distanceSquared(mob.getLocation()) <= RANGE * RANGE) return true;
        }
        return false;
    }

    private void level(Mob mob) throws Throwable {
        int level = (int) newLevel.invokeExact((LivingEntity) mob);
        if (level < 0) return; // ValhallaMMO doesn't level this kind, such as animals
        double share = mob.getHealth() / maxHealth(mob);
        uncache.invokeExact((Entity) mob); // or its stats are still those of a mob without a level
        setLevel.invokeExact((LivingEntity) mob, raise(level, mob.getLocation()));
        mob.setHealth(Math.clamp(share * maxHealth(mob), 0, maxHealth(mob)));
    }

    private static double maxHealth(Mob mob) {
        return mob.getAttribute(Attribute.MAX_HEALTH).getValue();
    }

    private interface Call {
        void run() throws Throwable;
    }

    private static void call(Call call) {
        try {
            call.run();
        } catch (RuntimeException | Error e) {
            throw e;
        } catch (Throwable t) {
            throw new IllegalStateException("Calling ValhallaMMO failed", t);
        }
    }
}
