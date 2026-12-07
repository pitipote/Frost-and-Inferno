# V25 — Interior architecture, reference-led rewrite

## Reference evidence

The user supplied seven screenshots, inspected in the conversation. They remain in the private file library; third-party screenshots are not redistributed in this public repository.

- 2026-12-06 161927: monumental stone hall with repeated heavy piers, projecting stepped capitals, recessed side bays, upper entablature, pale processional floor and dark ceiling. Interpret as structural rhythm, not as permission to infer the unseen room plan.
- 2026-12-06 162034: massive contiguous vertically articulated exterior. Match the architectural cadence of windows and piers to the actual occupied storeys and rooms.
- image(20261207-090850): smaller dark stone hall, repeated recessed supports and integrated shelves. Compact rooms need their own scale rather than tiny replicas of ceremonial halls.
- image(20261207-090922): geometric recessed masonry panel with alternating depths and chiseled focal blocks. Use physical depth and restrained material variation, not randomly colored blocks.
- image(20261207-090936): long narrow corridor with repeated wall recesses and a strong vanishing axis. Provide corridor grammar and intentional transitions.
- image(20261207-091024): four increasingly elaborate window designs: stepped sill/crown, projecting jambs, split openings and crosspieces. Generate structural windows using shared bay spacing, with stone mullions and crosspieces in richer tiers.
- image(20261207-091034): tall narrow dark bays divided by substantial reinforced-looking deepslate ribs. Reproduce the proportional logic using the existing stone palette, not the exact non-stone luminous material.

The user's V24 preference for zero working artificial light overrides the active illumination depicted in the reference images.

## Implementation

- `InteriorGrammar.Plan` selects width, length, height, bay pitch and use, shared between interior arches and facade apertures in the reference halls, survival capital and civic wings.
- Nine room programs: audience, sanctuary, archive, guard, workshop, residence, corridor, market and cistern.
- Structural ribs, sculpted bases and capitals, stone floor borders, geometric motifs, purposeful alcoves, transverse room partitions and four window tiers.
- Two-storey ceremonial rooms reserve the mid-floor opening and upper gallery perimeter before other room modules and stair construction.
- Integrate in reference acropolis, FusedCapital, civic precincts, lower quarter, ordinary houses, citadels, residential complexes, cliff arcades and hanging quarters. Retire legacy RoyalInteriors and UrbanDetail indoor finishing in the main planner.
- Preserve the V24 zero-lantern final partition pass. Preserve terrain validation, existing public connections and V23–24 relic algorithms.

## Validation and known limitations

The reference test now audits isolated instances of every room program for authored masonry, unlit state and an unbroken central axis. It also checks a 20-block-high duplex floor opening. The complete reference city still runs its existing walkability audit. Dedicated in-city previews classify reachable camera positions by measured ceiling height and room span.

These checks do not prove that every individual room is fully accessible or visually successful, or that the full exterior footprints have been redesigned around a graph of arbitrary rooms. The first V25 implementation uses the established exterior envelopes, with coordinated room plans, shared facade bays and selective double-height volumes. Some old structure-specific rooms and corridors may still require replacement after reviewing actual geometry. Diagnostic render lighting is not an in-game light source. Actual acceptance counts must be taken from the completed workflow, not inferred from source.
