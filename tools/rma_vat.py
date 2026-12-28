"""Paints the RMA-vat (the yellow bin for "risicohoudend medisch afval") and writes its models, blockstate, item, recipe, loot table and name.
Run: python3 tools/rma_vat.py (needs Pillow). --preview FILE.png also draws it. The boxes work as in room_furniture.py."""
import json, os, sys
from PIL import Image
import bouwwerf_blocks as bb
from bouwwerf_blocks import *

bb.MINE.clear()          # the bouwwerf's own blocks are painted by its own script
VAT, LID, GLOVE = ((242, 202, 40), 'smooth'), ((214, 160, 24), 'smooth'), ((92, 156, 214), 'smooth')
LABEL = ['', 'wwwwwwww', 'wwkwwkww', 'wkwwwwkw', 'wkkwwkkw', 'wwkkkkww', 'wkkkkkkw', 'kwwkkwwk', 'kwwwwwwk', 'wkkwwkkw', 'rrrrrrrr']

def vat(p, filled):
    p.box(3.5, 0, 3.5, 12.5, 1, 12.5, LID)
    p.box(3, 1, 3, 13, 12, 13, VAT, front=['.' + r + '.' if r else '' for r in LABEL])
    for x in (2.25, 13): p.box(x, 7.5, 6.5, x + .75, 11, 9.5, LID)                                  # the grips
    p.box(2.5, 12, 2.5, 13.5, 14, 13.5, LID)
    p.box(4, 14, 4, 12, 14.75, 12, VAT, top=['', '.kkkkkk.', '.kkkkkk.', '.kkkkkk.', '', '..rrrr..'])     # the flap you push things through
    if filled:                                                                                      # somebody was in a hurry
        p.box(8.5, 13.5, 1.75, 12, 14.5, 5, GLOVE)
        p.box(8.5, 11, 1.75, 12, 13.5, 2.5, GLOVE)
        for x, y in ((8.5, 9.5), (9.75, 8.75), (11, 9.25)): p.box(x, y, 1.75, x + 1, 11, 2.5, GLOVE)

@mine(VAT)
def rma_vat(p): vat(p, False)

@mine(VAT)
def rma_vat_filled(p): vat(p, True)

if __name__ == '__main__':
    for n in ('rma_vat', 'rma_vat_filled'): PIECES[n].save()
    states('rma_vat', lambda filled: 'rma_vat_filled' if filled == 'true' else None, filled=('false', 'true'))
    drop('rma_vat')
    write('items/rma_vat.json', {'model': {'type': 'minecraft:model', 'model': 'hospimc:block/rma_vat'}})
    m = lambda n: 'minecraft:' + n
    shaped('rma_vat', [' Y ', 'ICI', ' I '], {'Y': m('yellow_dye'), 'I': m('iron_ingot'), 'C': m('chest')})
    path = os.path.join(A, 'lang/en_us.json')
    lang = json.load(open(path, encoding='utf-8'))
    lang['block.hospimc.rma_vat'] = 'RMA-vat'
    with open(path, 'w', encoding='utf-8') as f: json.dump(lang, f, indent=2, ensure_ascii=False)
    if '--preview' in sys.argv:
        s = 420
        sheet = Image.new('RGBA', (s * 4, s), (92, 100, 112, 255))
        for i, (n, a) in enumerate((n, a) for n in ('rma_vat', 'rma_vat_filled') for a in (25, 205)): sheet.alpha_composite(draw('block/' + n, s, (25, a), .6), (i * s, 0))
        sheet.convert('RGB').save(sys.argv[sys.argv.index('--preview') + 1])
