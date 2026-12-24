"""Draws the egg item, the icon and one hatchling skin per trait. Standard library only."""
import random, struct, sys, zlib
from pathlib import Path

OUT = Path(sys.argv[0]).resolve().parent.parent / "src/resources/assets/eggthief"
SPOTS = {"boom": (70, 180, 60), "bow": (150, 150, 155), "blink": (150, 40, 200), "feather": (235, 90, 70), "wool": (235, 150, 190),
         "milk": (95, 65, 45), "bite": (50, 120, 110), "flame": (250, 140, 20), "hop": (180, 135, 85), "snout": (240, 130, 140), "might": (110, 125, 90),
         "web": (55, 45, 50), "split": (165, 240, 95), "brew": (175, 30, 75), "sonic": (20, 160, 190), "sting": (250, 205, 40), "ram": (140, 190, 240)}
SHELL, INK, WHITE, LEG = (242, 230, 205), (30, 22, 35), (255, 255, 255), (235, 150, 40)

def png(path, rows):
    raw = b"".join(b"\0" + b"".join(bytes(p if len(p) == 4 else p + (255,)) for p in r) for r in rows)
    chunk = lambda t, d: struct.pack(">I", len(d)) + t + d + struct.pack(">I", zlib.crc32(t + d))
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_bytes(b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", len(rows[0]), len(rows), 8, 6, 0, 0, 0))
                     + chunk(b"IDAT", zlib.compress(raw, 9)) + chunk(b"IEND", b""))

def skin(name, color):
    rng = random.Random(name)
    px = [[tuple(c - rng.choice((0, 0, 5, 10)) for c in SHELL) for _ in range(64)] for _ in range(64)]
    for _ in range(75):
        x, y, s = rng.randrange(63), rng.randrange(63), rng.choice((1, 2, 2))
        for j in range(s):
            for i in range(s):
                px[y + j][x + i] = color
    # face: front of the 10x7 belly box, which starts at (10, 10)
    face = ["..........", ".kkk..kkk.", ".kwk..kwk.", ".kkk..kkk.", "..........", "...kkkk...", ".........."]
    for y, row in enumerate(face):
        for x, c in enumerate(row):
            if y in (1, 2, 3, 5) or c != ".":
                px[10 + y][10 + x] = {"k": INK, "w": WHITE, ".": SHELL}[c]
    for y in range(6):
        for x in range(40, 48):
            px[y][x] = LEG
    return px

ITEM = """
......kkkk......
.....kssssk.....
....ksssssdk....
....kspssssk....
...ksppsssddk...
...kssssspsdk...
..kmmmmmmmmmmk..
..kmwwmmmwwmmk..
..kmwkmmmwkmmk..
..kmmmmmmmmmmk..
..kspsssssppdk..
..kssssssspddk..
...ksspsssddk...
...kdssssdddk...
....kkddddkk....
......kkkk......
"""
PAL = {".": (0, 0, 0, 0), "k": INK, "s": SHELL, "d": (205, 188, 160), "p": (150, 40, 200), "m": (60, 45, 80), "w": WHITE}
item = [[PAL[c] for c in line] for line in ITEM.split()]
assert all(len(r) == 16 for r in item) and len(item) == 16
png(OUT / "textures/item/thieving_egg.png", item)
png(OUT.parents[3] / "publish/logo.png", [[p if len(p) == 3 else (58, 160, 150) for p in r for _ in range(25)] for r in item for _ in range(25)])  # store page logo, 400x400
png(OUT / "icon.png", [[p for p in r for _ in range(8)] for r in item for _ in range(8)])
for name, color in SPOTS.items():
    png(OUT / f"textures/entity/hatchling_{name}.png", skin(name, color))

# Workers: same shell, but wearing a hat (the two boxes above the belly) and carrying their colour on the egg item.
JOBS = {"miner": ((245, 190, 40), (120, 120, 128)), "farmer": ((225, 195, 105), (95, 170, 60)), "lumberjack": ((190, 45, 40), (120, 80, 45))}
for name, (hat, spot) in JOBS.items():
    px = skin(name, spot)
    for y in range(17, 28):
        for x in range(32):
            dark = y == 27 or (name == "lumberjack" and (x // 2 + y // 2) % 2) or (name == "farmer" and (x + y) % 3 == 0)
            px[y][x] = tuple(int(c * 0.72) for c in hat) if dark else hat
    for y in range(37, 44):
        for x in range(20):
            px[y][x] = hat
    if name == "miner":
        for y in range(25, 27):
            for x in range(11, 13):
                px[y][x] = (255, 255, 230)  # helmet lamp
    png(OUT / f"textures/entity/worker_{name}.png", px)
    colors = dict(PAL, p=spot, m=hat)
    png(OUT / f"textures/item/{name}_egg.png", [[colors[c] for c in line] for line in ITEM.split()])
