# Frost & Inferno — Silent Crown

## Native Silent Crown structure (current experiment)

The optional `-Dfrostinferno.nativeCities=true` mode registers a native structure type, a cavern-grid structure placement, and a versioned structure-piece type. The bundled worldgen structure and structure-set data require Fabric API (development dependency 0.151.0+26.1.2). Minecraft's structure-start phase predicts the cave and kingdom, reserves vanilla structure geometry, and saves each chunk-owned fragment inside ordinary structure-start NBT. The carver generates the dry cavern; native structure placement owns the masonry and excavations. The old measured survey coordinator and its journal are inactive in this mode. No explicit chunk loading is performed by the mod.

The native code compiled in CI run 47584336591. Full saved-world validation is not yet complete. The preceding predictive mode failed to find a palace when conservative reservations covered the central pedestal. The current native revision tries alternate natural terraces and predicts weighted vanilla structure choices; these changes still require real generation validation. The test gate remains two cities with at least 18 built ensembles each, 24,533 total masonry blocks and 22 excavations, exact block agreement after generation and restart, and native starts/pieces/references present in saved chunks. No final release is warranted until these tests and compatibility checks succeed. The custom placement's vanilla locate behavior is not yet validated.


## Seeded chunk-generation migration (development branch)

This branch adds an opt-in `-Dfrostinferno.seededCities=true` mode for new disposable worlds. It does not activate the measured-city coordinator, require a fully loaded 225-chunk region, create a survey journal, or construct cities during server ticks. Instead a bounded deterministic forecast is built from the cave field, dry envelope, world height limits and height samples from the active noise generator. The existing measured architectural planner is reused, including royal precincts, housing, streets and rock-cut annexes. The exact plan is partitioned into chunk-local immutable fragments. The adapter applies fragments during the existing carver hook, after local protection checks, and may restore natural stone supports/clearances within the new chunk. No saved chunks are modified by this adapter.

This implements vanilla-style deterministic fragment placement, **not yet native registered Structure/StructureStart/StructurePiece serialization**. A protected structure, unforeseen ore/terrain conflict, or later feature can still leave a fragment incomplete. The new mode must not replace the validated measured-city mode until the full integration gate passes. It predicts geology rather than surveying completed chunks; exact visual fidelity to the measured plans and V6 is not yet demonstrated. Keep the seed, generation version, mod version, datapack and generation settings fixed throughout a test save.

The seeded CI workflow compiles the new mode, reconstructs the original plan from a shuffled fragment partition, generates the same two kingdoms in opposite orders with at most eight explicitly forced chunks per batch, interrupts and reopens one save, then audits every planned masonry, excavation, clearance and support position directly in the saved region files. Its architectural gate requires at least 18 built ensembles in each city, at least 24,533 masonry blocks total and at least 22 excavations, without allowing missing fragments. Diagnostic TSVs and actual block-geometry renders are exported as CI artifacts; the JAR is published only on success.


Experimental Fabric world-generation mod for Minecraft Java **26.1.2**, Java 25. This repository implements the underground megacave/city layer, not a replacement for the Frost & Inferno terrain datapack.

## Validated dedicated-server prototype
The [incremental survey, street links and restart integration](https://github.com/pitipote/Frost-and-Inferno/actions/runs/47581455498) passed: 24,533 masonry blocks audited at placement across two cities; 24 independently sampled masonry positions and all 22 excavation positions remained intact after a clean restart. The largest measured incremental capture slice was 31.41 ms on this empty test server. [Experimental JAR](https://github.com/pitipote/Frost-and-Inferno/actions/runs/47581455498/artifacts/15958722051).

The newer optional `-Dfrostinferno.persistentSurveys=true` mode checkpoints observed generation masks per save and reloads them after clean shutdown, validating the cavern seed and restricting restoration to the Overworld. The Java journal round-trip test passed; interrupted live-world generation and the save-hook integration still need validation. This is not a crash-atomic transaction with chunk saves. Uncheckpointed observations can be lost. Do not change datapack, worldgen configuration or experimental flags between sessions using the same pending journal; existing valued saves and normal survival remain unvalidated.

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


## Monumental deep-world experiment — development only

The opt-in `-Dfrostinferno.nativeCities=true -Dfrostinferno.monumentalCities=true` path uses
a different rare 2048-block seed grid, dimension-aware cavern placement, a large central massif
and coordinated native sector starts. It requires minY <= -768 and a dimension height >= 1024.
Living Geology V4 has minY -1024, height 2048 and uses the Amplified world preset; full
compatibility with the actual V4 pack has not yet been established. Do not mix this mode
with the older survey-based alpha or enable it in an existing world.

The geological target is 640–840 blocks across the X axis, 600–780 across Z, and
274–330 blocks vertically, before terrain clipping. The new city planner is not yet a
V6-quality metropolis: its first-stage acceptance criteria are at least eight connected
districts, 100000 stone masonry blocks and complete terrain fit; it can reject an unsuitable
cavern. Underground rivers and scattered relics remain out of scope.

Native sector starts use the same deterministic plan and chunk-owned pieces, without a
persistent survey journal. The memory-only plan cache is disposable; the authoritative
saved structure data is native NBT. The mode still needs real-world extended-dimension,
save/reload, generation-order, fluid isolation, client performance and visual validation.

Run `gradle monumentalPreview monumentalCityPreview` for the actual architectural
geometry and top-down geological field exports. These offline tests are not proof of
successful Minecraft-world placement.
