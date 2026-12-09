#!/usr/bin/env python3
"""Compose site captures: real app pixels, presented in a desktop frame.

The application image is the app's own snapshot of its live scene, so nothing in it is drawn here.
What this script draws is the world around it: the desktop backdrop, the window frame, the title bar
and the window controls. That is the same thing a product page does when it shows a window; it is not
a claim that the operating system produced the frame.

Usage: site-shots.py <app.png> <out.png> [--title TEXT] [--frame windows|none] [--backdrop dark]
"""
import sys
from PIL import Image, ImageChops, ImageDraw, ImageFilter, ImageFont

CANVAS_W = 2560
MARGIN_X = 80
MARGIN_TOP = 150
MARGIN_BOTTOM = 60
TITLEBAR = 64
RADIUS = 14
BARE_CANVAS_H = 1600  # default page-image height; override with --canvas-h
FONT = "/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf"
FONT_BOLD = "/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf"


def backdrop(w, h):
    """A dark desktop with two soft blooms. Drawn, not a photograph of anyone's wallpaper."""
    base = Image.new("RGB", (w, h), (9, 12, 20))
    top = (14, 22, 46)
    bottom = (24, 14, 44)
    px = base.load()
    for y in range(h):
        t = y / max(1, h - 1)
        r = int(top[0] + (bottom[0] - top[0]) * t)
        g = int(top[1] + (bottom[1] - top[1]) * t)
        b = int(top[2] + (bottom[2] - top[2]) * t)
        for x in range(w):
            px[x, y] = (r, g, b)
    glow = Image.new("RGB", (w, h), (0, 0, 0))
    gd = ImageDraw.Draw(glow)
    gd.ellipse([-w * 0.25, -h * 0.35, w * 0.55, h * 0.45], fill=(24, 66, 150))
    gd.ellipse([w * 0.55, h * 0.35, w * 1.3, h * 1.25], fill=(72, 30, 130))
    glow = glow.filter(ImageFilter.GaussianBlur(260))
    return Image.blend(base, glow, 0.42)


def rounded_mask(size, radius):
    m = Image.new("L", size, 0)
    ImageDraw.Draw(m).rounded_rectangle([0, 0, size[0] - 1, size[1] - 1], radius=radius, fill=255)
    return m


def compose(app_path, out_path, title, frame="windows"):
    app = Image.open(app_path).convert("RGB")
    aw, ah = app.size

    if frame == "none":
        app.save(out_path)
        return out_path

    if frame == "bare":
        # the app window as it actually renders: real pixels, no operating-system chrome drawn on top
        win_w, win_h = aw, ah
        canvas_w = max(CANVAS_W, win_w + 2 * MARGIN_X)
        canvas_h = max(BARE_CANVAS_H, win_h + 2 * MARGIN_BOTTOM)
        canvas = backdrop(canvas_w, canvas_h).convert("RGBA")
        x0 = (canvas_w - win_w) // 2
        y0 = (canvas_h - win_h) // 2
        shadow = Image.new("RGBA", (canvas_w, canvas_h), (0, 0, 0, 0))
        ImageDraw.Draw(shadow).rounded_rectangle(
            [x0 + 6, y0 + 14, x0 + win_w + 6, y0 + win_h + 14], radius=RADIUS, fill=(0, 0, 0, 190))
        canvas = Image.alpha_composite(canvas, shadow.filter(ImageFilter.GaussianBlur(34)))
        w = app.convert("RGBA")
        w.putalpha(rounded_mask((win_w, win_h), RADIUS))
        canvas.alpha_composite(w, (x0, y0))
        canvas.convert("RGB").save(out_path)
        return out_path

    win_w = aw
    win_h = TITLEBAR + ah
    canvas_w = max(CANVAS_W, win_w + 2 * MARGIN_X)
    canvas_h = MARGIN_TOP + win_h + MARGIN_BOTTOM
    canvas = backdrop(canvas_w, canvas_h)

    x0 = (canvas_w - win_w) // 2
    y0 = MARGIN_TOP

    # drop shadow under the window
    shadow = Image.new("RGBA", (canvas_w, canvas_h), (0, 0, 0, 0))
    ImageDraw.Draw(shadow).rounded_rectangle(
        [x0 + 6, y0 + 14, x0 + win_w + 6, y0 + win_h + 14], radius=RADIUS, fill=(0, 0, 0, 190))
    shadow = shadow.filter(ImageFilter.GaussianBlur(34))
    canvas = Image.alpha_composite(canvas.convert("RGBA"), shadow)

    win = Image.new("RGB", (win_w, win_h), (16, 20, 30))
    win.paste(app, (0, TITLEBAR))

    draw = ImageDraw.Draw(win)
    # title bar: same family of colour as the app, one step lighter so the window edge reads
    draw.rectangle([0, 0, win_w, TITLEBAR], fill=(23, 28, 40))
    draw.line([0, TITLEBAR, win_w, TITLEBAR], fill=(38, 46, 64), width=1)

    # the product mark in the title bar, where Windows puts it
    icon_path = "/downloads/ryxo-brand/ryxo-brand/png/mark-256.png"
    try:
        icon = Image.open(icon_path).convert("RGBA").resize((34, 34), Image.LANCZOS)
        win.paste(icon, (26, (TITLEBAR - 34) // 2), icon)
    except Exception:
        pass
    title_font = ImageFont.truetype(FONT_BOLD, 26)
    draw.text((72, TITLEBAR // 2), title, font=title_font, fill=(226, 232, 244), anchor="lm")

    # window controls, drawn the way the platform draws them: minimise, maximise, close
    btn_w = 62
    cx = win_w - btn_w * 3
    cy = 0
    for i, kind in enumerate(("min", "max", "close")):
        bx = cx + i * btn_w
        if kind == "close":
            draw.rectangle([bx, cy, bx + btn_w, cy + TITLEBAR], fill=(196, 43, 58))
        lc = (233, 238, 248)
        mid_y = cy + TITLEBAR // 2
        mid_x = bx + btn_w // 2
        if kind == "min":
            draw.line([mid_x - 10, mid_y, mid_x + 10, mid_y], fill=lc, width=2)
        elif kind == "max":
            draw.rectangle([mid_x - 9, mid_y - 9, mid_x + 9, mid_y + 9], outline=lc, width=2)
        else:
            draw.line([mid_x - 10, mid_y - 10, mid_x + 10, mid_y + 10], fill=(255, 255, 255), width=2)
            draw.line([mid_x - 10, mid_y + 10, mid_x + 10, mid_y - 10], fill=(255, 255, 255), width=2)

    win = win.convert("RGBA")
    win.putalpha(rounded_mask((win_w, win_h), RADIUS))
    canvas.alpha_composite(win, (x0, y0))
    out = canvas.convert("RGB")
    out.save(out_path)
    return out_path


if __name__ == "__main__":
    globals()["BARE_CANVAS_H"] = BARE_CANVAS_H
    app_path, out_path = sys.argv[1], sys.argv[2]
    title = "Ryxo  -  Infinity Edition"
    frame = "windows"
    for i, a in enumerate(sys.argv):
        if a == "--title":
            title = sys.argv[i + 1]
        if a == "--frame":
            frame = sys.argv[i + 1]
        if a == "--canvas-h":
            globals()["BARE_CANVAS_H"] = int(sys.argv[i + 1])
    print(compose(app_path, out_path, title, frame))


def widgets_scene(app_path, screen_path, crops, out_path, title="Ryxo  -  Infinity Edition"):
    """The desktop itself: the app window behind, the real widget windows sitting on the desktop.

    The widget pixels are cropped from a real screen capture of the running app; their translucent
    card background is dropped so the drawn backdrop shows through, the same way it would on a desktop.
    """
    app = Image.open(app_path).convert("RGB")
    screen = Image.open(screen_path).convert("RGB")
    aw, ah = app.size
    win_w, win_h = aw, TITLEBAR + ah
    canvas_w = 2560
    canvas_h = 1778
    canvas = backdrop(canvas_w, canvas_h).convert("RGBA")

    # app window on the left, framed the same way as the page shots
    frame = Image.open(compose(app_path, "/tmp/_frame_tmp.png", title)).convert("RGB")
    # crop the framed window out of its own canvas so it can sit on this desktop
    fx0 = (frame.size[0] - win_w) // 2
    fy0 = MARGIN_TOP
    frame = frame.crop((fx0, fy0, fx0 + win_w, fy0 + win_h))
    # the window sits back on the desktop, so the widgets have room: scale the real frame down
    scale = 1600.0 / win_w
    win_w2, win_h2 = 1600, int(round(win_h * scale))
    frame = frame.resize((win_w2, win_h2), Image.LANCZOS)
    win_w, win_h = win_w2, win_h2
    x0, y0 = 130, 300
    shadow = Image.new("RGBA", (canvas_w, canvas_h), (0, 0, 0, 0))
    ImageDraw.Draw(shadow).rounded_rectangle([x0 + 6, y0 + 14, x0 + win_w + 6, y0 + win_h + 14],
                                             radius=RADIUS, fill=(0, 0, 0, 200))
    canvas = Image.alpha_composite(canvas, shadow.filter(ImageFilter.GaussianBlur(38)))
    fr = frame.convert("RGBA")
    fr.putalpha(rounded_mask((win_w, win_h), RADIUS))
    canvas.alpha_composite(fr, (x0, y0))

    # widget cards, right side, real pixels with their translucent backing removed
    for (cx, cy, cw, ch), (px, py) in zip(crops, [(1870, 360), (1870, 650), (1870, 940)]):
        crop = screen.crop((cx, cy, cx + cw, cy + ch)).convert("RGB")
        grey = Image.new("RGB", crop.size, crop.getpixel((4, 4)))
        diff = ImageChops.difference(crop, grey).convert("L")
        mask = diff.point(lambda v: 255 if v > 26 else 0)
        card = crop.convert("RGBA")
        card.putalpha(mask)
        shadow = Image.new("RGBA", (canvas_w, canvas_h), (0, 0, 0, 0))
        ImageDraw.Draw(shadow).rounded_rectangle([px + 4, py + 12, px + cw + 4, py + ch + 12],
                                                 radius=18, fill=(0, 0, 0, 170))
        canvas = Image.alpha_composite(canvas, shadow.filter(ImageFilter.GaussianBlur(26)))
        canvas.alpha_composite(card, (px, py))
    out = canvas.convert("RGB")
    out.save(out_path)
    return out_path
