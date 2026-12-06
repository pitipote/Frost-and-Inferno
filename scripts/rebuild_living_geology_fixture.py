#!/usr/bin/env python3
"""Reconstruct the original Living Geology V4 pack's full text contents.
All 371 text files are byte-preserved; only the cosmetic pack.png is omitted.
This fixture is not packaged into the mod or activated in ordinary worlds."""
import base64
import hashlib
import json
import lzma
import pathlib
import zipfile

ROOT = pathlib.Path(__file__).resolve().parents[1]
PARTS = ROOT / "fixtures" / "living-geology-v4"
OUT = ROOT / "build" / "fixtures" / "living-geology-v4.zip"
EXPECTED = "c0a9449b2efe0096cda50cb722c31b2478c419c244a380f608d639b7ea0fb1ca"

def main():
    encoded = "".join((PARTS / f"part{i}.b64").read_text().strip() for i in range(4))
    if len(encoded) != 16200:
        raise AssertionError("Incomplete V4 source fixture")
    data = lzma.decompress(base64.b64decode(encoded, validate=True))
    if hashlib.sha256(data).hexdigest() != EXPECTED:
        raise AssertionError("Living Geology fixture is not identical to source text archive")
    files = json.loads(data)
    if len(files) != 371:
        raise AssertionError("Incomplete Living Geology data")
    OUT.parent.mkdir(parents=True, exist_ok=True)
    with zipfile.ZipFile(OUT, "w", zipfile.ZIP_DEFLATED) as z:
        for name, contents in files.items():
            p = pathlib.PurePosixPath(name)
            if p.is_absolute() or ".." in p.parts:
                raise AssertionError("Unsafe fixture path")
            z.writestr(name, contents.encode("utf-8"))
    with zipfile.ZipFile(OUT) as z:
        for name, contents in files.items():
            if z.read(name) != contents.encode("utf-8"):
                raise AssertionError("Fixture content changed")
        typ = json.loads(z.read("data/minecraft/dimension_type/overworld.json"))
        if typ["min_y"] != -1024 or typ["height"] != 2048:
            raise AssertionError("Incorrect dimension type")
        preset = json.loads(z.read("data/minecraft/worldgen/world_preset/amplified.json"))
        gen = preset["dimensions"]["minecraft:overworld"]["generator"]
        if gen["settings"] != "minecraft:amplified":
            raise AssertionError("Incorrect original world preset")
    print("LIVING_GEOLOGY_FIXTURE_PASS files=371 text_sha256="+EXPECTED, flush=True)
    print(OUT)

if __name__ == "__main__":
    main()
