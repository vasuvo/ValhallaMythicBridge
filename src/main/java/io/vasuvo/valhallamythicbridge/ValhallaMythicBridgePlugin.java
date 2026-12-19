package io.vasuvo.valhallamythicbridge;

import java.util.LinkedHashMap;
import java.util.Map;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.java.JavaPlugin;

public final class ValhallaMythicBridgePlugin extends JavaPlugin {

    @Override
    public void onEnable() {
        saveDefaultConfig();
        FileConfiguration config = getConfig();

        LevelPolicy policy;
        try {
            policy = new LevelPolicy(
                    config.getInt("level-offset", 0),
                    config.getInt("level-spread", 5),
                    config.getInt("min-level", 1));
        } catch (IllegalArgumentException e) {
            getLogger().severe("Bad config.yml: " + e.getMessage() + ". Disabling.");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }

        Plugin valhalla = getServer().getPluginManager().getPlugin("ValhallaMMO");
        ValhallaAreaLevel areaLevel;
        try {
            areaLevel = new ValhallaAreaLevel(valhalla.getClass().getClassLoader());
        } catch (ReflectiveOperationException | RuntimeException e) {
            getLogger().severe("Could not find " + ValhallaAreaLevel.CLASS_NAME + "#" + ValhallaAreaLevel.METHOD_NAME
                    + "(Location, Player) in ValhallaMMO " + valhalla.getPluginMeta().getVersion()
                    + " (" + e + "). Was it renamed in an update? Disabling.");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }

        LevelTagger tagger = null;
        if (config.getBoolean("level-tags.enabled", true)) {
            ConfigurationSection colors = config.getConfigurationSection("level-tags.colors");
            Map<String, String> colorMap = new LinkedHashMap<>();
            if (colors != null) {
                for (String key : colors.getKeys(false)) colorMap.put(key, colors.getString(key, ""));
            }
            try {
                tagger = new LevelTagger(this, LevelTags.parse(config.getString("level-tags.format", "{color}Lv.{level}"), colorMap));
                tagger.registerValhallaListener(valhalla.getClass().getClassLoader());
                getServer().getPluginManager().registerEvents(tagger, this);
            } catch (IllegalArgumentException e) {
                getLogger().severe("Bad config.yml: " + e.getMessage() + ". Level tags are off.");
                tagger = null;
            } catch (ReflectiveOperationException | RuntimeException e) {
                getLogger().severe("Could not hook " + LevelTagger.VALHALLA_EVENT + " in ValhallaMMO "
                        + valhalla.getPluginMeta().getVersion() + " (" + e + "). Was it renamed in an update? Level tags are off.");
                tagger = null;
            }
        }

        NetherLevels nether = null;
        int netherBase = config.getInt("nether.base-level", 20);
        int netherBonus = config.getInt("nether.level-bonus", 8);
        boolean structureMobs = config.getBoolean("nether.level-structure-mobs", true);
        try {
            nether = new NetherLevels(this, areaLevel, netherBase, netherBonus, valhalla.getClass().getClassLoader());
            nether.register(structureMobs);
        } catch (ReflectiveOperationException | RuntimeException e) {
            getLogger().severe("Could not hook " + NetherLevels.MANAGER + " and " + NetherLevels.STATS + " in ValhallaMMO "
                    + valhalla.getPluginMeta().getVersion() + " (" + e + "). Was something renamed in an update? Nether levels are off.");
            nether = null;
        }

        ValhallaMobLevel valhallaLevel = null;
        try {
            valhallaLevel = new ValhallaMobLevel(valhalla.getClass().getClassLoader());
        } catch (ReflectiveOperationException | RuntimeException e) {
            getLogger().severe("Could not hook " + NetherLevels.MANAGER + "#setLevel in ValhallaMMO " + valhalla.getPluginMeta().getVersion()
                    + " (" + e + "). Was it renamed in an update? MythicMobs mobs get only a MythicMobs level, without ValhallaMMO's stats.");
        }

        getServer().getPluginManager().registerEvents(
                new MythicSpawnListener(this, areaLevel, policy, config.getInt("log-first-assignments", 5), tagger, nether, valhallaLevel), this);

        Plugin mythic = getServer().getPluginManager().getPlugin("MythicMobs");
        getLogger().info(String.format(
                "Levelling natural MythicMobs spawns to ValhallaMMO area level (offset %d, spread %d, min %d)%s. MythicMobs %s, ValhallaMMO %s.",
                policy.offset(), policy.spread(), policy.minLevel(), valhallaLevel != null ? " through ValhallaMMO, with its mob stats" : "",
                mythic.getPluginMeta().getVersion(), valhalla.getPluginMeta().getVersion()));
        if (nether != null) getLogger().info(String.format("Nether: area level at least %d, mobs get %+d levels; structure mobs there are %s.",
                netherBase, netherBonus, structureMobs ? "levelled when a player comes near" : "left alone"));
        if (tagger != null) getLogger().info("Level tags on: mobs carry valhallamythicbridge:level and :level_tag for LevelledMobs nametags.");
    }
}
