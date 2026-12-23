#!/usr/bin/env python3
"""Play assets from Roborazzi captures in /tmp/shots (CI artifact).

Phone: 1080x1920 RGB. Wear: 1:1 RGB >=384. Icon: 512 RGBA, one jar +
expiry dial on leaf green. Feature graphic: 1024x500 RGB, headline +
shelf UI crop. Headline variant: band <=15% on 01/02/04.
"""
import math, os, shutil
from PIL import Image, ImageDraw, ImageFont

SRC = "/tmp/shots"
OUT = os.path.join(os.path.dirname(__file__), "screenshots")
LEAF = (20, 83, 45)       # leaf #14532D
CREAM = (255, 248, 238)   # #FFF8EE
RIPE = (185, 74, 0)       # #B94A00, AA on cream
AMBER = (255, 196, 107)

FONT_DIR = os.path.join(os.path.dirname(__file__), "..", "..",
                        "app", "src", "main", "res", "font")
def font(size, serif=True):
    # Bundled app fonts: Newsreader (variable, set 600/opsz) + Plex Mono.
    if serif:
        f = ImageFont.truetype(os.path.join(FONT_DIR, "newsreader_var.ttf"), size)
        try:
            f.set_variation_by_axes([600, min(max(size, 18), 72)])
        except Exception:
            pass
        return f
    return ImageFont.truetype(os.path.join(FONT_DIR, "ibm_plex_mono_medium.ttf"), size)

def load(name):
    im = Image.open(os.path.join(SRC, name)).convert("RGB")
    assert im.size == (1080, 1920), (name, im.size)
    return im

PHONE = [
    ("02-home-use-first.png", "01-use-first-shelf.png"),
    ("02b-scanner.png", "02-scan-barcode.png"),
    ("03-pantry.png", "03-pantry-shelves.png"),
    ("04-shopping-list.png", "04-receipt-list.png"),
    ("05-recipes.png", "05-cook-from-pantry.png"),
    ("06-waste-log.png", "06-waste-scoreboard.png"),
    ("09-price-compare.png", "07-price-compare.png"),
    ("08-widget-watch.png", "08-widget-watch.png"),
]
HEADLINES = {
    "01-use-first-shelf.png": "Know what expires first.",
    "02-scan-barcode.png": "Scan it. Shelve it.",
    "04-receipt-list.png": "The list builds itself.",
}

def main():
    phone_dir = os.path.join(OUT, "phone"); wear_dir = os.path.join(OUT, "wear")
    var_dir = os.path.join(OUT, "headline-variant")
    for d in (phone_dir, wear_dir, var_dir):
        shutil.rmtree(d, ignore_errors=True); os.makedirs(d)

    for src, dst in PHONE:
        load(src).save(os.path.join(phone_dir, dst))

    # Headline variant: cream band top 13%, headline only, UI scaled below.
    for dst, text in HEADLINES.items():
        ui = load(dict((v, k) for k, v in PHONE)[dst])
        band = int(1920 * 0.13)
        canvas = Image.new("RGB", (1080, 1920), CREAM)
        canvas.paste(ui.resize((1080, 1920 - band)), (0, band))
        d = ImageDraw.Draw(canvas)
        f = font(64)
        tw = d.textlength(text, font=f)
        d.text(((1080 - tw) / 2, (band - 76) / 2), text, font=f, fill=LEAF)
        d.rectangle([0, band - 6, 1080, band], fill=RIPE)
        canvas.save(os.path.join(var_dir, dst))

    # Wear: crop the round watch face from the preview render, exact 1:1.
    watch = Image.open(os.path.join(SRC, "11-watch.png")).convert("RGB")
    # find non-black bounding box
    gray = watch.convert("L").point(lambda v: 255 if v > 24 else 0)
    bbox = gray.getbbox()
    side = max(bbox[2] - bbox[0], bbox[3] - bbox[1])
    cx, cy = (bbox[0] + bbox[2]) // 2, (bbox[1] + bbox[3]) // 2
    pad = side // 16
    crop = watch.crop((cx - side // 2 - pad, cy - side // 2 - pad,
                       cx - side // 2 + side + pad, cy - side // 2 + side + pad))
    if side < 384:
        crop = crop.resize((384, 384), Image.LANCZOS)
    crop.save(os.path.join(wear_dir, "01-watch-list.png"))

    # Icon: one jar + expiry dial on leaf green, RGBA full square.
    S = 512
    icon = Image.new("RGBA", (S, S), LEAF + (255,))
    d = ImageDraw.Draw(icon)
    # jar body
    d.rounded_rectangle([156, 150, 356, 430], 36, fill=CREAM)
    d.rounded_rectangle([176, 108, 336, 158], 18, fill=RIPE)       # lid
    d.rounded_rectangle([156, 300, 356, 430], 36, fill=(220, 232, 200))  # contents
    d.rectangle([156, 300, 356, 340], fill=(220, 232, 200))
    # expiry dial badge, bottom-right
    cx, cy, r = 368, 392, 86
    d.ellipse([cx - r, cy - r, cx + r, cy + r], fill=CREAM)
    d.arc([cx - r + 14, cy - r + 14, cx + r - 14, cy + r - 14],
          start=-90, end=180, fill=RIPE, width=22)
    f = font(84)
    tw = d.textlength("1", font=f)
    d.text((cx - tw / 2, cy - 52), "1", font=f, fill=LEAF)
    icon.save(os.path.join(os.path.dirname(__file__), "icon-512.png"))

    # Feature graphic: headline + shelf UI crop, center-safe.
    fg = Image.new("RGB", (1024, 500), LEAF)
    ui = load("02-home-use-first.png").crop((0, 430, 1080, 1600))
    ui = ui.resize((354, 413))
    fg.paste(ui, (620, 44))
    d = ImageDraw.Draw(fg)
    d.rounded_rectangle([620, 44, 974, 457], 24, outline=AMBER, width=4)
    f = font(72)
    d.text((56, 120), "Use first,", font=f, fill=CREAM)
    d.text((56, 210), "waste less.", font=f, fill=CREAM)
    d.rectangle([56, 330, 220, 342], fill=RIPE)
    fg.save(os.path.join(os.path.dirname(__file__), "feature-graphic-1024x500.png"))
    print("assets done")

if __name__ == "__main__":
    main()
