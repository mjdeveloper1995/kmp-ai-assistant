"""Builds docs/screenshots/showcase.png and demo.gif from the Roborazzi screenshots.

    ./gradlew :androidApp:recordRoborazziDebug
    python3 scripts/compose_showcase.py --fonts /usr/share/fonts/opentype/inter

Needs Pillow (pip install pillow).
"""
import argparse
import os

from PIL import Image, ImageDraw, ImageFont

HERE = os.path.dirname(os.path.abspath(__file__))
SHOTS = os.path.join(HERE, "..", "docs", "screenshots")


def gradient(w, h):
    img = Image.new("RGB", (w, h))
    d = ImageDraw.Draw(img)
    stops = [(0x6D, 0x28, 0xD9), (0x93, 0x33, 0xEA), (0xDB, 0x27, 0x77)]
    for x in range(w):
        t = x / (w - 1) * 2
        a, b = (stops[0], stops[1]) if t <= 1 else (stops[1], stops[2])
        t = t if t <= 1 else t - 1
        d.line([(x, 0), (x, h)], fill=tuple(int(a[i] + (b[i] - a[i]) * t) for i in range(3)))
    return img


def phone(path, width):
    im = Image.open(path).convert("RGB")
    h = int(im.height * width / im.width)
    im = im.resize((width, h), Image.LANCZOS)
    bezel = 14
    frame = Image.new("RGBA", (width + 2 * bezel, h + 2 * bezel), (0, 0, 0, 0))
    ImageDraw.Draw(frame).rounded_rectangle([0, 0, frame.width - 1, frame.height - 1], radius=52, fill=(17, 15, 28, 255))
    mask = Image.new("L", (width, h), 0)
    ImageDraw.Draw(mask).rounded_rectangle([0, 0, width - 1, h - 1], radius=40, fill=255)
    frame.paste(im, (bezel, bezel), mask)
    return frame


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--fonts", required=True, help="folder containing Inter-Bold/Regular/Medium.otf")
    fonts = parser.parse_args().fonts

    shots = [
        ("02_streaming.png", "Streaming answers"),
        ("03_smart_action.png", "Smart actions"),
        ("04_chat_list.png", "Saved chats"),
        ("07_chat_dark.png", "Dark mode"),
        ("05_settings.png", "Your own key"),
    ]
    phones = [phone(os.path.join(SHOTS, f), 330) for f, _ in shots]
    gap, side, top = 24, 48, 190
    w = side * 2 + sum(p.width for p in phones) + gap * (len(phones) - 1)
    h = top + phones[0].height + 90
    bg = gradient(w, h).convert("RGBA")
    d = ImageDraw.Draw(bg)
    title = ImageFont.truetype(os.path.join(fonts, "Inter-Bold.otf"), 60)
    sub = ImageFont.truetype(os.path.join(fonts, "Inter-Regular.otf"), 28)
    cap = ImageFont.truetype(os.path.join(fonts, "Inter-Medium.otf"), 26)
    d.text((w / 2, 70), "Saathi", font=title, fill="white", anchor="mm")
    d.text(
        (w / 2, 128),
        "AI assistant  ·  Compose Multiplatform  ·  Android  ·  iOS  ·  Desktop  ·  Claude  ·  Gemini  ·  Ollama",
        font=sub, fill="white", anchor="mm",
    )
    x = side
    for p, (_, caption) in zip(phones, shots):
        bg.alpha_composite(p, (x, top))
        d.text((x + p.width / 2, top + p.height + 44), caption, font=cap, fill="white", anchor="mm")
        x += p.width + gap
    bg.convert("RGB").save(os.path.join(SHOTS, "showcase.png"), optimize=True)

    frames = []
    for f in ["06_new_chat.png", "02_streaming.png", "01_chat.png", "03_smart_action.png",
              "04_chat_list.png", "05_settings.png", "07_chat_dark.png"]:
        im = Image.open(os.path.join(SHOTS, f)).convert("RGB")
        im = im.resize((360, int(im.height * 360 / im.width)), Image.LANCZOS)
        frames.append(im.convert("P", palette=Image.ADAPTIVE, colors=128))
    frames[0].save(os.path.join(SHOTS, "demo.gif"), save_all=True, append_images=frames[1:],
                   duration=1700, loop=0, optimize=True)
    print("showcase", bg.size)


if __name__ == "__main__":
    main()
