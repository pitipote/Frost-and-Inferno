# Silent Crown — V22 architectural reference atlas

Status: reference-led architectural research. V21.5 remains the last playtest baseline; experiments must be reviewed before replacing the main city generator.

## Observations from the supplied images (inspected 2026-12-07)

The original screenshots remain in the private chat/file library. The repository is public; do not redistribute third-party video screenshots without appropriate rights. The filenames below identify the source images and allow future sessions to recover them. Lighting/fog in a source image is not evidence that the underlying architecture contains a specific block or room.

| Reference (original filename, ignoring duplicate upload suffixes) | Visible evidence | Generator implication |
| --- | --- | --- |
| Capture d'écran 2026-12-05 183116.webp | A connected bank of domed/arcaded buildings sits on an immense, rough rock pinnacle. Several floor bands project beyond the rock silhouette; there is no broad rectangular artificial pedestal. Person at the seam provides scale. | Survey the entire cliff profile, select a coherent crown and vary the outward projection by bay and height. Embed lower walls and corbel the overhanging levels into the rock. Preserve the native mass below. |
| Capture d'écran 2026-12-06 162034.webp | Street-level viewpoint between richly articulated, differently sized adjoining buildings, repeated deep vertical bays, heavy cornice bands and a huge tower behind. | Continuous street frontage, changing bay widths and roof heights, recessed windows, thick pilasters and a clearly dominant rear landmark. Do not scatter isolated box houses on a plaza. |
| Capture d'écran 2026-12-05 150633.webp | A broad walkable stone balcony beside thick layered masonry, with an unobstructed view past stalactites to a distant statue. | Make the ledge a usable public route, keep edge rails and the air volume, and alternate deep open bays with enclosed furnished rooms. Preserve view corridors. |
| Capture d'écran 2026-12-05 182912.webp | Rough rock enclosure and stair route lead upward between two statues to a bright opening; domed arcades appear beyond. | Design the entrance as a sequence: rough tunnel, ascending stair, paired landmarks, reveal. Do not fill the entire cavern with buildings. |
| Capture d'écran 2026-12-05 182937.webp | Two tall open-columned domes flank a connected upper arcade. A much larger mass rises behind them. | Vertical hierarchy: lower connected halls, paired or asymmetric domed landmarks, dominant palace behind. Maintain thin/open arches in silhouette. |
| Capture d'écran 2026-12-05 182957.webp | Worn broad bridge in foreground, large irregular cave roof and abyss beside monumental connected arcades. | Anchor the route to real rock or building landings; articulate deck borders without introducing inaccessible holes; leave the abyss unfilled. |
| Capture d'écran 2026-12-05 183124.webp | Huge irregular stone masses taper into the depth, framed by open air. | Retain thick organic formations; avoid rectangular ground plinths, thin artificial skyscraper supports, uniform flattened land. |
| Capture d'écran 2026-12-05 183138.webp | Tall slender viaduct silhouettes span a gap between layered cliffs; the geology remains visually dominant. | Reserve long view corridors and use sparse, meaningful crossings instead of filling voids with ornamental structures. |

## Non-negotiable design rules

- Build the terrain and street network before placing individual buildings. The palace belongs to the major rock crown; the city adapts to the local rock, not vice versa.
- Use stone-based architecture only. Keep the approved V5/V6 architectural language, V21 civic programs, statues and natural-rock chains.
- Each major district needs a real accessible connection; connected façades, varied elevation and shared public space take precedence over raw district count.
- Use a surveyed cliff edge, a tapered load path into existing rock, recessed or excavated lower levels, and staggered upper overhangs. Avoid massive flat platforms and vertical shafts disguised as foundations.
- Preserve intentional voids, rough rock between buildings, irregular roof/ground silhouette and several dramatic views.
- A room is a program plus access, light and appropriate fittings, not randomly scattered furniture. A bridge needs two destinations and a meaningful profile.
- Distinguish measurable geometric constraints from subjective quality; a successful compile and zero reported collisions do not prove visual quality.

## Review protocol

1. Recover and inspect the original reference pixels; record visible features separately from hypotheses about hidden geometry.
2. Select one visual problem, generate three competing treatments on the same host geology, then run the winning treatment on multiple different terrain shapes.
3. Render the exact generated blocks WITH the host rock, from cliff-facing, street-height and overview angles. Use consistent camera parameters for matched comparisons.
4. Record reachable entrances/landings, maximum overhang, native rock retention, rock-anchored supports, route continuity, room programs, geometry intersections. Treat these as gates, not a beauty score.
5. Inspect image outputs for silhouette, scale hierarchy, connected frontage, cliff transition, contrast, and negative space; compare side by side with the reference. Human visual approval is separate.
6. Only promote an accepted experimental grammar to the reference lab and later the survival planner. Re-run existing civic/relic, circulation, seeded worldgen and native integration checks. Package a JAR only after identifying the exact source commit and actual accepted placements.
7. Keep decisions and rejected variants in this folder, not only in chat.

## Candidate experiments

- First: cliff crown integration (short corbels, stacked overhangs, contour street, continuous arcades).
- Next: entrance reveal and view corridors; stepped palace skyline; programmed interiors; bridges and cliff-carved residences.
- If the user supplies a legitimately shareable world/schematic, inspect actual block data and derive proportions and rules. No map has been supplied yet.
