# Contour crown experiment 01 — result and next decision

## Baseline visual diagnosis

The V21.5 overview exported from the actual plan shows long linear arrays of individual blocks of housing; the masonry-only view also exposes deep support shafts. That view omits rock, so a shaft in the image is not by itself proof of a visibly unsupported building in game. The rock-inclusive player-height east view shows a much better natural cavern/chain silhouette but isolated rectangular building masses. The west street-height render shows rich individual decorative elements, yet limited long views and a cluttered junction. Compared with reference 183116 and 162034, the city needs a more coherent terrain-following crown and deliberate transitions rather than simply additional districts or trim. Preserve the existing V21.5 detail language while improving composition.

## Controlled experiment

Run `python scripts/contour_study.py build/contour-study` (Python 3.13, Pillow 12.3, DejaVu Sans). This independent research prototype generates full-cube stone coordinates, explicit excavations and deterministic synthetic host geology. It is not the shipped Java terrain generator. Three candidates share host 42. A is conservative, B has broader balconies, C has staggered receding upper storeys and deeper corbelled cliff projections. C is also tested on hosts 57 and 93.

| Treatment | Host | Masonry | Excavated rock cells | Overhang at sampled facade center | Street checkpoints | Stair / link landings | Room entry targets | Unrooted masonry voxels |
|---|---:|---:|---:|---:|---:|---:|---:|---:|
| A | 42 | 21427 | 604 | 2 | 97/97 | 28/28 | 20/20 | 0 |
| B | 42 | 26167 | 750 | 8 | 97/97 | 28/28 | 20/20 | 0 |
| C | 42 | 27990 | 778 | 10 | 97/97 | 28/28 | 20/20 | 0 |
| C | 57 | 27836 | 493 | 9 | 97/97 | 28/28 | 20/20 | 0 |
| C | 93 | 27547 | 533 | 9 | 97/97 | 28/28 | 20/20 | 0 |

All five cases passed in the local research run. Initial versions had disconnected stair treads, missing landings and several detached gallery rail blocks; these were corrected before the final run. Reachability uses adjacent full blocks with two-block headroom and one-block height changes. Rock connection is a face-connected component test, not a physical stress analysis. Overhang is measured from the synthetic profile at sampled façade centers, not a volumetric load calculation. Room targets establish access, not complete furnishing quality.

## Visual review

C is the preferred *candidate* for terrain transitions: the corbelled shoulders project across the cliff and return into the natural mass; the upper facade retreats and the roof line is varied. It is not a finished replacement for the V21.5 city. The study is deliberately a small slice and still has repetitive rectangular hall shapes, limited embedded lower chambers, simplified street/roof detail and an approximately straight street spine. It lacks the rich curved composition, deep natural overhangs, shadow layering, ceiling and mist of the original reference. A/B/C share the same underlying grammar so their visual differences are controlled, not radically independent city designs.

## Promotion requirements

- Inspect the three matched views and compare to the atlas; obtain visual feedback before replacing the core architecture.
- Port the chosen corbel and cliff-edge grammar to Java using measured volumetric cave slices, not the study heightfield or fixed parcel grid.
- Expand to curved street segments, interconnected wing shapes, recessed lower rooms and larger domed pavilions; preserve the V21.5 stone palette and civic/relic features.
- Test actual natural host profiles across multiple seeds and reject blocked or disconnected parcels transactionally.
- Generate rock-inclusive player-height and cliff-facing renders before packaging. Do not equate synthetic study success with survival compatibility or a release JAR.

An independent workflow, `architecture-studies.yml`, produces the geometry files, metrics and all three views without building Minecraft. It fails on missing audited targets or unrooted masonry. It is separate from the existing JAR build.
