# ValhallaMythicBridge

A small Paper plugin that gives naturally spawned [MythicMobs](https://mythiccraft.io) mobs the
same difficulty level [ValhallaMMO](https://github.com/Athlaeos/ValhallaMMO) gives vanilla mobs.

ValhallaMMO ships a MythicMobs hook meant to do this, but with MythicMobs 5.12.0 and later it never
fires for random spawns, so every MythicMobs mob stays at Lv.1. This plugin does the hook's job.

## Why the built-in hook doesn't work

- ValhallaMMO checks `event.getSpawnReason().equals(SpawnReason.NATURAL)`. In MythicMobs 5.11+,
  `SpawnReason` is a class without `equals()`. From 5.12.0, random spawns create a new instance per
  spawn, so the check never matches. The fix is to compare `getSpawnReason().getBukkitReason()`.
- The hook then calls `MythicMobSpawnEvent.setMobLevel()`. MythicMobs 5.14 ignores that value, because
  it applies its own level right after the event. So this plugin sets the level on the `ActiveMob` one
  tick later. That also re-applies the mob's level scaling (health and damage).
- ValhallaMMO's own spawn levelling skips any mob with a custom name, which every MythicMobs mob has.

## What it does

On every `MythicMobSpawnEvent` whose Bukkit spawn reason is `NATURAL`, and whose mob isn't in the
`Animals` faction (the same rules as ValhallaMMO's hook):

1. It reads ValhallaMMO's area difficulty level at the spawn spot, one tick later on the main thread.
   That's the level computed from nearby Survival and Creative players' Power (`regional_player_level` in
   ValhallaMMO's `mob_stats.yml`).
2. It rounds the level, adds `level-offset` and a random `±level-spread`, and keeps it at
   `min-level` or above.
3. It calls `ActiveMob.setLevel(level)`, then (since 1.3.0) ValhallaMMO's `MonsterScalingManager.setLevel`, and fills the
   mob's health up.

## Same stats as vanilla mobs (1.3.0)

The level is also set through ValhallaMMO, so a MythicMobs mob gets the `mob_stats.yml` stats of its entity type at that
level: health and damage multipliers, armor, armor penetration, crits, resistances, XP and loot bonus. ValhallaMMO gives
those to MythicMobs mobs only in the ATDisc build (its C81); the author's build gives them only their `VAL-` stats.

MythicMobs' own `MobLeveling.ScalingEquations` in `config/config-mobs.yml` must then be flat (`Health: V`, `Damage: V`), or
health and damage scale twice. The MythicMobs level is still set, for nametags and skills.

If `setLevel` can't be found in ValhallaMMO, the bridge logs it and only sets the MythicMobs level, as before 1.3.0.

## Level tags for LevelledMobs nametags (1.1.0)

On ATDisc, ValhallaMMO sets mob levels and stats, and LevelledMobs only draws the nametags. LevelledMobs
can only show its own level, which doesn't match. Its `externalplugins.yml` placeholders can read a
value stored on the mob, but **only string values**. ValhallaMMO stores its level as an integer
(`valhallammo:entity_level`). So the bridge writes every mob's real level as text:

| Key | Example | Meaning |
| :--- | :--- | :--- |
| `valhallamythicbridge:level` | `12` | The level |
| `valhallamythicbridge:level_tag` | `&#528CFFLv.12` | `level-tags.format`, coloured by `level-tags.colors` |

- **Vanilla monsters:** from ValhallaMMO's `EntityUpdateLevelEvent` (bound by reflection). It fires on
  natural spawns, when tamed wolves re-level, and for `/val spawn`. A level below 0 removes the tags.
- **MythicMobs mobs:** the MythicMobs level, one tick after spawn (after the bridge has levelled it).
  Summoned mobs are tagged with the level they were summoned at.
- **Mobs from before 1.1.0:** tagged when their chunk loads.

LevelledMobs setup (`plugins/LevelledMobs/externalplugins.yml`):

```yaml
valhalla-level:
  friendly-name: 'valhalla-level'
  plugin-name: 'ValhallaMythicBridge'
  key-name: 'level_tag'
  key-type: 'PDC'
  # Deliberately not 'string': LevelledMobs would then mark every tagged mob as a mob of an external
  # plugin, which changes how its rules treat them. The placeholder lookup always reads a string anyway.
  key-valuetype: 'byte'
  requirement: 'exists'
  placeholder-name: '%vmb-level-tag%'
```

Then use `%vmb-level-tag%` in a `nametag:` setting in `rules.yml`.

## Nether levels (1.2.0)

- The area level in the Nether is never below `nether.base-level`, so weak players don't find weak mobs there. With the defaults the
  weakest mobs are level 20: base 20, up to 5 less by chance, plus the bonus.
- Vanilla mobs and natural MythicMobs spawns in the Nether get `nether.level-bonus` levels on top of the normal level.
- ValhallaMMO gives no level to mobs that were placed with a structure or summoned by a datapack or command. In the Nether they get one
  once a Survival or Creative player is within 64 blocks, based on the players there at that moment, and keep it. They stay at the share of
  health they had. Skipped: mobs with a custom name, custom MythicMobs mobs, and kinds ValhallaMMO doesn't level (animals).
- `/val spawn` gives exactly the level you ask for.

## Config (`plugins/ValhallaMythicBridge/config.yml`)

| Key | Default | Meaning |
| :--- | :--- | :--- |
| `level-offset` | `0` | Added to the area level |
| `level-spread` | `5` | Random ±N per mob, like ValhallaMMO's ±5 for vanilla mobs (default 0 before 1.3.0) |
| `min-level` | `1` | Floor |
| `log-first-assignments` | `5` | Log the first N level assignments after startup |
| `nether.base-level` | `20` | The lowest area level in the Nether; `0` = no minimum |
| `nether.level-bonus` | `8` | Levels added in the Nether (5 before 1.3.0) |
| `nether.level-structure-mobs` | `true` | Level structure and summoned mobs in the Nether |
| `level-tags.enabled` | `true` | Write the level tags above |
| `level-tags.format` | `{color}Lv.{level}` | Text of `level_tag` |
| `level-tags.colors` | 6 tiers + `default` | Colour per level range (`0-9`, `75+`, `7`); first match wins |

Changes need a restart.

## Requirements

Paper 26.3, MythicMobs 5.14 (free is fine), ValhallaMMO 1.10.x. ValhallaMMO is reached through
reflection (`MonsterScalingManager.getAreaDifficultyLevel(Location, Player)`) because it isn't
published to Maven. If an update renames that method, the plugin disables itself with a log line
saying so. Level tags also bind `me.athlaeos.valhallammo.event.EntityUpdateLevelEvent#getLevel()`; if
that is renamed, only the tags are turned off, with a log line. The same goes for the Nether levels and what `NetherLevels` binds.

## Build

```
./gradlew build      # runs tests, jar in build/libs/
./gradlew runServer  # local Paper 26.3 test server (add MythicMobs + ValhallaMMO to run/plugins)
```
