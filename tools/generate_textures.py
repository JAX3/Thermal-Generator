#!/usr/bin/env python3
"""Draws the mod's textures: the Thermal Generator, its upgrades and the Biomass Burner, the windows and the mod icon.

Run from the project root:  python3 tools/generate_textures.py
Needs Pillow. Output goes to src/main/resources. The drawing is deterministic (fixed random seeds), so running it
again gives the same files.
"""
import math
import os
import random

from PIL import Image

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "src", "main", "resources")
BLOCK = os.path.join(ROOT, "assets", "overhaulgenerators", "textures", "block")
GUI = os.path.join(ROOT, "assets", "overhaulgenerators", "textures", "gui")


def hexc(h, a=255):
    h = h.lstrip("#")
    return (int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16), a)


# Palette
OUT = hexc("23252B")
STEEL_D = hexc("484D57")
STEEL = hexc("6B717D")
STEEL_L = hexc("8E95A2")
STEEL_H = hexc("B9C0CB")
IRON_D = hexc("3A3E46")
IRON = hexc("555B66")
COP_D = hexc("7E4026")
COP = hexc("B4643C")
COP_L = hexc("D98C55")
COP_H = hexc("F2B57E")
FIRE = [hexc("FFF4C2"), hexc("FFD45A"), hexc("FF9A24"), hexc("E8501A"), hexc("9A2410")]
HOT = [hexc("FFFFFF"), hexc("FFE6A8"), hexc("FF8C3A"), hexc("E8341C"), hexc("8E160C")]
WATER = [hexc("1E4E9E"), hexc("2E6FD0"), hexc("4A8FE8"), hexc("7AB8FF"), hexc("CFE6FF")]
RED = [hexc("5A0E0A"), hexc("A01810"), hexc("E0281A"), hexc("FF5A3A"), hexc("FFB0A0")]
COAL = hexc("1B1714")
DARK = hexc("141210")
CLEAR = (0, 0, 0, 0)


def new(w, h, c=CLEAR):
    return Image.new("RGBA", (w, h), c)


def px(img, x, y, c):
    if 0 <= x < img.width and 0 <= y < img.height:
        img.putpixel((x, y), c)


def rect(img, x0, y0, x1, y1, c):
    """Fills x0..x1, y0..y1 inclusive."""
    for y in range(y0, y1 + 1):
        for x in range(x0, x1 + 1):
            px(img, x, y, c)


def frame(img, x0, y0, x1, y1, c):
    for x in range(x0, x1 + 1):
        px(img, x, y0, c)
        px(img, x, y1, c)
    for y in range(y0, y1 + 1):
        px(img, x0, y, c)
        px(img, x1, y, c)


def bevel(img, x0, y0, x1, y1, light, shadow):
    """Light top and left edge, shadow bottom and right edge (inside the rectangle)."""
    for x in range(x0, x1 + 1):
        px(img, x, y0, light)
        px(img, x, y1, shadow)
    for y in range(y0, y1 + 1):
        px(img, x0, y, light)
        px(img, x1, y, shadow)


def mix(a, b, t):
    return tuple(int(round(a[i] + (b[i] - a[i]) * t)) for i in range(4))


def speckle(img, x0, y0, x1, y1, base, seed, amount=0.18, dark=None, light=None):
    """Brushed-metal grain: a few pixels a shade lighter or darker."""
    rnd = random.Random(seed)
    dark = dark or mix(base, OUT, 0.25)
    light = light or mix(base, hexc("FFFFFF"), 0.12)
    for y in range(y0, y1 + 1):
        for x in range(x0, x1 + 1):
            r = rnd.random()
            if r < amount / 2:
                px(img, x, y, dark)
            elif r < amount:
                px(img, x, y, light)


def plate(seed, base=STEEL, light=STEEL_L, shadow=STEEL_D, highlight=STEEL_H):
    """A 16x16 metal plate with a dark outline and bevel."""
    img = new(16, 16, base)
    speckle(img, 2, 2, 13, 13, base, seed)
    frame(img, 0, 0, 15, 15, OUT)
    bevel(img, 1, 1, 14, 14, light, shadow)
    px(img, 1, 1, highlight)
    return img


def rivet(img, x, y):
    px(img, x, y, STEEL_H)
    px(img, x + 1, y, STEEL_L)
    px(img, x, y + 1, STEEL_L)
    px(img, x + 1, y + 1, STEEL_D)


def save(img, folder, name):
    os.makedirs(folder, exist_ok=True)
    img.save(os.path.join(folder, name + ".png"))


def strip(frames):
    """Stacks animation frames vertically (Minecraft's animated texture layout)."""
    out = new(frames[0].width, frames[0].height * len(frames))
    for i, f in enumerate(frames):
        out.paste(f, (0, i * f.height))
    return out


def mcmeta(folder, name, frametime, interpolate=False):
    with open(os.path.join(folder, name + ".png.mcmeta"), "w") as f:
        f.write('{\n  "animation": {\n    "frametime": %d%s\n  }\n}\n' % (frametime, ',\n    "interpolate": true' if interpolate else ""))


# --- Thermal Generator ---------------------------------------------------------------------------------------------

def generator_side():
    img = plate(11)
    # Copper coolant pipe across the middle, with clamps.
    for x in range(1, 15):
        px(img, x, 9, COP_H if x % 4 else COP_L)
        px(img, x, 10, COP)
        px(img, x, 11, COP_D)
    for x in (4, 11):
        rect(img, x, 8, x + 1, 12, IRON_D)
        px(img, x, 8, STEEL_L)
    # Vent slits near the top.
    for x in range(4, 12, 2):
        rect(img, x, 4, x, 6, OUT)
        px(img, x + 1, 4, STEEL_D)
    for (x, y) in ((2, 2), (12, 2), (2, 12), (12, 12)):
        rivet(img, x, y)
    return img


def generator_bottom():
    img = plate(12, base=STEEL_D, light=STEEL, shadow=IRON_D)
    for i in range(2, 14):
        px(img, i, i, IRON_D)
        px(img, 15 - i, i, IRON_D)
    for (x, y) in ((2, 2), (12, 2), (2, 12), (12, 12)):
        rivet(img, x, y)
    return img


def grille(img, glow):
    """A round vent in the middle of a top plate; glow is None (cold) or a palette (hot)."""
    cx, cy = 7.5, 7.5
    for y in range(16):
        for x in range(16):
            d = math.hypot(x - cx, y - cy)
            if 4.6 < d <= 5.6:
                px(img, x, y, STEEL_H if (x < cx and y < cy) else STEEL_D)
            elif d <= 4.6:
                slot = (y % 2 == 0)
                if glow is None:
                    px(img, x, y, OUT if slot else IRON_D)
                else:
                    heat = 1 - d / 4.6
                    px(img, x, y, glow[min(4, int((1 - heat) * 3.2))] if slot else mix(glow[3], OUT, 0.5))


def generator_top(glow=None, tint=None):
    img = plate(13)
    if tint is not None:
        # Heat-tinted plate around the vent.
        for y in range(1, 15):
            for x in range(1, 15):
                d = math.hypot(x - 7.5, y - 7.5)
                if d < 7.5:
                    img.putpixel((x, y), mix(img.getpixel((x, y)), tint, 0.55 * (1 - d / 7.5)))
    grille(img, glow)
    for (x, y) in ((1, 1), (13, 1), (1, 13), (13, 13)):
        rivet(img, x, y)
    return img


def generator_front(fire, frame_no, hot_rim=False, lamp=None):
    img = plate(14)
    # Firebox door.
    rim_l, rim_d = (HOT[2], HOT[4]) if hot_rim else (STEEL_H, IRON_D)
    rect(img, 3, 4, 12, 12, COAL)
    frame(img, 2, 3, 13, 13, OUT)
    bevel(img, 3, 4, 12, 12, rim_l, rim_d)
    if fire is not None:
        rnd = random.Random(100 + frame_no)
        for x in range(4, 12):
            height = 3 + rnd.randint(0, 4) + (2 if 6 <= x <= 9 else 0)
            for k in range(height):
                y = 11 - k
                if y < 5:
                    break
                level = min(4, int(k / height * 4.5))
                px(img, x, y, fire[level] if k < height - 1 else fire[3])
        # Embers glowing on the bed.
        for x in range(4, 12):
            px(img, x, 11, fire[rnd.randint(1, 2)])
    else:
        # Cold coals.
        rnd = random.Random(7)
        for x in range(4, 12):
            px(img, x, 11, hexc("3A2A22") if rnd.random() < 0.5 else hexc("4E3428"))
            if rnd.random() < 0.4:
                px(img, x, 10, hexc("2E221C"))
    # Grate bars over the opening.
    for x in (5, 8, 11):
        for y in range(5, 12):
            px(img, x, y, IRON if fire is None else mix(IRON, fire[3], 0.35))
    rect(img, 4, 7, 11, 7, IRON_D if fire is None else mix(IRON_D, fire[3], 0.3))
    # Handle and status lamp.
    rect(img, 6, 1, 9, 1, IRON_D)
    px(img, 6, 2, IRON_D)
    px(img, 9, 2, IRON_D)
    lamp = lamp or hexc("1F3A1F")
    px(img, 13, 14, lamp)
    px(img, 12, 14, mix(lamp, OUT, 0.4))
    rivet(img, 1, 1)
    rivet(img, 13, 1)
    return img


# --- Upgrades ------------------------------------------------------------------------------------------------------

def mount():
    """The mounting plate every upgrade puts against the generator (the slab's bottom face)."""
    img = plate(21, base=IRON, light=STEEL, shadow=IRON_D, highlight=STEEL_L)
    rect(img, 5, 5, 10, 10, STEEL_D)
    frame(img, 5, 5, 10, 10, OUT)
    bevel(img, 6, 6, 9, 9, STEEL, IRON_D)
    for (x, y) in ((2, 2), (12, 2), (2, 12), (12, 12)):
        px(img, x, y, OUT)
        px(img, x + 1, y, IRON_D)
        px(img, x, y + 1, IRON_D)
    return img


def slab_side(body, light, dark, accent=None, seed=0, detail=None):
    """A slab side: rows 8-15 are the visible half (8 the outer edge, 15 against the generator); rows 0-7 repeat it."""
    half = new(16, 8, body)
    speckle(half, 0, 1, 15, 6, body, seed, amount=0.14)
    for x in range(16):
        px(half, x, 0, light)
        px(half, x, 7, OUT)
        px(half, x, 6, dark)
    px(half, 0, 1, OUT)
    px(half, 15, 1, OUT)
    for y in range(8):
        px(half, 0, y, OUT)
        px(half, 15, y, OUT)
    if accent is not None:
        for x in range(1, 15):
            px(half, x, 3, accent[0])
            px(half, x, 4, accent[1])
    if detail:
        detail(half)
    img = new(16, 16)
    img.paste(half, (0, 0))
    img.paste(half, (0, 8))
    return img


def water_cooler_top():
    img = new(16, 16, COP)
    frame(img, 0, 0, 15, 15, OUT)
    bevel(img, 1, 1, 14, 14, COP_H, COP_D)
    # Radiator fins.
    for y in range(3, 13):
        for x in range(2, 14):
            px(img, x, y, COP_L if y % 2 else COP_D)
    # Water window.
    rect(img, 5, 5, 10, 10, WATER[1])
    frame(img, 4, 4, 11, 11, OUT)
    for (x, y) in ((5, 5), (6, 5), (5, 6)):
        px(img, x, y, WATER[4])
    rect(img, 7, 8, 10, 10, WATER[0])
    px(img, 8, 7, WATER[3])
    px(img, 9, 9, WATER[2])
    for (x, y) in ((1, 1), (13, 1), (1, 13), (13, 13)):
        px(img, x, y, COP_H)
        px(img, x + 1, y + 1, COP_D)
    return img


def water_cooler_side():
    def detail(h):
        for x in (3, 12):
            px(h, x, 2, COP_H)
            px(h, x, 5, COP_D)
        rect(h, 6, 2, 9, 5, WATER[1])
        px(h, 6, 2, WATER[4])
        px(h, 9, 5, WATER[0])
    return slab_side(COP, COP_H, COP_D, seed=31, detail=detail)


def super_charger_top():
    img = new(16, 16, IRON_D)
    frame(img, 0, 0, 15, 15, OUT)
    bevel(img, 1, 1, 14, 14, IRON, OUT)
    cx, cy = 7.5, 7.5
    for y in range(16):
        for x in range(16):
            d = math.hypot(x - cx, y - cy)
            if 4.4 <= d < 6.6:
                # Copper coil windings: bright and dark turns around the ring.
                ang = math.atan2(y - cy, x - cx)
                turn = int((ang + math.pi) / (2 * math.pi) * 18) % 2
                c = COP_H if turn and d < 5.5 else COP_L if turn else COP_D
                px(img, x, y, c)
            elif d < 4.4:
                px(img, x, y, IRON)
    # Redstone core.
    for y in range(16):
        for x in range(16):
            d = math.hypot(x - cx, y - cy)
            if d < 2.9:
                px(img, x, y, RED[int(min(4, (2.9 - d) * 1.6))])
    px(img, 7, 6, RED[4])
    # Lightning bolt hint on the rim.
    for (x, y) in ((2, 2), (13, 2), (2, 13), (13, 13)):
        px(img, x, y, RED[2])
    return img


def super_charger_side():
    def detail(h):
        for x in range(1, 15):
            px(h, x, 3, RED[3] if x % 3 else RED[4])
            px(h, x, 4, RED[1])
        for x in (2, 13):
            rect(h, x, 1, x, 5, COP)
            px(h, x, 1, COP_H)
    return slab_side(IRON, STEEL, IRON_D, seed=41, detail=detail)


def exhaust_top(angle, active):
    img = new(16, 16, IRON)
    frame(img, 0, 0, 15, 15, OUT)
    bevel(img, 1, 1, 14, 14, STEEL, IRON_D)
    cx, cy = 7.5, 7.5
    for y in range(16):
        for x in range(16):
            d = math.hypot(x - cx, y - cy)
            if d <= 6.3:
                px(img, x, y, COAL if not active else hexc("2A1A12"))
            if 6.3 < d <= 7.0:
                px(img, x, y, STEEL_H if (x < cx and y < cy) else IRON_D)
    # Four blades, each a short sweep, at the given angle.
    for b in range(4):
        base = angle + b * math.pi / 2
        for r10 in range(15, 60):
            r = r10 / 10.0
            for w in (-0.32, -0.16, 0.0, 0.16, 0.32):
                a = base + w * (1.2 - r / 7.0) + r * 0.08
                x = int(round(cx + math.cos(a) * r))
                y = int(round(cy + math.sin(a) * r))
                shade = STEEL_H if w < 0 else STEEL_L if w == 0 else STEEL
                if active:
                    shade = mix(shade, hexc("FF9A24"), 0.12)
                px(img, x, y, shade)
    # Hub.
    rect(img, 7, 7, 8, 8, STEEL_D)
    px(img, 7, 7, STEEL_H)
    # Grille bars across the front.
    for y in (4, 8, 11):
        for x in range(2, 14):
            if math.hypot(x - cx, y - cy) <= 6.3:
                px(img, x, y, mix(img.getpixel((x, y)), OUT, 0.55))
    return img


def exhaust_side():
    def detail(h):
        for x in range(2, 14, 2):
            rect(h, x, 2, x, 5, OUT)
            px(h, x + 1, 2, STEEL_L)
    return slab_side(IRON, STEEL, IRON_D, seed=51, detail=detail)


# --- Windows -------------------------------------------------------------------------------------------------------

BG = hexc("3B3531")
BG_L = hexc("5C544D")
BG_D = hexc("231F1C")
SLOT_BG = hexc("1C1816")
SLOT_L = hexc("6A6158")
SCREEN = hexc("0F160E")
SCREEN_EDGE = hexc("2C3A2A")


def window(w, h, seed):
    img = new(256, 256)
    rect(img, 0, 0, w - 1, h - 1, BG)
    speckle(img, 3, 3, w - 4, h - 4, BG, seed, amount=0.06)
    frame(img, 0, 0, w - 1, h - 1, OUT)
    bevel(img, 1, 1, w - 2, h - 2, BG_L, BG_D)
    bevel(img, 2, 2, w - 3, h - 3, mix(BG, BG_L, 0.5), mix(BG, BG_D, 0.5))
    # Corner bolts.
    for (x, y) in ((4, 4), (w - 6, 4), (4, h - 6), (w - 6, h - 6)):
        px(img, x, y, BG_L)
        px(img, x + 1, y + 1, BG_D)
    return img


def slot(img, x, y, size=18):
    """A slot whose item sits at (x+1, y+1)."""
    rect(img, x, y, x + size - 1, y + size - 1, SLOT_BG)
    for i in range(size):
        px(img, x + i, y, BG_D)
        px(img, x, y + i, BG_D)
        px(img, x + i, y + size - 1, SLOT_L)
        px(img, x + size - 1, y + i, SLOT_L)


def screen_panel(img, x, y, w, h):
    rect(img, x, y, x + w - 1, y + h - 1, SCREEN)
    frame(img, x - 1, y - 1, x + w, y + h, SCREEN_EDGE)
    for yy in range(y, y + h, 2):
        for xx in range(x, x + w):
            px(img, xx, yy, mix(SCREEN, hexc("1A2418"), 0.5))
    frame(img, x - 2, y - 2, x + w + 1, y + h + 1, BG_D)


def flame(size, palette, seed):
    img = new(size, size)
    rnd = random.Random(seed)
    cx = (size - 1) / 2
    for y in range(size):
        t = y / (size - 1)  # 0 top, 1 bottom
        half = (0.15 + 0.85 * math.sin(min(1.0, t * 1.15) * math.pi / 2)) * size / 2.2
        half += rnd.uniform(-0.6, 0.6) * (1 - t)
        for x in range(size):
            d = abs(x - cx)
            if d <= half:
                core = 1 - d / max(half, 0.5)
                level = 4 - int(min(4, (core * 0.6 + t * 0.5) * 4.2))
                px(img, x, y, palette[max(0, min(4, level))])
    return img


def warning_icon(lit):
    img = new(9, 9)
    edge = hexc("FFD45A") if lit else hexc("4A3A2A")
    fill = hexc("E8341C") if lit else hexc("2A201A")
    for y in range(9):
        half = y / 2.0
        for x in range(9):
            if abs(x - 4) <= half:
                px(img, x, y, fill)
                if abs(x - 4) > half - 1 or y == 8:
                    px(img, x, y, edge)
    mark = hexc("FFFFFF") if lit else hexc("5A4A3A")
    for y in (3, 4, 5):
        px(img, 4, y, mark)
    px(img, 4, 7, mark)
    return img


def icon_cooler():
    img = new(8, 8)
    for y in range(8):
        for x in range(8):
            d = math.hypot(x - 3.5, y - 4.6)
            if d < 2.9 or (y < 4 and abs(x - 3.5) < (y + 0.5) * 0.75):
                px(img, x, y, WATER[2])
    px(img, 2, 4, WATER[4])
    px(img, 2, 5, WATER[3])
    for x in range(1, 7):
        if img.getpixel((x, 7))[3]:
            px(img, x, 7, WATER[0])
    return img


def icon_charger():
    img = new(8, 8)
    bolt = [(5, 0), (4, 1), (3, 2), (2, 3), (3, 3), (4, 3), (5, 3), (4, 4), (3, 5), (2, 6), (1, 7), (4, 0), (6, 0), (5, 1), (3, 4)]
    for (x, y) in bolt:
        px(img, x, y, RED[3])
    for (x, y) in ((5, 0), (4, 1), (3, 2)):
        px(img, x, y, RED[4])
    return img


def icon_exhaust():
    img = new(8, 8)
    for y in range(8):
        for x in range(8):
            d = math.hypot(x - 3.5, y - 3.5)
            if 3.0 < d <= 3.9:
                px(img, x, y, STEEL_L)
    for b in range(4):
        a = b * math.pi / 2 + 0.5
        for r in (1.0, 1.7, 2.4):
            px(img, int(round(3.5 + math.cos(a) * r)), int(round(3.5 + math.sin(a) * r)), STEEL_H)
    px(img, 3, 3, STEEL_D)
    px(img, 4, 4, STEEL_D)
    return img


def generator_window():
    w, h = 176, 180
    img = window(w, h, 61)
    # Fuel and container slots, with the empty flame between them.
    slot(img, 25, 19)
    slot(img, 25, 57)
    empty = flame(14, [hexc("3A2E26")] * 2 + [hexc("2E241E")] * 3, 3)
    img.alpha_composite(empty, (28, 40))
    # FE bar.
    frame(img, 50, 17, 65, 78, OUT)
    rect(img, 51, 18, 64, 77, hexc("1A0E0E"))
    for y in range(21, 78, 4):
        for x in range(51, 65):
            px(img, x, y, hexc("241414"))
    bevel(img, 49, 16, 66, 79, BG_D, BG_L)
    # Temperature gauge.
    frame(img, 70, 17, 81, 78, OUT)
    rect(img, 71, 18, 80, 77, DARK)
    bevel(img, 69, 16, 82, 79, BG_D, BG_L)
    # Readout screen.
    screen_panel(img, 88, 17, 80, 62)
    img.alpha_composite(warning_icon(False), (157, 19))
    # Divider over the upgrade row.
    for x in range(89, 167):
        px(img, x, 66, SCREEN_EDGE)
    # Player inventory.
    for r in range(3):
        for c in range(9):
            slot(img, 7 + c * 18, 97 + r * 18)
    for c in range(9):
        slot(img, 7 + c * 18, 155)

    # Sprites.
    for i in range(3):
        img.alpha_composite(flame(14, FIRE, 10 + i), (176 + i * 14, 0))
    # FE fill: red bars with a bright edge and a notch every 4 pixels.
    for y in range(60):
        for x in range(14):
            c = RED[2] if 3 <= x <= 10 else RED[1]
            if x in (1, 2):
                c = RED[3]
            if x in (0, 13):
                c = RED[0]
            if (y + 3) % 4 == 0:
                c = mix(c, OUT, 0.45)
            px(img, 176 + x, 16 + y, c)
    # Glass over the temperature gauge.
    for y in range(60):
        px(img, 192 + 1, 16 + y, (255, 255, 255, 70))
        px(img, 192 + 2, 16 + y, (255, 255, 255, 28))
        px(img, 192 + 8, 16 + y, (255, 255, 255, 22))
    img.alpha_composite(warning_icon(True), (176, 78))
    img.alpha_composite(icon_cooler(), (176, 90))
    img.alpha_composite(icon_charger(), (184, 90))
    img.alpha_composite(icon_exhaust(), (192, 90))
    img.alpha_composite(icon_boiler(), (200, 90))
    save(img, GUI, "thermal_generator")


def cooler_window():
    w, h = 176, 108
    img = window(w, h, 71)
    # Tank.
    frame(img, 9, 17, 34, 98, OUT)
    rect(img, 10, 18, 33, 97, hexc("0C1420"))
    bevel(img, 8, 16, 35, 99, BG_D, BG_L)
    for y in range(28, 98, 10):
        for x in (31, 32, 33):
            px(img, x, y, hexc("2A3A50"))
    screen_panel(img, 43, 18, 124, 83)
    # Cooling lamp, dark.
    rect(img, 157, 20, 164, 27, hexc("0E1A26"))
    frame(img, 157, 20, 164, 27, SCREEN_EDGE)
    # Water sprite, with bubbles.
    rnd = random.Random(5)
    for y in range(80):
        for x in range(24):
            c = WATER[1] if 3 <= x <= 20 else WATER[0]
            if x in (4, 5):
                c = WATER[2]
            px(img, 176 + x, y, c)
    for _ in range(14):
        bx, by = rnd.randint(6, 19), rnd.randint(4, 76)
        px(img, 176 + bx, by, WATER[3])
        px(img, 176 + bx + 1, by - 1, WATER[4])
    # Shimmer: four frames of the surface line.
    for f in range(4):
        for x in range(24):
            px(img, 176 + x, 82 + f * 2, WATER[4] if (x + f * 3) % 6 < 3 else WATER[3])
            px(img, 176 + x, 83 + f * 2, WATER[3] if (x + f * 3) % 6 < 2 else WATER[2])
    # Lamp lit.
    lamp = new(8, 8)
    rect(lamp, 0, 0, 7, 7, hexc("123C66"))
    frame(lamp, 0, 0, 7, 7, SCREEN_EDGE)
    img.alpha_composite(lamp, (176, 92))
    img.alpha_composite(icon_cooler(), (176, 92))
    save(img, GUI, "water_cooler")


def mod_icon():
    """128x128 icon for the mod list: the generator's front, burning, scaled up."""
    front = generator_front(FIRE, 1, lamp=hexc("5FD35F"))
    img = front.resize((128, 128), Image.NEAREST)
    save(img, ROOT, "icon")


# --- Biomass Burner (same steel body as the Thermal Generator, mossy green fittings) ---------------------------------

MOSS = [hexc("2C4214"), hexc("44661E"), hexc("62902C"), hexc("86B840"), hexc("B4DC6E")]
BIO = [hexc("3A3A12"), hexc("5A5A1A"), hexc("7C7A24"), hexc("A09A34")]


def burner_side():
    img = plate(31)
    # Green feed pipe across the middle, with clamps.
    for x in range(1, 15):
        px(img, x, 9, MOSS[4] if x % 4 else MOSS[3])
        px(img, x, 10, MOSS[2])
        px(img, x, 11, MOSS[1])
    for x in (4, 11):
        rect(img, x, 8, x + 1, 12, IRON_D)
        px(img, x, 8, STEEL_L)
    # Vent slits near the top.
    for x in range(4, 12, 2):
        rect(img, x, 4, x, 6, OUT)
        px(img, x + 1, 4, STEEL_D)
    for (x, y) in ((2, 2), (12, 2), (2, 12), (12, 12)):
        rivet(img, x, y)
    return img


def burner_top():
    """A square feed hopper, Biomass inside."""
    img = plate(32)
    frame(img, 2, 2, 13, 13, OUT)
    bevel(img, 3, 3, 12, 12, STEEL_H, STEEL_D)
    rect(img, 4, 4, 11, 11, IRON)
    bevel(img, 4, 4, 11, 11, IRON_D, STEEL)
    frame(img, 5, 5, 10, 10, OUT)
    rnd = random.Random(33)
    for y in range(6, 10):
        for x in range(6, 10):
            px(img, x, y, BIO[rnd.randint(0, 3)])
    px(img, 7, 7, MOSS[3])
    px(img, 8, 8, MOSS[2])
    # Green corner brackets.
    for (x, y) in ((1, 1), (13, 1), (1, 13), (13, 13)):
        px(img, x, y, MOSS[3])
        px(img, x + 1, y, MOSS[2])
        px(img, x, y + 1, MOSS[2])
        px(img, x + 1, y + 1, MOSS[1])
    return img


def burner_back():
    """The FE terminal: a socket with a bolt, between two green cable clamps."""
    img = plate(34)
    rect(img, 4, 4, 11, 11, DARK)
    frame(img, 3, 3, 12, 12, OUT)
    bevel(img, 4, 4, 11, 11, COP_L, COP_D)
    bolt = [(8, 5), (9, 5), (7, 6), (8, 6), (6, 7), (7, 7), (8, 7), (9, 7), (8, 8), (7, 9), (8, 9), (6, 10), (7, 10)]
    for (x, y) in bolt:
        px(img, x, y, RED[3])
    px(img, 8, 5, RED[4])
    for y in (2, 13):
        rect(img, 5, y, 10, y, MOSS[2])
        px(img, 5, y, MOSS[3])
        px(img, 10, y, MOSS[1])
    for (x, y) in ((1, 1), (13, 1), (1, 13), (13, 13)):
        rivet(img, x, y)
    return img


def burner_front(fire, frame_no, lamp=None, hot_rim=False):
    """A firebox like the Thermal Generator's, with a green rim (red-hot when overheated) and Biomass on the bed."""
    img = plate(35)
    rect(img, 3, 4, 12, 12, COAL)
    frame(img, 2, 3, 13, 13, OUT)
    bevel(img, 3, 4, 12, 12, *((HOT[2], HOT[4]) if hot_rim else (MOSS[3], MOSS[1])))
    rnd = random.Random(200 + frame_no)
    if fire is not None:
        for x in range(4, 12):
            height = 2 + rnd.randint(0, 3) + (2 if 6 <= x <= 9 else 0)
            for k in range(height):
                y = 10 - k
                if y < 5:
                    break
                level = min(4, int(k / height * 4.5))
                px(img, x, y, fire[level] if k < height - 1 else fire[3])
    # The Biomass bed: olive clumps, glowing at the edges while lit.
    bed = random.Random(9)
    for x in range(4, 12):
        c = BIO[bed.randint(1, 3)]
        px(img, x, 11, mix(c, fire[2], 0.45) if fire is not None and rnd.random() < 0.5 else c)
        if bed.random() < 0.5:
            px(img, x, 10, BIO[bed.randint(0, 2)] if fire is None else mix(BIO[2], fire[1], 0.3))
    # Grate bars.
    for x in (5, 8, 11):
        for y in range(5, 12):
            if img.getpixel((x, y)) == COAL or fire is not None:
                px(img, x, y, IRON if fire is None else mix(IRON, fire[3], 0.35))
    # Feed chute over the door, and the status lamp.
    rect(img, 5, 1, 10, 2, IRON_D)
    rect(img, 6, 1, 9, 1, MOSS[2])
    px(img, 6, 1, MOSS[3])
    lamp = lamp or hexc("1F3A1F")
    px(img, 13, 14, lamp)
    px(img, 12, 14, mix(lamp, OUT, 0.4))
    rivet(img, 1, 1)
    rivet(img, 13, 1)
    return img


def biomass_burner():
    save(burner_side(), BLOCK, "biomass_burner_side")
    save(generator_bottom(), BLOCK, "biomass_burner_bottom")
    save(burner_top(), BLOCK, "biomass_burner_top")
    save(burner_back(), BLOCK, "biomass_burner_back")
    save(burner_front(None, 0), BLOCK, "biomass_burner_front")
    save(strip([burner_front(FIRE, i, lamp=hexc("5FD35F")) for i in range(3)]), BLOCK, "biomass_burner_front_on")
    mcmeta(BLOCK, "biomass_burner_front_on", 4)
    save(strip([burner_front(HOT, 10 + i, lamp=hexc("FF3A1A") if i % 2 == 0 else hexc("6A1A10"), hot_rim=True) for i in range(4)]),
         BLOCK, "biomass_burner_front_overheated")
    mcmeta(BLOCK, "biomass_burner_front_overheated", 3)


# --- Steam, Boiler and Steam Turbine -----------------------------------------------------------------------------

STEAM_C = [hexc("C8CCD2", 150), hexc("DDE1E6", 175), hexc("EEF1F4", 200), hexc("FFFFFF", 220)]


def steam_frames(seed, n=8):
    """Soft drifting steam: light grey blobs over a pale haze, shifting up two pixels a frame."""
    rnd = random.Random(seed)
    base = new(16, 16)
    for y in range(16):
        for x in range(16):
            base.putpixel((x, y), STEAM_C[0])
    for _ in range(10):
        cx, cy, r = rnd.uniform(0, 16), rnd.uniform(0, 16), rnd.uniform(1.5, 3.5)
        for y in range(16):
            for x in range(16):
                for dx in (-16, 0, 16):
                    for dy in (-16, 0, 16):
                        d = math.hypot(x - cx + dx, y - cy + dy)
                        if d < r:
                            level = 3 if d < r * 0.4 else 2 if d < r * 0.7 else 1
                            if STEAM_C.index(base.getpixel((x, y))) < level:
                                base.putpixel((x, y), STEAM_C[level])
    frames = []
    for f in range(n):
        img = new(16, 16)
        for y in range(16):
            for x in range(16):
                img.putpixel((x, y), base.getpixel((x, (y + f * 2) % 16)))
        frames.append(img)
    return frames


def copper_plate(seed):
    """The Boiler's copper body: a copper plate with a steel band top and bottom and rivets on the bands."""
    img = plate(seed, base=COP, light=COP_L, shadow=COP_D, highlight=COP_H)
    for y in (3, 12):
        for x in range(1, 15):
            px(img, x, y, STEEL_L if y == 3 else STEEL)
        px(img, 1, y, STEEL_H)
        for x in (3, 7, 12):
            px(img, x, y, STEEL_H)
    return img


def boiler_side(level):
    """Copper body with a round pressure gauge; the needle shows the steam (level 0-3)."""
    img = copper_plate(41)
    cx, cy = 7.5, 7.5
    for y in range(16):
        for x in range(16):
            d = math.hypot(x - cx, y - cy)
            if 3.2 < d <= 4.2:
                px(img, x, y, STEEL_H if x < cx and y < cy else STEEL_D)
            elif d <= 3.2:
                px(img, x, y, hexc("EDE6D6"))
    for (x, y) in ((9, 5), (10, 6), (10, 7)):
        px(img, x, y, RED[2])
    angle = math.radians(-130 + level * (260 / 3))  # 0 = pointing up
    for t in (0.0, 0.8, 1.6, 2.4):
        px(img, int(round(cx + math.sin(angle) * t)), int(round(cy - math.cos(angle) * t)), hexc("201812"))
    px(img, 7, 7, hexc("7A6A52"))
    px(img, 8, 8, hexc("7A6A52"))
    return img


def boiler_front(level, boiling, frame_no=0):
    """Copper body with a tall sight glass showing the water (level 0-4), bubbling while it boils."""
    img = copper_plate(42)
    rect(img, 5, 2, 10, 13, STEEL_D)
    frame(img, 5, 2, 10, 13, OUT)
    bevel(img, 6, 3, 9, 12, STEEL_H, IRON_D)
    rect(img, 7, 4, 8, 11, hexc("1A2430"))
    top = 12 - round(level * 8 / 4)
    for y in range(top, 12):
        for x in (7, 8):
            px(img, x, y, WATER[2] if x == 7 else WATER[1])
    if level > 0:
        px(img, 7, top, WATER[4])
        px(img, 8, top, WATER[3])
    if boiling and level > 0:
        rnd = random.Random(300 + frame_no)
        for _ in range(3):
            y = rnd.randint(top, 11)
            px(img, rnd.choice((7, 8)), y, hexc("E8F4FF"))
    px(img, 7, 4, hexc("4A5A70"))
    return img


def boiler_top():
    img = plate(43)
    cx, cy = 7.5, 7.5
    for y in range(16):
        for x in range(16):
            d = math.hypot(x - cx, y - cy)
            if 3.0 < d <= 4.6:
                px(img, x, y, COP_H if x < cx and y < cy else COP if d < 4 else COP_D)
            elif d <= 3.0:
                px(img, x, y, DARK if d > 1.6 else hexc("3A3A40"))
    for (x, y) in ((2, 2), (12, 2), (2, 12), (12, 12)):
        rivet(img, x, y)
    return img


def boiler_back():
    """The heat-exchanger plate that sits against the generator: copper fins between steel rails."""
    img = plate(44, base=IRON, light=STEEL, shadow=IRON_D, highlight=STEEL_L)
    for x in range(3, 13, 2):
        for y in range(3, 13):
            px(img, x, y, COP_L if y == 3 else COP if y < 12 else COP_D)
    for (x, y) in ((1, 1), (13, 1), (1, 13), (13, 13)):
        rivet(img, x, y)
    return img


def turbine_casing():
    img = plate(51)
    for y in (4, 11):
        for x in range(1, 15):
            px(img, x, y, STEEL_H if y == 4 else STEEL_D)
        for x in (3, 8, 12):
            px(img, x, y, STEEL_H)
    return img


def turbine_grille():
    """The front window: a steel frame and bars, transparent between them (the rotor shows through)."""
    img = new(16, 16)
    frame(img, 0, 0, 15, 15, OUT)
    bevel(img, 1, 1, 14, 14, STEEL_L, STEEL_D)
    for x in (5, 10):
        for y in range(2, 14):
            px(img, x, y, STEEL if y % 4 else STEEL_L)
    return img


def turbine_fins():
    img = plate(52, base=IRON, light=STEEL, shadow=IRON_D, highlight=STEEL_L)
    for x in range(2, 14, 2):
        for y in range(2, 14):
            px(img, x, y, STEEL_L if y == 2 else STEEL)
            px(img, x + 1, y, OUT if y > 2 else IRON_D)
    return img


def turbine_terminal():
    img = plate(53)
    rect(img, 4, 4, 11, 11, DARK)
    frame(img, 3, 3, 12, 12, OUT)
    bevel(img, 4, 4, 11, 11, COP_L, COP_D)
    for (x, y) in [(8, 5), (9, 5), (7, 6), (8, 6), (6, 7), (7, 7), (8, 7), (9, 7), (8, 8), (7, 9), (8, 9), (6, 10), (7, 10)]:
        px(img, x, y, RED[3])
    for (x, y) in ((1, 1), (13, 1), (1, 13), (13, 13)):
        rivet(img, x, y)
    return img


def turbine_base():
    img = plate(54, base=STEEL_D, light=STEEL, shadow=IRON_D)
    for (x, y) in ((2, 2), (12, 2), (2, 12), (12, 12)):
        rivet(img, x, y)
    return img


def turbine_inlet():
    """The bottom: the steam inlet's copper collar."""
    img = turbine_base()
    cx, cy = 7.5, 7.5
    for y in range(16):
        for x in range(16):
            d = math.hypot(x - cx, y - cy)
            if 2.6 < d <= 4.2:
                px(img, x, y, COP_L if x < cx else COP)
            elif d <= 2.6:
                px(img, x, y, DARK)
    return img


def turbine_stack():
    img = new(16, 16, IRON)
    speckle(img, 0, 0, 15, 15, IRON, 55, amount=0.2)
    for y in (1, 8, 14):
        for x in range(16):
            px(img, x, y, STEEL_L)
            px(img, x, y + 1, IRON_D)
    return img


def turbine_stack_top():
    img = new(16, 16, IRON)
    frame(img, 0, 0, 15, 15, STEEL_L)
    rect(img, 2, 2, 13, 13, DARK)
    return img


def turbine_inside():
    img = new(16, 16, hexc("1E2026"))
    speckle(img, 0, 0, 15, 15, hexc("1E2026"), 56, amount=0.15)
    return img


def rotor_blade():
    img = new(16, 16, STEEL_L)
    speckle(img, 0, 0, 15, 15, STEEL_L, 57, amount=0.25, light=STEEL_H)
    for y in range(16):
        px(img, 0, y, STEEL_H)
        px(img, 15, y, STEEL_D)
    return img


def rotor_hub():
    img = new(16, 16, COP)
    speckle(img, 0, 0, 15, 15, COP, 58, amount=0.3, light=COP_L, dark=COP_D)
    cx, cy = 7.5, 7.5
    for y in range(16):
        for x in range(16):
            if math.hypot(x - cx, y - cy) < 2.5:
                px(img, x, y, STEEL_H)
    return img


def icon_boiler():
    img = new(8, 8)
    rect(img, 1, 2, 6, 7, COP)
    rect(img, 1, 2, 1, 7, COP_L)
    rect(img, 6, 2, 6, 7, COP_D)
    rect(img, 3, 3, 4, 6, WATER[2])
    for (x, y) in ((2, 0), (4, 1), (5, 0)):
        px(img, x, y, hexc("EEF1F4"))
    return img


def steam_and_boiler():
    save(strip(steam_frames(61)), BLOCK, "steam_still")
    mcmeta(BLOCK, "steam_still", 3, interpolate=True)
    save(strip(steam_frames(62)), BLOCK, "steam_flow")
    mcmeta(BLOCK, "steam_flow", 2, interpolate=True)
    for level in range(4):
        save(boiler_side(level), BLOCK, "boiler_side_%d" % level)
    for level in range(5):
        save(boiler_front(level, False), BLOCK, "boiler_front_%d" % level)
        if level > 0:
            save(strip([boiler_front(level, True, f) for f in range(4)]), BLOCK, "boiler_front_%d_boiling" % level)
            mcmeta(BLOCK, "boiler_front_%d_boiling" % level, 3)
    save(boiler_top(), BLOCK, "boiler_top")
    save(generator_bottom(), BLOCK, "boiler_bottom")
    save(boiler_back(), BLOCK, "boiler_back")
    save(turbine_casing(), BLOCK, "steam_turbine_casing")
    save(turbine_grille(), BLOCK, "steam_turbine_grille")
    save(turbine_fins(), BLOCK, "steam_turbine_fins")
    save(turbine_terminal(), BLOCK, "steam_turbine_terminal")
    save(turbine_base(), BLOCK, "steam_turbine_base")
    save(turbine_inlet(), BLOCK, "steam_turbine_inlet")
    save(turbine_stack(), BLOCK, "steam_turbine_stack")
    save(turbine_stack_top(), BLOCK, "steam_turbine_stack_top")
    save(turbine_inside(), BLOCK, "steam_turbine_inside")
    save(rotor_blade(), BLOCK, "steam_turbine_blade")
    save(rotor_hub(), BLOCK, "steam_turbine_hub")


def gauge(img, x0, y0, w, h, bg, notch):
    frame(img, x0, y0, x0 + w + 1, y0 + h + 1, OUT)
    rect(img, x0 + 1, y0 + 1, x0 + w, y0 + h, bg)
    for y in range(y0 + 4, y0 + h + 1, 4):
        for x in range(x0 + 1, x0 + w + 1):
            px(img, x, y, notch)
    bevel(img, x0 - 1, y0 - 1, x0 + w + 2, y0 + h + 2, BG_D, BG_L)


def fill_sprite(img, u, v, w, h, pal):
    """A vertical bar fill: a bright left edge, dark sides, a notch every 4 pixels."""
    for y in range(h):
        for x in range(w):
            c = pal[2] if 3 <= x <= w - 4 else pal[1]
            if x in (1, 2):
                c = pal[3]
            if x in (0, w - 1):
                c = pal[0]
            if (y + 3) % 4 == 0:
                c = mix(c, OUT, 0.35)
            px(img, u + x, v + y, c)


STEAM_FILL = [hexc("8E95A2"), hexc("C8CCD2"), hexc("E6E9ED"), hexc("FFFFFF")]


def boiler_window():
    w, h = 176, 180
    img = window(w, h, 81)
    slot(img, 25, 19)
    slot(img, 25, 57)
    # Arrow between the slots: the bucket empties down.
    for y in range(40, 51):
        px(img, 33, y, BG_L)
        px(img, 34, y, BG_L)
    for i in range(4):
        rect(img, 30 + i, 47 + i, 37 - i, 47 + i, BG_L)
    gauge(img, 50, 17, 14, 60, hexc("0C1420"), hexc("162438"))  # water
    gauge(img, 70, 17, 10, 60, hexc("1A1C22"), hexc("262A32"))  # steam
    screen_panel(img, 88, 17, 80, 62)
    for x in range(89, 167):
        px(img, x, 64, SCREEN_EDGE)
    for r in range(3):
        for c in range(9):
            slot(img, 7 + c * 18, 97 + r * 18)
    for c in range(9):
        slot(img, 7 + c * 18, 155)
    fill_sprite(img, 176, 16, 14, 60, WATER)
    fill_sprite(img, 192, 16, 10, 60, STEAM_FILL)
    save(img, GUI, "boiler")


def turbine_window():
    w, h = 216, 100
    img = window(w, h, 91)
    gauge(img, 10, 17, 10, 70, hexc("1A1C22"), hexc("262A32"))  # steam
    # The rotor-speed dial: a steel bezel round a cream face with 11 ticks, red past 90%.
    cx, cy, r = 62.5, 52.5, 30
    for y in range(int(cy - r - 3), int(cy + r + 4)):
        for x in range(int(cx - r - 3), int(cx + r + 4)):
            d = math.hypot(x - cx, y - cy)
            if r < d <= r + 2.2:
                px(img, x, y, STEEL_H if (x < cx and y < cy) else STEEL_D)
            elif r + 2.2 < d <= r + 3.2:
                px(img, x, y, OUT)
            elif d <= r:
                px(img, x, y, hexc("EDE6D6"))
    for i in range(11):
        a = math.radians(-135 + i * 27)
        for t in range(r - 5 if i % 5 == 0 else r - 3, r):
            px(img, int(round(cx + math.sin(a) * t)), int(round(cy - math.cos(a) * t)), RED[2] if i >= 9 else hexc("3A3228"))
    for i in range(30):
        a = math.radians(-135 + 243 + i * 0.9)
        px(img, int(round(cx + math.sin(a) * (r - 2))), int(round(cy - math.cos(a) * (r - 2))), RED[2])
    rect(img, int(cx) - 1, int(cy) - 1, int(cx) + 1, int(cy) + 1, hexc("3A3228"))
    gauge(img, 102, 17, 14, 70, hexc("1A0E0E"), hexc("241414"))  # FE
    screen_panel(img, 126, 17, 82, 72)
    fill_sprite(img, 0, 110, 10, 70, STEAM_FILL)
    fill_sprite(img, 16, 110, 14, 70, RED)
    save(img, GUI, "steam_turbine")


def burner_window():
    """The Biomass Burner's window: the Thermal Generator's layout (slot, flame, FE bar, temperature gauge, readout)."""
    w, h = 176, 180
    img = window(w, h, 71)
    # Biomass slot, a green hopper lip above it, the empty flame below.
    slot(img, 25, 21)
    rect(img, 24, 18, 43, 19, MOSS[1])
    rect(img, 24, 18, 43, 18, MOSS[3])
    px(img, 24, 19, MOSS[2])
    px(img, 43, 19, MOSS[0])
    empty = flame(14, [hexc("3A2E26")] * 2 + [hexc("2E241E")] * 3, 3)
    img.alpha_composite(empty, (28, 45))
    # FE bar.
    frame(img, 50, 17, 65, 78, OUT)
    rect(img, 51, 18, 64, 77, hexc("1A0E0E"))
    for y in range(21, 78, 4):
        for x in range(51, 65):
            px(img, x, y, hexc("241414"))
    bevel(img, 49, 16, 66, 79, BG_D, BG_L)
    # Temperature gauge.
    frame(img, 70, 17, 81, 78, OUT)
    rect(img, 71, 18, 80, 77, DARK)
    bevel(img, 69, 16, 82, 79, BG_D, BG_L)
    # Readout screen, with a divider over the upgrade row.
    screen_panel(img, 88, 17, 80, 62)
    img.alpha_composite(warning_icon(False), (157, 19))
    for x in range(89, 167):
        px(img, x, 66, SCREEN_EDGE)
    # Player inventory.
    for r in range(3):
        for c in range(9):
            slot(img, 7 + c * 18, 97 + r * 18)
    for c in range(9):
        slot(img, 7 + c * 18, 155)
    # Sprites: flame frames, the FE fill and the gauge glass, as in the generator's window.
    for i in range(3):
        img.alpha_composite(flame(14, FIRE, 40 + i), (176 + i * 14, 0))
    for y in range(60):
        for x in range(14):
            c = RED[2] if 3 <= x <= 10 else RED[1]
            if x in (1, 2):
                c = RED[3]
            if x in (0, 13):
                c = RED[0]
            if (y + 3) % 4 == 0:
                c = mix(c, OUT, 0.45)
            px(img, 176 + x, 16 + y, c)
    for y in range(60):
        px(img, 192 + 1, 16 + y, (255, 255, 255, 70))
        px(img, 192 + 2, 16 + y, (255, 255, 255, 28))
        px(img, 192 + 8, 16 + y, (255, 255, 255, 22))
    img.alpha_composite(warning_icon(True), (176, 78))
    img.alpha_composite(icon_cooler(), (176, 90))
    img.alpha_composite(icon_charger(), (184, 90))
    img.alpha_composite(icon_exhaust(), (192, 90))
    img.alpha_composite(icon_boiler(), (200, 90))
    save(img, GUI, "biomass_burner")


def main():
    save(generator_side(), BLOCK, "thermal_generator_side")
    save(generator_bottom(), BLOCK, "thermal_generator_bottom")
    save(generator_top(), BLOCK, "thermal_generator_top")
    save(generator_top(FIRE, hexc("FF8A3A")), BLOCK, "thermal_generator_top_on")
    save(generator_top(HOT, hexc("FF3A1A")), BLOCK, "thermal_generator_top_overheated")
    save(generator_front(None, 0), BLOCK, "thermal_generator_front")
    save(strip([generator_front(FIRE, i, lamp=hexc("5FD35F")) for i in range(3)]), BLOCK, "thermal_generator_front_on")
    mcmeta(BLOCK, "thermal_generator_front_on", 4)
    save(strip([generator_front(HOT, 10 + i, hot_rim=True, lamp=hexc("FF3A1A") if i % 2 == 0 else hexc("6A1A10")) for i in range(4)]),
         BLOCK, "thermal_generator_front_overheated")
    mcmeta(BLOCK, "thermal_generator_front_overheated", 3)

    save(mount(), BLOCK, "upgrade_mount")
    save(water_cooler_top(), BLOCK, "water_cooler_top")
    save(water_cooler_side(), BLOCK, "water_cooler_side")
    save(super_charger_top(), BLOCK, "super_charger_top")
    save(super_charger_side(), BLOCK, "super_charger_side")
    save(exhaust_top(0.3, False), BLOCK, "heat_exhaust_top")
    save(strip([exhaust_top(0.3 + i * math.pi / 8, True) for i in range(4)]), BLOCK, "heat_exhaust_top_active")
    mcmeta(BLOCK, "heat_exhaust_top_active", 2)
    save(exhaust_side(), BLOCK, "heat_exhaust_side")

    biomass_burner()
    steam_and_boiler()
    generator_window()
    burner_window()
    boiler_window()
    turbine_window()
    cooler_window()
    mod_icon()


if __name__ == "__main__":
    main()
