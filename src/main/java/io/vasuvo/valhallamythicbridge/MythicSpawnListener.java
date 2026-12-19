package io.vasuvo.valhallamythicbridge;

import io.lumine.mythic.api.mobs.entities.SpawnReason;
import io.lumine.mythic.bukkit.events.MythicMobSpawnEvent;
import io.lumine.mythic.core.mobs.ActiveMob;
import java.util.OptionalInt;
import java.util.concurrent.ThreadLocalRandom;
import java.util.logging.Logger;
import org.bukkit.Location;
import org.bukkit.entity.LivingEntity;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.plugin.Plugin;

/**
 * Levels naturally spawned MythicMobs mobs to ValhallaMMO's area difficulty.
 *
 * <p>Two MythicMobs 5.14 details shape this:
 * <ul>
 *   <li>{@link SpawnReason} is a class without {@code equals()}, and random spawns create a fresh
 *       instance, so the reason is compared through {@link SpawnReason#getBukkitReason()}.</li>
 *   <li>{@link MythicMobSpawnEvent#setMobLevel} is ignored: MythicMobs applies its own level right
 *       after the event. So the level is set one tick later.</li>
 * </ul>
 *
 * <p>Since 1.3.0 the level goes through ValhallaMMO ({@link ValhallaMobLevel}), so the mob gets the same
 * {@code mob_stats.yml} stats as a vanilla mob of its level. Without that hook it falls back to the MythicMobs level only.
 */
final class MythicSpawnListener implements Listener {

    private final Plugin plugin;
    private final ValhallaAreaLevel areaLevel;
    private final LevelPolicy policy;
    private final NetherLevels nether; // null when Nether levels are off
    private final Logger log;
    private final ValhallaMobLevel valhallaLevel; // null: MythicMobs level only
    private final LevelTagger tagger; // null when level-tags are off
    private int assignmentsLeftToLog;
    private boolean lookupFailureLogged;

    MythicSpawnListener(Plugin plugin, ValhallaAreaLevel areaLevel, LevelPolicy policy, int logFirst, LevelTagger tagger,
                        NetherLevels nether, ValhallaMobLevel valhallaLevel) {
        this.plugin = plugin;
        this.valhallaLevel = valhallaLevel;
        this.tagger = tagger;
        this.areaLevel = areaLevel;
        this.policy = policy;
        this.nether = nether;
        this.log = plugin.getLogger();
        this.assignmentsLeftToLog = Math.max(0, logFirst);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onMythicMobSpawn(MythicMobSpawnEvent event) {
        SpawnReason reason = event.getSpawnReason();
        boolean natural = reason != null && reason.getBukkitReason() == CreatureSpawnEvent.SpawnReason.NATURAL;
        boolean levelIt = policy.appliesTo(natural, event.getMobType().getFaction());
        if (!levelIt && tagger == null) return;

        ActiveMob mob = event.getMob();
        Location location = event.getLocation().clone();
        // Every MythicMobs mob gets a level tag, levelled here or not (summoned mobs keep their own level).
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            if (levelIt) apply(mob, location);
            if (tagger != null) tagger.tagMythic(mob);
        });
    }

    private void apply(ActiveMob mob, Location location) {
        if (mob.isDead()) return;
        double area;
        try {
            area = nether == null ? areaLevel.at(location) : nether.areaAt(location);
        } catch (RuntimeException e) {
            // Only the first failure is logged, so a broken ValhallaMMO formula can't flood the log.
            if (!lookupFailureLogged) {
                lookupFailureLogged = true;
                log.warning("ValhallaMMO area level lookup failed; mob keeps its MythicMobs level. Further failures not logged. " + e);
            }
            return;
        }
        OptionalInt level = policy.levelFor(area, bound -> ThreadLocalRandom.current().nextInt(bound));
        if (level.isEmpty()) return;

        // The MythicMobs level first: nametags and skills read it, and ValhallaMMO's hook copies its level only to mobs
        // that have a faction. Then ValhallaMMO's, which adds its stats on top and fills the health up.
        mob.setLevel(level.getAsInt());
        if (valhallaLevel != null && mob.getEntity().getBukkitEntity() instanceof LivingEntity living) {
            valhallaLevel.apply(living, level.getAsInt());
        }
        if (assignmentsLeftToLog > 0) {
            assignmentsLeftToLog--;
            log.info(String.format("%s at %s %d,%d,%d: area level %.1f -> Lv.%d%s",
                    mob.getType().getInternalName(), location.getWorld().getName(),
                    location.getBlockX(), location.getBlockY(), location.getBlockZ(), area, level.getAsInt(),
                    assignmentsLeftToLog == 0 ? " (further assignments not logged)" : ""));
        }
    }
}
