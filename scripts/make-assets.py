"""Makes the mod's icons, logo and fonts from the desktop planner and the Inter font.

    pip install pillow fonttools
    npm install --no-save playwright
    node scripts/read-icons.js ../skyblock-planner build/icons.json
    python scripts/make-assets.py ../skyblock-planner /usr/share/fonts/opentype/inter build/icons.json

Run scripts/export-data.js first: the icons are in the order of the items in items.json.
"""
import base64
import io
import json
import sys
from pathlib import Path

from fontTools import subset
from fontTools.pens.cu2quPen import Cu2QuPen
from fontTools.pens.ttGlyphPen import TTGlyphPen
from fontTools.ttLib import newTable
from PIL import Image

planner, inter = Path(sys.argv[1]), Path(sys.argv[2])
root = Path(__file__).parent.parent
assets = root / 'src/client/resources/assets/skyblock-planner'
data = root / 'src/main/resources/planner-data'
CELL = 48
COLUMNS = 60

found = json.loads(Path(sys.argv[3]).read_text('utf-8'))


def fit(image):
    """Fills a cell with the image and keeps its pixels sharp when it grows."""
    image = image.convert('RGBA')
    box = image.getbbox()
    if box is None:
        return image.resize((CELL, CELL))
    # Icons of one pixel art size stay on the pixel grid, others lose their empty edges.
    if image.width not in (16, 32) or image.height != image.width:
        image = image.crop(box)
    scale = CELL / max(image.size)
    size = (max(1, round(image.width * scale)), max(1, round(image.height * scale)))
    image = image.resize(size, Image.Resampling.NEAREST if scale > 1 and CELL % max(image.size) == 0 else Image.Resampling.LANCZOS)
    cell = Image.new('RGBA', (CELL, CELL))
    cell.paste(image, ((CELL - size[0]) // 2, (CELL - size[1]) // 2))
    return cell


def picture(source):
    """An icon is a path in the planner's pages or a data URL."""
    if source is None:
        return Image.new('RGBA', (CELL, CELL))
    if source.startswith('data:'):
        return Image.open(io.BytesIO(base64.b64decode(source.split(',', 1)[1])))
    return Image.open(planner / 'src' / source.lstrip('/'))


items = json.loads((data / 'items.json').read_text('utf-8'))['items']
# The first three icons are the pages in the sidebar, then the items in their order.
cells = [picture(source) for source in found['pages'] + found['items']]
rows = -(-len(cells) // COLUMNS)
atlas = Image.new('RGBA', (COLUMNS * CELL, rows * CELL))
for i, image in enumerate(cells):
    atlas.paste(fit(image), (i % COLUMNS * CELL, i // COLUMNS * CELL))
(assets / 'textures').mkdir(parents=True, exist_ok=True)
atlas.save(assets / 'textures/icons.png', optimize=True)
print(f'{len(cells)} icons, {atlas.size}')

picture(found['logo']).convert('RGB').resize((128, 128), Image.Resampling.LANCZOS).save(assets / 'textures/logo.png', optimize=True)

def to_truetype(font):
    """The game only reads fonts with TrueType outlines."""
    names = font.getGlyphOrder()
    source = font.getGlyphSet()
    glyphs = {}
    for name in names:
        pen = TTGlyphPen(None)
        source[name].draw(Cu2QuPen(pen, 1.0, reverse_direction=True))
        glyphs[name] = pen.glyph()
    del font['CFF ']
    font['loca'] = newTable('loca')
    font['glyf'] = glyf = newTable('glyf')
    glyf.glyphOrder, glyf.glyphs = names, glyphs
    for name in names:
        glyphs[name].recalcBounds(glyf)
        font['hmtx'][name] = (font['hmtx'][name][0], getattr(glyphs[name], 'xMin', 0))
    limits = font['maxp']
    limits.tableVersion = 0x00010000
    for field in ('maxPoints', 'maxContours', 'maxTwilightPoints', 'maxStorage', 'maxFunctionDefs', 'maxInstructionDefs', 'maxStackElements',
                  'maxSizeOfInstructions', 'maxComponentElements', 'maxComponentDepth', 'maxCompositePoints', 'maxCompositeContours'):
        setattr(limits, field, 0)
    limits.maxZones = 1
    font['post'].formatType = 3.0
    font.sfntVersion = '\000\001\000\000'


# One font file per pixel size, because the game draws letters sharp only at the size they were made for.
text = {chr(c) for c in range(32, 127)} | set('×·→←✓–—’…•') | {c for name in items for c in name}
(assets / 'font').mkdir(exist_ok=True)
for weight in ('Regular', 'SemiBold'):
    options = subset.Options(layout_features=['kern'], notdef_outline=True)
    font = subset.load_font(str(inter / f'Inter-{weight}.otf'), options)
    subsetter = subset.Subsetter(options)
    subsetter.populate(text=''.join(text))
    subsetter.subset(font)
    to_truetype(font)
    font.save(assets / f'font/inter-{weight.lower()}.ttf')
for weight, sizes in (('regular', (12, 14)), ('semibold', (12, 14, 16, 26))):
    for size in {round(size * scale) for size in sizes for scale in (1, 1.5, 2, 3)}:
        (assets / f'font/{weight}_{size}.json').write_text(json.dumps({'providers': [
            {'type': 'ttf', 'file': f'skyblock-planner:inter-{weight}.ttf', 'size': size, 'oversample': 1},
            {'type': 'reference', 'id': 'minecraft:default'},
        ]}, indent=1) + '\n')
