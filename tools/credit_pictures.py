# Julia
# A visual customization mod for Minecraft using Minecraft Forge.
# https://github.com/opZywl/juliavisuals
# Reference: https://lucas-lima.xyz

"""Write who made them into the README pictures and the Julia wordmarks, without changing a pixel.

From the repository root:
    python -m pip install Pillow
    python tools/credit_pictures.py
"""

import hashlib
import io
import struct
import sys
from pathlib import Path
from xml.sax.saxutils import escape

from PIL import Image, ImageSequence

ROOT = Path(__file__).resolve().parent.parent
AUTHOR = "Lucas Lima (Zywl)"
SITE = "https://github.com/opZywl/JuliaVisuals"
XMP_FLAG = 0x04
PICTURES = ROOT / "docs" / "assets"
WORDMARKS = ROOT / "src" / "main" / "resources" / "assets" / "julia" / "brand"


def rdf(title):
    return (
        '<rdf:RDF xmlns:rdf="http://www.w3.org/1999/02/22-rdf-syntax-ns#">'
        '<rdf:Description rdf:about="" xmlns:dc="http://purl.org/dc/elements/1.1/" xmlns:photoshop="http://ns.adobe.com/photoshop/1.0/">'
        f'<dc:title><rdf:Alt><rdf:li xml:lang="x-default">{escape(title)}</rdf:li></rdf:Alt></dc:title>'
        f'<dc:creator><rdf:Seq><rdf:li>{escape(AUTHOR)}</rdf:li></rdf:Seq></dc:creator>'
        f'<dc:source>{SITE}</dc:source><photoshop:Credit>{escape(AUTHOR)}</photoshop:Credit>'
        '</rdf:Description></rdf:RDF>'
    )


def xmp(title):
    return (
        '<?xpacket begin="\ufeff" id="W5M0MpCehiHzreSzNTczkc9d"?><x:xmpmeta xmlns:x="adobe:ns:meta/">'
        f'{rdf(title)}</x:xmpmeta><?xpacket end="w"?>'
    ).encode("utf-8")


def chunk(name, body):
    return name + struct.pack("<I", len(body)) + body + b"\0" * (len(body) & 1)


def credit_webp(data, title):
    chunks, at = [], 12
    while at < len(data):
        size = struct.unpack("<I", data[at + 4:at + 8])[0]
        chunks.append((data[at:at + 4], data[at + 8:at + 8 + size]))
        at += 8 + size + (size & 1)
    chunks = [c for c in chunks if c[0] != b"XMP "]
    if chunks[0][0] == b"VP8X":
        head = bytearray(chunks[0][1])
        head[0] |= XMP_FLAG
        chunks[0] = (b"VP8X", bytes(head))
    else:
        width, height = Image.open(io.BytesIO(data)).size
        head = bytes([XMP_FLAG, 0, 0, 0]) + (width - 1).to_bytes(3, "little") + (height - 1).to_bytes(3, "little")
        chunks.insert(0, (b"VP8X", head))
    body = b"WEBP" + b"".join(chunk(*c) for c in chunks) + chunk(b"XMP ", xmp(title))
    return b"RIFF" + struct.pack("<I", len(body)) + body


def credit_gif(data, title):
    note = f"{title} - {AUTHOR} - {SITE}".encode("ascii")
    block = b"\x21\xfe" + bytes([len(note)]) + note + b"\0"
    return data if block in data else data[:-1] + block + data[-1:]


def credit_svg(data, title):
    if b"<metadata>" in data:
        return data
    at = data.index(b">", data.index(b"<svg")) + 1
    return data[:at] + f"<metadata>{rdf(title)}</metadata>".encode("utf-8") + data[at:]


def frames(data):
    digest = hashlib.sha256()
    for frame in ImageSequence.Iterator(Image.open(io.BytesIO(data))):
        digest.update(frame.convert("RGBA").tobytes())
        digest.update(str(frame.info.get("duration")).encode())
    return digest.hexdigest()


def main():
    wordmarks = [path for path in WORDMARKS.iterdir() if path.stem != "github"]
    for path in sorted(PICTURES.iterdir()) + sorted(wordmarks):
        credit = {".webp": credit_webp, ".gif": credit_gif, ".svg": credit_svg}.get(path.suffix)
        if credit is None:
            continue
        before = path.read_bytes()
        after = credit(before, f"Julia: {path.stem}")
        if after == before:
            continue
        if path.suffix != ".svg" and frames(before) != frames(after):
            sys.exit(f"{path.name} would change")
        path.write_bytes(after)
        print(f"{path.name}: +{len(after) - len(before)} bytes")


if __name__ == "__main__":
    main()
