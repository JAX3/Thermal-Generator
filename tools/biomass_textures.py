"""Derived Biomass Burner textures, made from the Biomass Burner mod's own art.

- biomass_block.png: the original block art was 572x574, which Minecraft can't use as a block texture; it is
  sampled back down to 16x16 here. Pass the original file as the first argument to redo it.
- biomass_burner_front_on.png: the front texture with its two dark burn chambers glowing, for the lit block.

Run from the repository root: python3 tools/biomass_textures.py [path/to/original/biomass_block.png]
"""
import os
import sys

from PIL import Image

BLOCK = os.path.join("src", "main", "resources", "assets", "overhaulgenerators", "textures", "block")


def lit_front():
    im = Image.open(os.path.join(BLOCK, "biomass_burner_front.png")).convert("RGBA")
    out = im.copy()
    fire = [(0x6B, 0x1A, 0x05), (0xB8, 0x3A, 0x0A), (0xF2, 0x7A, 0x12), (0xFF, 0xC2, 0x3A)]
    for y in range(im.height):
        for x in range(im.width):
            r, g, b, a = im.getpixel((x, y))
            # The burn chambers are the very dark greens (green clearly above red and blue, all low).
            if g < 0x40 and g > r and g > b:
                shade = min(3, max(0, (0x36 - g) // 9))  # darker pixel = deeper in the chamber = hotter
                out.putpixel((x, y), fire[shade] + (a,))
    out.save(os.path.join(BLOCK, "biomass_burner_front_on.png"))


def block(original):
    im = Image.open(original).convert("RGBA")
    # The original is 16x16 pixel art blown up ~36 times; take the colour at the centre of each big pixel.
    side = min(im.size)
    out = Image.new("RGBA", (16, 16))
    for y in range(16):
        for x in range(16):
            out.putpixel((x, y), im.getpixel((int((x + 0.5) * side / 16), int((y + 0.5) * side / 16))))
    out.save(os.path.join(BLOCK, "biomass_block.png"))


if __name__ == "__main__":
    if len(sys.argv) > 1:
        block(sys.argv[1])
    lit_front()
