"""Puts the pictures that were drawn (art/*.png) into the app: python tools/art.py
The title's ground (art/title.png: a snowy hill at dusk with a cabin, a sled and logs at the top, a snowman at the foot) is made smaller and written as res/drawable-nodpi/title.webp.
"""
from pathlib import Path
from PIL import Image

ROOT = Path(__file__).resolve().parent.parent
im = Image.open(ROOT / "art" / "title.png").convert("RGB").resize((800, 1200), Image.LANCZOS)
out = ROOT / "app/src/main/res/drawable-nodpi/title.webp"; out.parent.mkdir(parents=True, exist_ok=True); im.save(out, "WEBP", quality=84); print(out.name, out.stat().st_size)
