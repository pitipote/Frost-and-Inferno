# Frost & Inferno: engine-refactor development contract

This branch is based on the older repository main, NOT the V51 generator. V51 is the immutable architectural reference; its downloadable ZIP SHA-256 is 9c3366090cbbc94518d904a3c048eec1eb2968c60658f33457068de753dabefc. Never rebuild from an unverified mutable working directory. Do not label this prototype a new map or survival mod.

## Mandatory development rules
- Preserve the released baseline, record its hash and parent commit, and operate in an isolated staging copy.
- Architectural stone only; preserve the central palace, varied cave-adapted districts, dramatic elevation, remote settlements. No wood, copper, terracotta or vegetation as structural materials. Functional furnishings may use appropriate blocks.
- Plan complete objects (bridge, room, building, passage) with ownership, required connections, collision and clearance volumes. Never use global destructive cleanup without ownership and regression checks.
- Bridges must have continuous usable width and approaches; avoid isolated thin shafts and excessive support frequency. Plan arch and pier systems with rock footings.
- Rooms must have meaningful functional layouts, complete floors, accessible stairs, designed furnishings; include discoverable secret rooms without obstructing circulation.
- Generate geometry, then independently validate the final serialized world, including previously fixed defects. Tests must fail on deliberately damaged examples. Block counts are not proof of quality.
- Render normal-eye-level views from actual saved geometry; disclose runtime/visual testing limits and known unresolved defects. Never claim completion from a partial scan.

## R1 implemented
The Java prototype accepts a straight +X bridge profile and terrain query, produces a complete immutable block design with clearance, piers, arches, railings and anchor positions, stages a patch without modifying the input, and detects deliberate changes to the expected geometry. It is not a Fabric adapter or a persisted world-wide registry; it does not yet support curved routes, rotated bridges, actual surrounding approach networks or irregular cave terrain tests.

Run:
    mkdir -p build/refactor
    javac -d build/refactor refactor/engine/*.java
    java -cp build/refactor BridgeEngineTest

Independent release check, with the original archive available locally:
    python refactor/validation/check_release.py V51.zip --baseline
    python refactor/validation/check_release.py candidate.zip

The checker reads actual Anvil/NBT, protects 534 lane positions and 525 grade edges across three known crossings. It rejects the historical V50 regression. It is not a complete navigation/physics engine and does not cover the still-unidentified crossing. Fixtures are fixed outside the candidate manifest. Local tests: 136 Java checks across nine synthetic designs; V51 0 lane/edge failures, V50 307 lane failures and 386 edge failures. Archive is not included in this public branch.

## Next milestones
R2: consolidate and version V40 Java and V51 construction provenance; persist a registry and actual block ownership; implement a Minecraft adapter and independent approach/graph validation.
R3: scan/import all legacy crossings and reconstruct complete bridges, detect remaining unknown gap, test irregular terrain and support spacing; compare final exported save, retain all previous fixes.
R4: functional room layouts, complete interiors and passages. R5: terrain-aware city planning; R6: generate showcase; R7: Fabric integration; R8: multi-seed runtime tests.

## R2 foundation implemented
StructureRegistry reserves masonry, protected air and rock footings as explicit per-position claims. Staging returns a new immutable registry and a patch; it rejects conflicting claims and leaves the original intact. Claims can be written and read as a versioned TSV with atomic replacement. GeometryAudit independently checks each lane's tread and clearance, underside adjacency, pier spacing/section widths, footings and face connectivity of owned masonry to anchors. It is not a full structural physics simulator. EngineRegressionTest adds nine checks on stepped terrain, including a deliberately narrowed pier, missing deck rows, blocked walking volume, registry persistence and collision rejection. Run java -cp build/refactor EngineRegressionTest. Next: persist complete plans and connection graphs, import V51 legacy objects, implement Minecraft export transaction and adapter; the registry does not yet operate on real saves.
