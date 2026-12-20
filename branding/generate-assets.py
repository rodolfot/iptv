"""
Gera os assets da identidade visual (#53): "TV" num traço só, amarelo e índigo.

- mipmap-*/ic_launcher.png e ic_launcher_round.png (ícone legado, 5 DPIs)
- mipmap-*/ic_launcher_foreground.png + mipmap-anydpi-v26/*.xml (ícone adaptativo)
- drawable-xhdpi/app_banner.png (320x180, banner da Android TV)
- drawable-xxhdpi/splash_logo.png (ícone da splash do sistema)
- branding/tartatv-logo.png (1024px, para loja/divulgação)

A geometria é a mesma de ui/common/BrandLogo.kt (coordenadas 0–100).
Re-rodável: sobrescreve os arquivos a cada execução.

Uso:  python branding/generate-assets.py   (requer Pillow)
"""
import os
from pathlib import Path

from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parent.parent
RES = ROOT / "app" / "src" / "main" / "res"

YELLOW = (255, 196, 46)
INK = (29, 22, 56)
WHITE = (255, 255, 255)

SS = 4  # supersampling

# Travessa do T que desce e sobe no V; haste do T.
STROKES = [[(13, 29), (55, 29), (70, 73), (87, 29)], [(34, 29), (34, 73)]]
STROKE_WIDTH = 14
CENTER = (50, 51)  # centro óptico da marca


def draw_mark(canvas, side, center, color):
    """Marca com pontas e junções redondas, centrada em `center`."""
    k = side / 100
    ox, oy = center[0] - CENTER[0] * k, center[1] - CENTER[1] * k
    r = STROKE_WIDTH * k / 2
    d = ImageDraw.Draw(canvas)
    for stroke in STROKES:
        pts = [(ox + x * k, oy + y * k) for x, y in stroke]
        # Círculos a cada pixel: linha + círculo do Pillow deixam degrau na ponta.
        for (x0, y0), (x1, y1) in zip(pts, pts[1:]):
            n = max(1, round(max(abs(x1 - x0), abs(y1 - y0))))
            for i in range(n + 1):
                x, y = x0 + (x1 - x0) * i / n, y0 + (y1 - y0) * i / n
                d.ellipse([x - r, y - r, x + r, y + r], fill=color)


def icon(px, round_shape=False):
    s = px * SS
    canvas = Image.new("RGBA", (s, s), YELLOW + (255,))
    draw_mark(canvas, s * (0.6 if round_shape else 0.66), (s / 2, s / 2), INK)
    mask = Image.new("L", (s, s), 0)
    radius = s / 2 if round_shape else s * 0.22
    ImageDraw.Draw(mask).rounded_rectangle([0, 0, s - 1, s - 1], radius=radius, fill=255)
    canvas.putalpha(mask)
    return canvas.resize((px, px), Image.LANCZOS)


def font(size):
    for path in [
        os.environ.get("BRAND_FONT", ""),
        "C:/Windows/Fonts/bahnschrift.ttf",
        "/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf",
        "/Library/Fonts/Arial Bold.ttf",
    ]:
        if path and Path(path).exists():
            f = ImageFont.truetype(path, size)
            try:
                f.set_variation_by_name("Bold")
            except OSError:
                pass  # fonte sem variações
            return f
    return ImageFont.load_default()


LAUNCHER = {"mipmap-mdpi": 48, "mipmap-hdpi": 72, "mipmap-xhdpi": 96, "mipmap-xxhdpi": 144, "mipmap-xxxhdpi": 192}
FOREGROUND = {"mipmap-mdpi": 108, "mipmap-hdpi": 162, "mipmap-xhdpi": 216, "mipmap-xxhdpi": 324, "mipmap-xxxhdpi": 432}


def gen_launcher():
    for folder, px in LAUNCHER.items():
        out = RES / folder
        out.mkdir(parents=True, exist_ok=True)
        icon(px).save(out / "ic_launcher.png", optimize=True)
        icon(px, round_shape=True).save(out / "ic_launcher_round.png", optimize=True)


def gen_adaptive():
    # Primeiro plano de 108dp; a marca cabe na zona segura de 66dp.
    for folder, px in FOREGROUND.items():
        s = px * SS
        canvas = Image.new("RGBA", (s, s), INK + (0,))
        draw_mark(canvas, s * 0.44, (s / 2, s / 2), INK)
        canvas.resize((px, px), Image.LANCZOS).save(RES / folder / "ic_launcher_foreground.png", optimize=True)
    anydpi = RES / "mipmap-anydpi-v26"
    anydpi.mkdir(parents=True, exist_ok=True)
    xml = (
        '<?xml version="1.0" encoding="utf-8"?>\n'
        '<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">\n'
        '    <background android:drawable="@color/ic_launcher_background" />\n'
        '    <foreground android:drawable="@mipmap/ic_launcher_foreground" />\n'
        '    <monochrome android:drawable="@mipmap/ic_launcher_foreground" />\n'
        '</adaptive-icon>\n'
    )
    for name in ("ic_launcher.xml", "ic_launcher_round.xml"):
        (anydpi / name).write_text(xml, encoding="utf-8", newline="\n")


def gen_banner():
    w, h = 320 * SS, 180 * SS
    canvas = Image.new("RGB", (w, h), INK)
    draw_mark(canvas, h * 0.62, (w * 0.28, h * 0.5), YELLOW)
    ImageDraw.Draw(canvas).text((w * 0.49, h * 0.5), "tarta tv", font=font(int(h * 0.22)), fill=WHITE, anchor="lm")
    out = RES / "drawable-xhdpi"
    out.mkdir(parents=True, exist_ok=True)
    canvas.resize((320, 180), Image.LANCZOS).save(out / "app_banner.png", optimize=True)


def gen_splash():
    # 240dp @ xxhdpi; o sistema mostra o círculo central de ~160dp.
    s = 720 * SS
    canvas = Image.new("RGBA", (s, s), YELLOW + (0,))
    draw_mark(canvas, s * 0.5, (s / 2, s / 2), YELLOW)
    out = RES / "drawable-xxhdpi"
    out.mkdir(parents=True, exist_ok=True)
    canvas.resize((720, 720), Image.LANCZOS).save(out / "splash_logo.png", optimize=True)


def gen_store():
    s = 1024 * 2
    canvas = Image.new("RGB", (s, s), INK)
    draw_mark(canvas, s * 0.6, (s / 2, s * 0.42), YELLOW)
    ImageDraw.Draw(canvas).text((s / 2, s * 0.76), "tarta tv", font=font(int(s * 0.13)), fill=WHITE, anchor="mm")
    canvas.resize((1024, 1024), Image.LANCZOS).save(ROOT / "branding" / "tartatv-logo.png", optimize=True)


if __name__ == "__main__":
    gen_launcher()
    gen_adaptive()
    gen_banner()
    gen_splash()
    gen_store()
    print("ok")
