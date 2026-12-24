# NightHunt  (Fabric, Minecraft 26.2)

A client-side base hunting toolkit for **anarchy servers**. It only reads what the server already sends
your client (loaded chunks, nearby entities) and draws on your screen. Nothing is sent to the server.

## What it does

**Sus chunk detector** - every chunk your client loads is scored, and chunks that look like someone built or
stored things there are flagged (chat alert + sound + saved to `.minecraft/nighthunt/suschunks.txt`).
* Blocks that basically never generate naturally score high: concrete, hoppers, pistons, observers, signs,
  stripped logs, stained glass, shulker boxes, beacons, redstone parts, ...
* Chests, barrels, furnaces, hoppers, signs, shulkers and beacons add points. Armor stands, item frames, boats
  and end crystals add a little.
* Things a village / mineshaft / dungeon / stronghold could have (planks, cobblestone, torches, a few chests and
  beds) are capped and given a small free allowance, so natural structures rarely trigger.
* Dimension-aware: in the Nether and End, any block that does not belong there (cobblestone, planks, dirt ...)
  counts, while fortress / bastion / end city blocks are ignored.
* Nether finds also show the overworld-equivalent coordinates.

**Player detector** - alerts when a player enters render distance (name, coordinates, distance), logs it to
`players.txt`, can tell you when they leave. Friends (`/nh friend add <name>`) are never alerted and show green.

**ESP, through walls** (vanilla "gizmos" with always-on-top, so no custom shaders):
* Sus chunk boxes sized to where the build actually is, with a score label and a tracer to the nearest one.
* Player boxes (smoothed), names with distance, tracers.
* Storage ESP: chests, trapped chests, ender chests, shulkers, barrels (colour coded), optionally furnaces /
  hoppers / droppers.

**HUD** - watermark, coordinates (+ nether/overworld conversion), list of the nearest sus chunks, nearby players,
and a **chunk radar** (north-up, loaded chunks, flagged chunks brighter with higher score, players as dots).

**Menu + theme** - press **Right Shift**. Tabs: Detect, ESP, HUD, Theme, Info. Always black with an accent colour:
Crimson (black + red, default), Ember (orange), Ghost (white), Ocean (blue), Toxic (green), Violet, Gold, or
**Custom** (your own RGB sliders). The menu, HUD, radar, ESP boxes and chat prefix all follow the theme, and the
title screen gets a matching dark overlay.

## Install
1. Fabric Loader 0.20.1+ and **Fabric API 0.161.2+26.2** for Minecraft 26.2.
2. Put `nighthunt-1.0.0.jar` in your `mods` folder.

## Build (needs JDK 25)
`./gradlew build` (Windows: `gradlew.bat build`) -> jar in `build/libs/` (not the `-sources` one).
Or upload this folder (including `.github`) to a new GitHub repo and download **nighthunt-jar** from the Actions run.

## Commands (`/nh` or `/nighthunt`)
`list` (found chunks, nearest first) - `clear` - `rescan` - `threshold <10-300>` - `theme <name>` -
`friend add|remove|list` - `gui`

## Tuning
* **Too many hits?** Raise the threshold (menu > Detect, or `/nh threshold 50`). **Missing bases?** Lower it.
* Turn "Ignore natural structures" off to be more sensitive (more false positives from villages etc.).
* Settings are saved to `.minecraft/config/nighthunt.json` when you close the menu.

## Notes
* Only chunks your client has loaded can be scanned, so this finds things within render distance as you travel.
* It is a heuristic, not magic: expect some false positives (big natural structures) and some misses (a base
  built only from natural-looking blocks).
* Use it on servers where this is allowed (anarchy servers). On most servers, ESP-type features are against the rules.
* The menu restyles NightHunt's own screens and the title screen overlay. Vanilla buttons are not re-skinned.
