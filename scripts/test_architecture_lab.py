"""Verify that the lab preset creates real Minecraft chunks and no distant terrain."""
import shutil
from test_seeded_city import Server, RUN, read_chunk, AIR
name="architecture-lab-smoke"
world=RUN/name
if world.exists():shutil.rmtree(world)
server=None
try:
    server=Server(name,"level-type=frostinferno:architecture_lab\n"
        "gamemode=creative\ngenerate-structures=false\nmax-tick-time=300000\n")
    server.load([(0,0),(2,0),(-2,0),(128,128)])
    server.stop()
finally:
    if server is not None:server.close()

def palette(cx,cz):
    chunk=read_chunk(world,cx,cz)
    return {str(entry["Name"]) for section in chunk["sections"]
        for entry in section.get("block_states",{}).get("palette",[])}
core=set.union(*(palette(x,0) for x in (0,2,-2)))
remote=palette(128,128)
raw_rock={"minecraft:deepslate","minecraft:tuff","minecraft:basalt","minecraft:andesite","minecraft:stone","minecraft:blackstone","minecraft:calcite"}
assert not core & raw_rock,core
assert "minecraft:deepslate_bricks" in core or "minecraft:deepslate_tiles" in core,core
assert core & AIR,core
assert remote<=AIR,remote
print("ARCHITECTURE_LAB_PASS: real masonry with virtual geology only; no raw host rock in sampled core; distant chunk entirely air")
