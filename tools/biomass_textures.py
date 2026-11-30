"""The Block of Biomass texture, from the Biomass Burner mod's own art.

The original block art is 572x574, which Minecraft can't use as a block texture. It is 16x16 pixel art blown up
~36 times, so this takes the colour at the centre of each big pixel to get the 16x16 texture back.
(The Biomass Burner itself is drawn by tools/generate_textures.py.)

Run from the repository root: python3 tools/biomass_textures.py path/to/original/biomass_block.png
"""
import os
import sys

from PIL import Image

BLOCK = os.path.join("src", "main", "resources", "assets", "overhaulgenerators", "textures", "block")


def block(original):
    im = Image.open(original).convert("RGBA")
    side = min(im.size)
    out = Image.new("RGBA", (16, 16))
    for y in range(16):
        for x in range(16):
            out.putpixel((x, y), im.getpixel((int((x + 0.5) * side / 16), int((y + 0.5) * side / 16))))
    out.save(os.path.join(BLOCK, "biomass_block.png"))


if __name__ == "__main__":
    if len(sys.argv) != 2:
        sys.exit(__doc__)
    block(sys.argv[1])
