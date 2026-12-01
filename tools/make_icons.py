# 안드로이드 런처 아이콘 생성기 (한 번만 실행하면 됩니다)
import os

from PIL import Image, ImageDraw

BG = (11, 18, 32)
DROP = (251, 191, 36)
HILITE = (233, 254, 251)

SS = 4  # 안티앨리어싱용 확대 배율

# 안드로이드가 요구하는 화면 밀도별 크기
SIZES = {
    "mdpi": 48,
    "hdpi": 72,
    "xhdpi": 96,
    "xxhdpi": 144,
    "xxxhdpi": 192,
}

ROOT = os.path.join(os.path.dirname(os.path.dirname(os.path.abspath(__file__))),
                    "app", "src", "main", "res")


def bell(d, cx, cy, r, color):
    """종 모양 — 둥근 머리 + 넓어지는 몸통 + 아래 추"""
    top = cy - r * 1.25
    d.ellipse([cx - r * 0.75, top, cx + r * 0.75, top + r * 1.3], fill=color)
    d.polygon([(cx - r * 0.75, top + r * 0.65), (cx + r * 0.75, top + r * 0.65),
               (cx + r * 1.15, cy + r * 0.75), (cx - r * 1.15, cy + r * 0.75)], fill=color)
    d.rounded_rectangle([cx - r * 1.3, cy + r * 0.62, cx + r * 1.3, cy + r * 0.92],
                        radius=r * 0.15, fill=color)
    d.ellipse([cx - r * 0.28, cy + r * 0.9, cx + r * 0.28, cy + r * 1.42], fill=color)
    d.ellipse([cx - r * 0.18, top - r * 0.3, cx + r * 0.18, top + r * 0.06], fill=color)


def make(size, round_icon=False):
    S = size * SS
    img = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)

    if round_icon:
        d.ellipse([0, 0, S, S], fill=BG)
    else:
        d.rounded_rectangle([0, 0, S, S], radius=int(S * 0.22), fill=BG)

    r = S * 0.20
    cx, cy = S / 2, S / 2 - S * 0.03
    bell(d, cx, cy, r, DROP)

    return img.resize((size, size), Image.LANCZOS)


for density, px in SIZES.items():
    folder = os.path.join(ROOT, "mipmap-" + density)
    os.makedirs(folder, exist_ok=True)
    make(px).save(os.path.join(folder, "ic_launcher.png"))
    make(px, round_icon=True).save(os.path.join(folder, "ic_launcher_round.png"))
    print(density, px, "완료")

print("아이콘 생성 끝")
