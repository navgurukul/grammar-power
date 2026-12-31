"""Builds the fonts the web app needs (web/src/wasmJsMain/composeResources/files).

A browser canvas has no fonts of its own for Indian scripts or emoji, so the web app carries them:
  NotoSansDevanagari-{Regular,Bold}.ttf, NotoSansGujarati-{Regular,Bold}.ttf: static instances of Google Fonts'
    variable Noto Sans (Hindi and Marathi share Devanagari).
  emoji.ttf: Noto Color Emoji (COLRv1), cut down to the emoji the app shows (word lists and screens), so it stays small.
All are under the SIL Open Font License (OFL.txt beside them).

Run again when new emoji appear in the lists or screens:
  python -m pip install fonttools brotli
  python tools/web_fonts.py <folder with the downloaded fonts>
The folder needs NotoSansDevanagari[wdth,wght].ttf, NotoSansGujarati[wdth,wght].ttf and NotoColorEmoji-Regular.ttf
from github.com/google/fonts (ofl/notosansdevanagari, ofl/notosansgujarati, ofl/notocoloremoji).
"""
import pathlib
import sys

from fontTools import subset
from fontTools.ttLib import TTFont
from fontTools.varLib import instancer

ROOT = pathlib.Path(__file__).resolve().parent.parent
OUT = ROOT / "web/src/wasmJsMain/composeResources/files"
# Where the app's text comes from: the bundled lists and every screen's source.
SOURCES = [ROOT / "app/src/main/assets/content", ROOT / "shared/src/commonMain"]


def used_chars() -> set[int]:
    chars: set[int] = set()
    for base in SOURCES:
        for p in base.rglob("*"):
            if p.suffix in (".csv", ".kt", ".xml", ".txt") and p.is_file():
                chars.update(ord(c) for c in p.read_text(encoding="utf-8", errors="ignore") if ord(c) > 0x7F)
    return chars


def static(src: pathlib.Path, name: str) -> None:
    for weight, style in ((400, "Regular"), (700, "Bold")):
        f = instancer.instantiateVariableFont(TTFont(src), {"wght": weight, "wdth": 100})
        f.save(OUT / f"{name}-{style}.ttf")


def main(folder: str) -> None:
    src = pathlib.Path(folder)
    OUT.mkdir(parents=True, exist_ok=True)
    static(src / "NotoSansDevanagari[wdth,wght].ttf", "NotoSansDevanagari")
    static(src / "NotoSansGujarati[wdth,wght].ttf", "NotoSansGujarati")
    emoji = TTFont(src / "NotoColorEmoji-Regular.ttf")
    cmap = emoji.getBestCmap()
    # The emoji themselves, plus the joiners and selectors that build sequences such as 🧑‍🍳.
    wanted = sorted(c for c in used_chars() if c in cmap or c in (0x200D, 0xFE0F, 0x20E3))
    del emoji["SVG "]  # the COLRv1 table draws them; the SVG copy only adds size
    opts = subset.Options()
    opts.layout_features = ["*"]
    s = subset.Subsetter(opts)
    s.populate(unicodes=wanted)
    s.subset(emoji)
    emoji.save(OUT / "emoji.ttf")
    for p in sorted(OUT.glob("*.ttf")):
        print(f"{p.name}: {p.stat().st_size // 1024} KB")


if __name__ == "__main__":
    main(sys.argv[1])
