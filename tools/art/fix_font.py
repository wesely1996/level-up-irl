"""Makes Pixelify Sans easier to read. In the original, B looks like G, 2 like 8 or Z, 5 like S, f like F,
( like { and the "fi" ligature like A. Those glyphs are redrawn here on the font's own pixel grid.

Usage: python3 fix_font.py <original.ttf> <out.ttf>. Needs fontTools. The font is under the SIL Open Font
License without a reserved font name, so a modified copy may be bundled under the same license.
"""
import sys

from fontTools.pens.ttGlyphPen import TTGlyphPen
from fontTools.ttLib import TTFont
from fontTools.ttLib.tables.TupleVariation import TupleVariation

LEFT, TOP, CELL_W, CELL_H = 60, 631, 93, 92
BOLD_X, BOLD_Y, BOLD_ADVANCE = 27, 28, 24
GLYPHS = {
    '2': '.###. #...# ....# ..##. .#... #.... #####',
    '5': '##### #.... ####. ....# ....# #...# .###.',
    '7': '##### ....# ...#. ..#.. ..#.. ..#.. ..#..',
    '8': '.###. #...# #...# .###. #...# #...# .###.',
    'B': '####. #...# #...# ####. #...# #...# ####.',
    'C': '.###. #...# #.... #.... #.... #...# .###.',
    'E': '##### #.... #.... ####. #.... #.... #####',
    'F': '##### #.... #.... ####. #.... #.... #....',
    'G': '.###. #...# #.... #.### #...# #...# .###.',
    'T': '##### ..#.. ..#.. ..#.. ..#.. ..#.. ..#..',
    'Z': '##### ....# ...#. ..#.. .#... #.... #####',
    'e': '..... ..... .###. #...# ##### #.... .####',
    'f': '..## .#.. #### .#.. .#.. .#.. .#..',
    'j': '..# ... ..# ..# ..# ..# ..# ..# ##.',
    '(': '..# .#. #.. #.. #.. .#. ..#',
    ')': '#.. .#. ..# ..# ..# .#. #..',
}

font = TTFont(sys.argv[1])
names = font.getBestCmap()
for char, art in GLYPHS.items():
    name, rows = names[ord(char)], art.split()
    pen, regular, bold = TTGlyphPen(None), [], []
    for r, row in enumerate(rows):
        y1, y0 = TOP - r * CELL_H, TOP - (r + 1) * CELL_H
        c = 0
        while c < len(row):
            if row[c] != '#': c += 1; continue
            start = c
            while c < len(row) and row[c] == '#': c += 1
            x0, x1 = LEFT + start * CELL_W, LEFT + c * CELL_W
            box = [(x0, y0), (x0, y1), (x1, y1), (x1, y0)]
            pen.moveTo(box[0]); [pen.lineTo(p) for p in box[1:]]; pen.closePath()
            regular += box
            # Bold grows to the right and into the letter, so the height stays the same.
            up, down = (BOLD_Y, 0) if r == len(rows) - 1 else (0, BOLD_Y)
            bold += [(x0, y0 - down), (x0, y1 + up), (x1 + BOLD_X, y1 + up), (x1 + BOLD_X, y0 - down)]
    font['glyf'][name] = pen.glyph()
    font['hmtx'][name] = (LEFT + max(map(len, rows)) * CELL_W + 61, min(x for x, _ in regular))
    deltas = [(b[0] - a[0], b[1] - a[1]) for a, b in zip(regular, bold)] + [(0, 0), (BOLD_ADVANCE, 0), (0, 0), (0, 0)]
    font['gvar'].variations[name] = [TupleVariation({'wght': (0.0, 1.0, 1.0)}, deltas)]

if 'HVAR' in font: del font['HVAR']  # Advance widths then come from gvar, which is up to date.
for record in font['GSUB'].table.FeatureList.FeatureRecord:
    if record.FeatureTag in ('liga', 'clig', 'dlig'):
        record.Feature.LookupListIndex = []; record.Feature.LookupCount = 0
font.save(sys.argv[2])
