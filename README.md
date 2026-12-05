# Frost & Inferno — Silent Crown

Experimental Fabric world-generation mod for Minecraft Java **26.1.2**, Java 25. This repository implements the underground megacave/city layer, not a replacement for the Frost & Inferno terrain datapack.

## Validated dedicated-server prototype
The [royal expansion and cliff-annex integration](https://github.com/pitipote/Frost-and-Inferno/actions/runs/47580874919) passed with two cities, 43 built ensembles, 24,371 audited masonry blocks, 22 excavated positions, 78 worked-rock replacements and 536 retained shell positions. [Validated experimental JAR](https://github.com/pitipote/Frost-and-Inferno/actions/runs/47580874919/artifacts/15957938071). These tests use an empty dedicated server, not normal player-present survival.

New development after that validated artifact includes incremental column-by-column terrain capture, optional secondary pedestrian links, and a stricter integration test reopening the actual save to probe every excavated position. These changes remain unvalidated until their corresponding CI jobs complete. Incremental capture reduces work per tick, but planning, final preflight and placement performance still need real-player measurement.
The [rock-cut residence integration test](https://github.com/pitipote/Frost-and-Inferno/actions/runs/47579838436) passed: cave (1616, 471) contained 19 connected built ensembles and 12,417 audited masonry blocks, including one residence with 14 excavated blocks, 38 stone replacements and 360 retained shell blocks. The other successful cave retained 18 ensembles without a suitable excavated room. [Validated experimental JAR](https://github.com/pitipote/Frost-and-Inferno/actions/runs/47579838436/artifacts/15958291075).

The subsequent [densified city test](https://github.com/pitipote/Frost-and-Inferno/actions/runs/47578081098) passed with two cities of 18 connected built ensembles and 20,300 audited masonry blocks, including completion files persisted after shutdown. [Validated experimental JAR](https://github.com/pitipote/Frost-and-Inferno/actions/runs/47578081098/artifacts/15957221906).
The measured-city workflow [47576473681](https://github.com/pitipote/Frost-and-Inferno/actions/runs/47576473681) passed with two complete cities, ten districts each, and 17,702 individually verified masonry blocks. The corresponding [experimental JAR artifact](https://github.com/pitipote/Frost-and-Inferno/actions/runs/47576473681/artifacts/15957000389) predates the new persistent construction ledger. This is not a normal survival release.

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
The default legacy city mode uses the predicted cave field and chunk-local validation; conflicting chunks can reject an entire masonry piece, so legacy cities may be incomplete. The opt-in measured mode below instead surveys a complete, already loaded, freshly generated region, plans from real dry space and rock support, and preflights every proposed block before a server-thread commit. Its normal survival lifecycle, pending-survey persistence and crash-atomic chunk saving are not yet implemented. Aquifers, vanilla structures, complex datapacks and decorations may interfere. The architectural prototypes do not yet match the scale or detail of the approved fixed V6 reference. No compatibility or performance guarantee for existing survival saves.

## Experimental measured-city mode
For disposable test worlds only, set both `-Dfrostinferno.surveyCities=true` and `-Dfrostinferno.dryMegacaves=true` in the server JVM options to reproduce the successful experimental test. Use seed 42, then with no players connected issue `forceload add 400 448 639 687` from the server console. Remove these forced chunks after the survey completes with `forceload remove 400 448 639 687`. The legacy fragment placement is bypassed. The server must have all 225 central chunks generated in the same session and already loaded, with no players present. Missing chunks are never force-loaded by the mod; CI explicitly loads the region for testing. The measured plan runs asynchronously on an immutable snapshot, with final terrain and vanilla structure protection checks before placement. Stale terrain triggers bounded retries; the final same-tick attempt is allowed only with no players online. Every masonry block is audited after placement. The newer code also records per-save durable claims before construction, preventing duplicate city writes after a restart. The claim is not a crash-atomic transaction with Minecraft's chunk saves: unfinished builds are locked for manual inspection rather than automatically resumed. The ledger passed Java regression tests and the subsequent measured-world generation workflow 47576789538 passed with two complete cities. A separate newer test verifies the completion files after server shutdown. Measured cities now require walking connectivity between district centers in addition to geometric route connectivity. The optional new `-Dfrostinferno.survivalCities=true` switch permits surface exploration and distant players while keeping measured and dry cave modes enabled. Candidates are abandoned for the session if a player visits the underground exclusion region before construction. Final preflight rejects masonry within 16 blocks of a player or intersecting a loaded non-spectator entity. No chunk is force-loaded by the mod. This remains an experimental survival path: natural discovery, player-present integration, pending surveys across restarts, and long-term performance are not validated.
The replay workflow uses three recorded real-terrain snapshots. A connected geometry result is not proof of actual successful world placement, nor of V6 visual fidelity.
The original fixed V6 reference spans approximately 567 x 381 x 394 blocks including foundations, substantially larger than the current underground alpha. Architectural variants are scaled to measured room; the compact keep is a prototype, not a final V6 metropolis.

## Experimental cliff residences
The optional `-Dfrostinferno.cliffCities=true` switch extends measured cities with rooms excavated into thick rock walls beside reachable streets. The plan reserves the surrounding natural rock shell, checks the approach and floor, and distinguishes ordinary masonry, plain stone replacements, and excavations. Ores remain available as structural support but cannot be excavated by this architectural feature. Older diagnostic captures lacking mineral identities are read as non-excavatable rock. All changed blocks and retained shell positions are checked before and after the world transaction. The first real-world excavation integration passed on an empty dedicated server. It is still experimental; do not enable it in an existing valued save.

## Diagnostics
Optional JVM flags:
- `-Dfrostinferno.disableMegacaves=true`: disable the world-generation hook.
- `-Dfrostinferno.survivalCities=true`: opt-in guarded player-present generation, together with the measured and dry chamber flags; disposable worlds only until playtested.
- `-Dfrostinferno.disableCities=true`: keep caverns but skip masonry.
- `-Dfrostinferno.worldgenDebug=true`: log carved blocks, protected chunks, survey progress and rejected pieces.
- `-Dfrostinferno.dryMegacaves=true`: experimental dry chamber carving, only together with measured-city mode. In newly generated chunks, natural water/lava inside the geological chamber may be removed; a stone skin seals its perimeter and the margin of protected structures. Existing chunks and waterlogged blocks are not modified by this option. Cave access and aquifer isolation still need playtesting.
- `-Dfrostinferno.exportSurvey=true`: optional local terrain snapshot diagnostic export in measured mode. Disabled by default.

## Build
Gradle 9.7.0, JDK 25: `gradle build previewExport`.
CI runs Java regression checks, actual-geometry previews, the legacy generation integration gate, a separate measured-world integration test, and a replay test of captured real cavern terrain. A successful CI smoke test is not a full playtest.
