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

## Updates from the author

| Date | Author's version | Our version | Notes |
| :--- | :--- | :--- | :--- |
| 2026-12-11 | premium_1.14.3 | 1.1.0 | Works with this version |
