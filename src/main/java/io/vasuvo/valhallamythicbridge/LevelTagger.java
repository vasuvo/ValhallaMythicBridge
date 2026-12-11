package io.vasuvo.valhallamythicbridge;

import io.lumine.mythic.bukkit.MythicBukkit;
import io.lumine.mythic.core.mobs.ActiveMob;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityEvent;
import org.bukkit.event.world.EntitiesLoadEvent;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;

/**
 * Copies each mob's real level onto the mob as text, so LevelledMobs can show it in nametags.
 *
 * <p>LevelledMobs' {@code externalplugins.yml} placeholders can only read <em>string</em> data from a
 * mob, and ValhallaMMO stores its level as an integer ({@code valhallammo:entity_level}). So this writes
 * two strings under this plugin's namespace:
 * <ul>
 *   <li>{@code valhallamythicbridge:level}: the number, e.g. {@code 12}</li>
 *   <li>{@code valhallamythicbridge:level_tag}: the formatted tag from {@link LevelTags}, e.g. {@code &#528CFFLv.12}</li>
 * </ul>
 * Sources: ValhallaMMO's level for vanilla monsters (its {@code EntityUpdateLevelEvent}, bound by
 * reflection), the MythicMobs level for MythicMobs mobs (written last, so it wins), and a pass over
 * mobs in loaded chunks for mobs that spawned before this existed.
 */
final class LevelTagger implements Listener {

    static final String VALHALLA_EVENT = "me.athlaeos.valhallammo.event.EntityUpdateLevelEvent";

    private final Plugin plugin;
    private final LevelTags tags;
    private final NamespacedKey levelKey;
    private final NamespacedKey tagKey;
    private final NamespacedKey valhallaLevelKey = new NamespacedKey("valhallammo", "entity_level");

    LevelTagger(Plugin plugin, LevelTags tags) {
        this.plugin = plugin;
        this.tags = tags;
        this.levelKey = new NamespacedKey(plugin, "level");
        this.tagKey = new NamespacedKey(plugin, "level_tag");
    }

    /**
     * Listens to ValhallaMMO's level event. It fires every time ValhallaMMO gives a mob a level: natural
     * spawns, wolves levelling with their owner, and its spawn command.
     *
     * @throws ReflectiveOperationException if a ValhallaMMO update renamed the event or its getLevel()
     */
    void registerValhallaListener(ClassLoader valhallaLoader) throws ReflectiveOperationException {
        Class<? extends Event> eventClass = Class.forName(VALHALLA_EVENT, true, valhallaLoader).asSubclass(Event.class);
        MethodHandle getLevel = MethodHandles.publicLookup()
                .findVirtual(eventClass, "getLevel", MethodType.methodType(int.class))
                .asType(MethodType.methodType(int.class, Event.class));
        plugin.getServer().getPluginManager().registerEvent(eventClass, this, EventPriority.MONITOR, (listener, event) -> {
            if (!eventClass.isInstance(event)) return; // registerEvent also hands over subclasses' events
            if (!(((EntityEvent) event).getEntity() instanceof LivingEntity entity)) return;
            int level;
            try {
                level = (int) getLevel.invokeExact(event);
            } catch (Throwable t) {
                throw new IllegalStateException("Reading ValhallaMMO's level event failed", t);
            }
            write(entity, level);
        }, plugin, true);
    }

    /** Tags a MythicMobs mob with its MythicMobs level. Call after the bridge has set that level. */
    void tagMythic(ActiveMob mob) {
        if (mob.isDead()) return;
        if (mob.getEntity().getBukkitEntity() instanceof LivingEntity entity) {
            write(entity, (int) Math.floor(mob.getLevel()));
        }
    }

    /** Tags mobs from before this feature, which have a level but no tag yet. */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onEntitiesLoad(EntitiesLoadEvent event) {
        List<LivingEntity> untagged = new ArrayList<>();
        for (Entity entity : event.getEntities()) {
            if (entity instanceof LivingEntity living && !(entity instanceof Player)
                    && !living.getPersistentDataContainer().has(levelKey, PersistentDataType.STRING)) {
                untagged.add(living);
            }
        }
        if (untagged.isEmpty()) return;
        // One tick later, so MythicMobs has re-registered its mobs from this chunk.
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            for (LivingEntity entity : untagged) {
                if (!entity.isValid()) continue;
                Optional<ActiveMob> mythic = MythicBukkit.inst().getMobManager().getActiveMob(entity.getUniqueId());
                if (mythic.isPresent()) {
                    tagMythic(mythic.get());
                } else {
                    Integer level = entity.getPersistentDataContainer().get(valhallaLevelKey, PersistentDataType.INTEGER);
                    if (level != null) write(entity, level);
                }
            }
        });
    }

    private void write(LivingEntity entity, int level) {
        PersistentDataContainer pdc = entity.getPersistentDataContainer();
        if (level < 0) { // ValhallaMMO's "no level"
            pdc.remove(levelKey);
            pdc.remove(tagKey);
            return;
        }
        pdc.set(levelKey, PersistentDataType.STRING, Integer.toString(level));
        pdc.set(tagKey, PersistentDataType.STRING, tags.tagFor(level));
    }
}
