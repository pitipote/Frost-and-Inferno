#!/usr/bin/env python3
"""Check feature placement in an actual ReferenceAcropolisPreview run.

Usage: python scripts/check_v21_features.py build/v21-generation.log
A compile-only build or a run that did not finish is not a feature pass.
"""
import argparse
import re
from pathlib import Path

REQUIRED = {"FOUNTAIN_SQUARE", "ARENA", "MARKET", "COUNCIL", "ARCHIVE", "CISTERN", "GUARD"}

def check(log: str) -> list[str]:
    errors = []
    accepted = set(re.findall(r"CIVIC_(?:CORE|TERRACE)_PASS type=([A-Z_]+)", log))
    missing = REQUIRED - accepted
    if missing:
        errors.append("Missing actual civic placements: " + ", ".join(sorted(missing)))
    summaries = re.findall(r"CIVIC_TERRACE_SUMMARY accepted=\d+ already=\d+ total=(\d+) planned=7", log)
    if not summaries or int(summaries[-1]) != 7:
        errors.append("Final civic transaction count is not seven")
    if "CIVIC_FORECOURT_PASS" not in log:
        errors.append("Palace forecourt fountain was not accepted")
    relics = re.findall(r"ANCIENT_RELICS_PASS statues=(\d+) chains=(\d+)", log)
    if not relics:
        errors.append("Final relic placement did not pass")
    elif int(relics[-1][0]) < 2 or int(relics[-1][1]) < 2:
        errors.append("Expected at least two accepted statues and two anchored chains")
    spans = re.findall(r"NATURAL_CHAIN_PASS .*?rockTypes=([A-Z_]+),([A-Z_]+) rockRoots=(\d+),(\d+) links=(\d+) length=(\d+) sag=(\d+)", log)
    if len(spans) < 2:
        errors.append("Expected at least two accepted natural-rock chain spans")
    for a, b, roots_a, roots_b, links, length, sag in spans:
        if min(int(roots_a), int(roots_b)) < 6 or int(links) < 5 or int(length) < 45 or int(sag) < 10:
            errors.append("A natural chain span has inadequate attachment or dimensions")
    if not re.search(r"NATURAL_CHAIN_SUMMARY .*?spans=\d+ artificialPylons=0", log):
        errors.append("Natural anchor generation did not finish")
    if "ANCIENT_RELICS_ROLLBACK" in log:
        errors.append("Relic transaction was rolled back")
    if "REFERENCE_ACROPOLIS_PREVIEW_PASS" not in log:
        errors.append("Full generated architecture validation did not finish")
    return errors

if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument("log", type=Path)
    args = parser.parse_args()
    errors = check(args.log.read_text(encoding="utf-8", errors="replace"))
    if errors:
        for error in errors:
            print("V21_FEATURE_FAIL", error)
        raise SystemExit(1)
    print("V21_FEATURE_PASS: seven civic types, forecourt fountain, statues, suspended chain spans, full preview")
