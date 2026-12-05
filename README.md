# Frost & Inferno — Silent Crown

Experimental Fabric world-generation mod for Minecraft Java **26.1.2**, Java 25. This repository implements the underground megacave/city layer, not a replacement for the Frost & Inferno terrain datapack.

## Installation (alpha)
Use a fresh test world or a backup. Install Fabric Loader 0.19.5 or compatible, then place the JAR from the successful GitHub Actions `frost-and-inferno-alpha` artifact in `mods`. Keep your regular terrain datapack in the world's datapacks; do not install the fixed-city Silent Crown V6 preview alongside it. Iris and Sodium are intended to remain separate; this project has no client-renderer hook, but their runtime compatibility has not been tested.

## Current implementation
- Rare, deterministic, irregular megacaves in new Overworld noise-generated chunks.
- Central natural-rock plateau, pillars and variable inner/outer terraces.
- Deterministic stone-only palace, civic and residential districts, bridge decks and foundations.
- Chunk-local preflight against actual dry air, build height, surface buffer and rock support.
- Dedicated server integration test samples three natural candidate caverns in a fresh seed-42 world. Alpha publication requires carving and at least three confirmed masonry chunks in at least two samples.
- High-resolution preview PNGs derived from the exact planned block positions are exported separately by CI.

## Known limitations
The city planning stage currently uses the predicted cave field, not a complete scan of all actual generated chunks. A conflicting chunk can reject its entire masonry piece; there is no cross-chunk transaction, so real cities can be incomplete. Aquifers, vanilla structures, complex datapacks and decorations may interfere. The architectural prototypes do not yet match the scale or detail of the approved fixed V6 reference. No compatibility or performance guarantee for existing survival saves.

## Diagnostics
Optional JVM flags:
- `-Dfrostinferno.disableMegacaves=true`: disable the world-generation hook.
- `-Dfrostinferno.disableCities=true`: keep caverns but skip masonry.
- `-Dfrostinferno.worldgenDebug=true`: log carved blocks, protected chunks and rejected city pieces.

## Build
Gradle 9.7.0, JDK 25: `gradle build previewExport`.
CI runs the Java regression executable, generates model previews, starts a local Fabric dedicated server, and probes three generated cavern regions. A successful CI smoke test is not a full playtest.
