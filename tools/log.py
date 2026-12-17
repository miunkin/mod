"""Paints the inventory icon of the Expedition Log. Needs no libraries. Run: python3 tools/log.py"""
import os
import struct
import zlib

OUT = os.path.join(
    os.path.dirname(os.path.abspath(__file__)), "..", "src", "main", "resources", "assets", "megamountain", "textures", "item", "expedition_log.png"
)

PALETTE = {
    ".": (0, 0, 0, 0),
    "o": (40, 26, 18, 255),  # outline
    "d": (92, 52, 30, 255),  # leather, dark
    "l": (132, 78, 42, 255),  # leather
    "h": (164, 104, 58, 255),  # leather, lit
    "p": (232, 222, 196, 255),  # pages
    "q": (196, 184, 156, 255),  # pages, shaded
    "s": (196, 60, 44, 255),  # bookmark cord
    "w": (240, 244, 248, 255),  # snow on the embossed peak
    "g": (212, 176, 84, 255),  # gilt peak
}

ROWS = [
    "................",
    "...oooooooooo...",
    "..ohhhhhhhhhlo..",
    "..ohllllllllldo.",
    "..ohllllwlllldo.",
    "..ohlllwgwllldo.",
    "..ohllwgggwlldo.",
    "..ohlwggggglldo.",
    "..ohlgggggggldo.",
    "..ohllllllllldo.",
    "..ohllllllllldo.",
    "..ohllllllllsdo.",
    "..odddddddddsdo.",
    "..opppppppppsqo.",
    "...oooooooooso..",
    "............s...",
]


def main():
    raw = b""
    for row in ROWS:
        assert len(row) == 16
        raw += b"\x00" + b"".join(bytes(PALETTE[c]) for c in row)

    def chunk(kind, data):
        return struct.pack(">I", len(data)) + kind + data + struct.pack(">I", zlib.crc32(kind + data) & 0xFFFFFFFF)

    png = b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", 16, len(ROWS), 8, 6, 0, 0, 0)) + chunk(b"IDAT", zlib.compress(raw, 9)) + chunk(b"IEND", b"")
    with open(OUT, "wb") as f:
        f.write(png)


if __name__ == "__main__":
    main()
