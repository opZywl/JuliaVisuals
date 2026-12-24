# Julia
# A visual customization mod for Minecraft using Minecraft Forge.
# https://github.com/opZywl/juliavisuals
# Reference: https://lucas-lima.xyz

"""Build colorful README animations from the original Julia SVG wordmarks.

From the repository root, install the optional documentation tools and regenerate:
    python -m pip install Pillow playwright
    python -m playwright install chromium
    python tools/generate_readme_brand.py
"""

from io import BytesIO
from pathlib import Path
import xml.etree.ElementTree as ET

from PIL import Image
from playwright.sync_api import sync_playwright


ROOT = Path(__file__).resolve().parents[1]
BRAND = ROOT / "src/main/resources/assets/julia/brand"
OUTPUT_DIR = ROOT / "docs/assets"
SIZE = (640, 320)
PURPLE = (167, 139, 250)
VARIANTS = {
    "julia.gif": [(0, 0, 0), PURPLE] * 4,
    "julia-dark.gif": [(255, 255, 255), PURPLE] * 4,
}
FRAME_MS = 900


def main():
    ET.register_namespace("", "http://www.w3.org/2000/svg")
    frames = []
    with sync_playwright() as playwright:
        browser = playwright.chromium.launch()
        try:
            page = browser.new_page(viewport={"width": SIZE[0], "height": SIZE[1]})
            for index in range(8):
                svg = ET.parse(BRAND / ("julia-%d.svg" % index)).getroot()
                svg.set("width", str(SIZE[0]))
                svg.set("height", str(SIZE[1]))
                svg.set("fill", "#000000")
                page.set_content(
                    '<style>html,body{margin:0;background:transparent}'
                    'body{height:100vh;display:grid;place-items:center}'
                    'svg{display:block;width:90%;height:90%}</style>'
                    + ET.tostring(svg, encoding="unicode")
                )
                with Image.open(BytesIO(page.screenshot(omit_background=True))) as rendered:
                    # GIF has binary transparency. Render at twice the README's
                    # display size to keep the lettering crisp on either theme.
                    alpha = rendered.convert("RGBA").getchannel("A")
                    frame = alpha.point(lambda value: 1 if value >= 128 else 0).convert("P")
                frames.append(frame)
        finally:
            browser.close()

    OUTPUT_DIR.mkdir(parents=True, exist_ok=True)
    for filename in VARIANTS:
        colored_frames = [frame.copy() for frame in frames]
        for frame, color in zip(colored_frames, VARIANTS[filename]):
            frame.putpalette([0, 0, 0, *color] + [0] * (256 * 3 - 6))
        output = OUTPUT_DIR / filename
        colored_frames[0].save(
            output,
            save_all=True,
            append_images=colored_frames[1:],
            duration=FRAME_MS,
            loop=0,
            transparency=0,
            disposal=2,
            optimize=False,
        )
        print("Created %s (%d frames, %d bytes)" % (output.relative_to(ROOT), len(frames), output.stat().st_size))


if __name__ == "__main__":
    main()
