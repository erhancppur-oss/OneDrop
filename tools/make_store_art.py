"""Builds Play Store art from emulator captures in store/raw: python tools/make_store_art.py store"""
import sys, math, random, os
from PIL import Image, ImageDraw, ImageFont, ImageFilter

store = sys.argv[1]
raw = store + '/raw/'
os.makedirs(store + '/screenshots', exist_ok=True)

# --- phone screenshots: 9:16 1080x1920 ---
for i, f in enumerate(['pro2', 'mn', 's1', 's3', 's4', 's5', 's7', 'r1'], 1):
    # Play wants 9:16: fit the full 1080x2220 capture into 1080x1920 over a blurred copy of itself
    im = Image.open(raw + f + '.png').convert('RGB')
    W, H = 1080, 1920
    bg = im.resize((W, int(im.size[1] * W / im.size[0]))).crop((0, 0, W, H)).filter(ImageFilter.GaussianBlur(40))
    bg = Image.eval(bg, lambda v: int(v * 0.55))
    fit = im.resize((int(im.size[0] * H / im.size[1]), H), Image.LANCZOS)
    bg.paste(fit, ((W - fit.size[0]) // 2, 0))
    bg.save(f'{store}/screenshots/{i:02d}-{f}.png')


def lerp(a, b, t):
    return tuple(int(a[i] + (b[i] - a[i]) * t) for i in range(3))


def bokeh(img, n, seed, rmin, rmax, cols):
    rnd = random.Random(seed)
    lay = Image.new('RGBA', img.size)
    d = ImageDraw.Draw(lay)
    W, H = img.size
    for _ in range(n):
        x, y, r = rnd.uniform(0, W), rnd.uniform(0, H), rnd.uniform(rmin, rmax)
        c = rnd.choice(cols)
        d.ellipse([x - r, y - r, x + r, y + r], fill=c + (rnd.randint(40, 90),))
    lay = lay.filter(ImageFilter.GaussianBlur(rmin * 0.35))
    return Image.alpha_composite(img.convert('RGBA'), lay)


def drop(S, cx, cy, R, base=(0x5E, 0xB8, 0xF0), face=True):
    """A glossy drop with a face, drawn on its own RGBA layer of size S."""
    lay = Image.new('RGBA', (S, S))
    # soft shadow
    sh = Image.new('RGBA', (S, S))
    ImageDraw.Draw(sh).ellipse([cx - R * 0.9, cy + R * 0.95, cx + R * 0.9, cy + R * 1.25], fill=(0, 0, 0, 110))
    lay = Image.alpha_composite(lay, sh.filter(ImageFilter.GaussianBlur(R * 0.12)))
    # body: tip on top, round bottom; radial-ish shading by concentric fills
    body = Image.new('RGBA', (S, S))
    bd = ImageDraw.Draw(body)
    def shape(scale, dx=0, dy=0):
        pts = []
        for k in range(181):
            a = math.pi * 2 * k / 180
            x = math.sin(a)
            y = -math.cos(a)
            # teardrop: pull the top into a point
            t = (1 + y) / 2  # 0 at the tip (top), 1 at the bottom
            wx = x * (0.25 + 0.75 * math.sin(min(1, t * 1.25) * math.pi / 2))
            px = cx + dx + wx * R * scale
            py = cy + dy + (y * 1.25 - 0.15) * R * scale
            pts.append((px, py))
        return pts
    dark = (0x1E, 0x5C, 0x9A)
    for s in range(40, 0, -1):
        t = s / 40
        bd.polygon(shape(t, -R * 0.18 * (1 - t), -R * 0.25 * (1 - t)), fill=lerp(base, dark, t ** 2) + (255,))
    lay = Image.alpha_composite(lay, body)
    d = ImageDraw.Draw(lay)
    # rim light and highlight
    hl = Image.new('RGBA', (S, S))
    hd = ImageDraw.Draw(hl)
    hd.ellipse([cx - R * 0.62, cy - R * 0.05, cx - R * 0.3, cy + R * 0.3], fill=(255, 255, 255, 210))
    hd.ellipse([cx + R * 0.35, cy + R * 0.45, cx + R * 0.55, cy + R * 0.65], fill=(255, 255, 255, 120))
    lay = Image.alpha_composite(lay, hl.filter(ImageFilter.GaussianBlur(R * 0.04)))
    d = ImageDraw.Draw(lay)
    if face:
        ey, ex, er = cy + R * 0.32, R * 0.3, R * 0.14
        for sx in (-1, 1):
            x = cx + sx * ex
            d.ellipse([x - er, ey - er * 1.25, x + er, ey + er * 1.25], fill=(16, 30, 52, 255))
            d.ellipse([x - er * 0.55, ey - er * 0.95, x - er * 0.05, ey - er * 0.35], fill=(255, 255, 255, 255))
            d.ellipse([x + sx * R * 0.12 - er * 0.9, ey + er * 1.3, x + sx * R * 0.12 + er * 0.9, ey + er * 2.0], fill=(255, 130, 160, 110))
        d.arc([cx - R * 0.18, ey + R * 0.08, cx + R * 0.18, ey + R * 0.36], 20, 160, fill=(16, 30, 52, 255), width=max(2, int(R * 0.05)))
    return lay


# --- icon 512: night window, warm bokeh, a drop on the glass ---
S = 2048
ic = Image.new('RGB', (S, S))
d = ImageDraw.Draw(ic)
for y in range(S):
    d.line([(0, y), (S, y)], fill=lerp((0x1B, 0x2A, 0x45), (0x08, 0x10, 0x1C), y / S))
ic = bokeh(ic, 26, 7, 90, 260, [(0xFF, 0xC8, 0x6E), (0xFF, 0x9E, 0x5E), (0x7F, 0xC8, 0xFF), (0xFF, 0xE0, 0xA0)])
d = ImageDraw.Draw(ic)
d.rectangle([S * 0.49, 0, S * 0.51, S], fill=(0x0B, 0x14, 0x20, 255))  # mullion
d.rectangle([0, S * 0.36, S, S * 0.38], fill=(0x0B, 0x14, 0x20, 255))
rnd = random.Random(3)
for _ in range(60):  # tiny droplets on the glass
    x, y, r = rnd.uniform(0, S), rnd.uniform(0, S), rnd.uniform(6, 22)
    d.ellipse([x - r, y - r, x + r, y + r], fill=(200, 225, 255, 90))
ic = Image.alpha_composite(ic, drop(S, S * 0.5, S * 0.55, S * 0.27))
ic.convert('RGB').resize((512, 512), Image.LANCZOS).save(store + '/icon-512.png')

# --- feature graphic 1024x500 ---
W, H = 1024, 500
fg = Image.new('RGB', (W, H))
d = ImageDraw.Draw(fg)
for y in range(H):
    d.line([(0, y), (W, y)], fill=lerp((0x16, 0x22, 0x3A), (0x07, 0x0D, 0x17), y / H))
fg = bokeh(fg, 40, 11, 18, 70, [(0xFF, 0xC8, 0x6E), (0xFF, 0x6E, 0x6E), (0x7F, 0xC8, 0xFF), (0x8B, 0xE0, 0x9A)])
d = ImageDraw.Draw(fg)
rnd = random.Random(5)
rain = Image.new('RGBA', (W, H))
rd = ImageDraw.Draw(rain)
for _ in range(70):  # rain streaks
    x, y, l = rnd.uniform(0, W), rnd.uniform(0, H), rnd.uniform(20, 60)
    rd.line([(x, y), (x - l * 0.15, y + l)], fill=(180, 210, 255, 55), width=2)
fg = Image.alpha_composite(fg, rain)
big = 2 * H
lay = Image.new('RGBA', (W * 2, H * 2))
lay = Image.alpha_composite(lay, drop(W * 2, 1520, 470, 150, face=True).crop((0, 0, W * 2, H * 2)))
lay = Image.alpha_composite(lay, drop(W * 2, 1790, 520, 125, base=(0xB8, 0xA8, 0xF0), face=True).crop((0, 0, W * 2, H * 2)))
fg = Image.alpha_composite(fg, lay.resize((W, H), Image.LANCZOS))
d = ImageDraw.Draw(fg)
# a small heart between them
hx, hy, hr = 828, 128, 12
d.ellipse([hx - hr * 2, hy - hr, hx, hy + hr], fill=(255, 140, 170))
d.ellipse([hx, hy - hr, hx + hr * 2, hy + hr], fill=(255, 140, 170))
d.polygon([(hx - hr * 1.95, hy + 4), (hx + hr * 1.95, hy + 4), (hx, hy + hr * 2.6)], fill=(255, 140, 170))
serif = 'C:/Windows/Fonts/georgiai.ttf'
d.text((60, 120), 'One Drop', font=ImageFont.truetype('C:/Windows/Fonts/georgiab.ttf', 104), fill='white')
d.text((64, 262), 'Tilt your phone. Find your twin.', font=ImageFont.truetype(serif, 36), fill=(0xFF, 0xD8, 0x9A))
d.text((64, 312), 'Reach the sea together.', font=ImageFont.truetype(serif, 36), fill=(0xFF, 0xD8, 0x9A))
d.text((64, 400), 'A rainy story across seven windows', font=ImageFont.truetype('C:/Windows/Fonts/segoeui.ttf', 26), fill=(200, 215, 235))
fg.convert('RGB').save(store + '/feature-1024x500.png')
print('ok')
