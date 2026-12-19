# What ValhallaMythicBridge changes in ValhallaMMO

ValhallaMythicBridge is our own plugin. It changes how ValhallaMMO behaves while the server runs; the author's jar stays
untouched. It also uses MythicMobs' public API.

Before updating ValhallaMMO, run `python tools/fork.py hooks ValhallaMythicBridge --jar <new jar>` in the ATDisc workspace. It checks that
everything this plugin reaches into is still there. How it works: `plugins/MODIFYING.md` in the workspace.

## C1: MythicMobs get ValhallaMMO's area level

- **What:** A MythicMobs mob that spawns naturally gets the difficulty level of the area, like vanilla mobs.
- **Why:** ValhallaMMO has a hook for this, but it stopped working with MythicMobs 5.12.
- **Since:** 1.0.0 (64b81cc)
- **Status:** active
- **When updating:** Drop this if ValhallaMMO fixes its own hook.

## C2: Mob levels as text

- **What:** Writes each mob's level on the mob as text, so LevelledMobs can show it in the nametag.
- **Why:** LevelledMobs can only read text there, and ValhallaMMO stores a number.
- **Since:** 1.1.0 (fdfe828)
- **Status:** active

## C3: Higher levels in the Nether, also for structure mobs

- **What:** In the Nether the area level never counts as lower than 20 (`nether.base-level`), and every mob gets 5 levels more (`nether.level-bonus`). Mobs that were placed with a structure or summoned by a datapack get a level when a Survival or Creative player comes within 64 blocks (Creative since 1.2.1, user 2026-12-19, to match ValhallaMMO C80); ValhallaMMO gives them none. Other dimensions and `/val spawn` are unchanged.
- **Why:** The user wants Nether mobs a few levels higher than normal, and never weak ones, to keep low-level players out. Mobs without a level are the weakest of all.
- **Since:** 1.2.0
- **Status:** active
- **When updating:** Needs `getNewLevel`, `setLevel`, `uncache` and `EntityUpdateLevelEvent.setLevel`. If one is renamed, only this part turns off, with a log line.

## C4: MythicMobs mobs levelled through ValhallaMMO

- **What:** A natural MythicMobs spawn gets its level through ValhallaMMO's `MonsterScalingManager.setLevel` as well as `ActiveMob.setLevel`, and its health is filled up. With ValhallaMMO's C81 it then gets the same `mob_stats.yml` stats as a vanilla mob of its type and level. `level-spread` defaults to 5 (as vanilla mobs) and `nether.level-bonus` to 8.
- **Why:** User, 2026-12-19: players reported that custom mobs don't scale like vanilla ones. MythicMobs' own scaling gave them x4 health and damage at level 30 (vanilla: x1.7 and x1.4) and none of ValhallaMMO's other stats. The Nether bonus went up because MythicMobs' distance scaling, which also raised Nether mobs, was turned off.
- **Since:** 1.3.0
- **Status:** active
- **When updating:** Needs `setLevel` and `AccumulativeStatManager.uncache`. If one is renamed, mobs get only a MythicMobs level, with a log line. MythicMobs' `ScalingEquations` must stay `V`.

## Updates from the author

| Date | Author's version | Our version | Notes |
| :--- | :--- | :--- | :--- |
| 2026-12-11 | premium_1.14.3 | 1.1.0 | Works with this version |
