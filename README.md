# NightHunt 1.1.0 (Fabric, Minecraft Java 26.2)

NightHunt is a client-side exploration and utility client. It scans information already sent to your client and draws its own HUD/ESP. Use multiplayer features only on servers where they are permitted.

## Interface
- Right Shift opens the redesigned ClickGUI.
- Animated twilight panorama with stars, aurora ribbons and layered mountain silhouettes.
- Wider navigation, Overview page, Modules page, refreshed controls and Aurora theme preset.
- Title-screen branding and an animated loading panel on supported loading/progress screens.
- Settings persist in `.minecraft/config/nighthunt.json`.

## Exploration tools
- Sus-chunk scoring, configurable alerts and saved findings.
- Nearby-player detector, friends, manual player watchlist alerts and logs.
- Player, storage and sus-chunk ESP, tracers, radar, coordinates and HUD widgets.

## Utility modules
- **Auto Totem:** moves an available totem into the offhand when needed.
- **Fast XP:** repeats use of experience bottles in the main hand at the configured tick interval.
- **KillAura:** optional automatic attacks against nearby non-friend players. Disabled by default; this may violate multiplayer server rules.
- **Player watchlist:** manual alerts for names you add. The client cannot verify server staff permissions.
- Freecam is not yet implemented in this version.

## Commands
- `/nh gui`, `/nh list`, `/nh clear`, `/nh rescan`
- `/nh threshold <10-300>`, `/nh theme <name>`
- `/nh friend add|remove|list <name>`
- `/nh staff add|remove|list <name>` (manual watchlist)

## Build
Requires JDK 25. Run `gradlew.bat build` on Windows or `./gradlew build` elsewhere. The JAR is written to `build/libs/`.
GitHub Actions builds on pushes and uploads the JAR as the `nighthunt-jar` artifact.

## Notes
- Only client-loaded chunks and entities can be detected.
- Detection is heuristic and can produce false positives or miss builds.
- ESP and automated combat may be disallowed on multiplayer servers.
