#!/usr/bin/env python3
"""Build the HospiMC wiki page (index.html) from the README, recipes, lang file and textures.

Usage: python3 -I build_wiki.py [hospimc_dir] [out.html]
Re-run after the README, recipes or textures change, then republish index.html.
"""
import html, json, glob, os, re, sys
from collections import Counter
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import figures as F

ROOT = sys.argv[1] if len(sys.argv) > 1 else '/mnt/project-files/hospimc'
OUT = sys.argv[2] if len(sys.argv) > 2 else os.path.join(ROOT, 'wiki', 'index.html')
RES = os.path.join(ROOT, 'source/src/main/resources')
TEX = os.path.join(RES, 'assets/hospimc/textures')
EQ = os.path.join(TEX, 'entity/equipment')
MC = os.path.join(RES, 'assets/minecraft/textures/entity')
SKIP = {'Building', 'Pacing (how long things take)', 'Config'}
NAME = 'Med-bro Simulator'
# Designer-side text players don't need: (start pattern, end pattern) pairs cut from the README before parsing.
DROP = [(r'\n  \*\*Tuning check\*\*', r'trade hits\.[^\n]*\n'),
        (r'\n\*\*Tier 5 balance check\*\*', r'\n## '),
        (r'\n\*\*Balance changes in this version:\*\*', r'\n## ')]

readme = open(os.path.join(ROOT, 'README.md'), encoding='utf-8').read()
for a, b in DROP:
    m = re.search(a, readme)
    if m:
        e = re.search(b, readme[m.end():])
        end = m.end() + e.start() + (1 if b.startswith(r'\n') else len(e.group(0))) if e else len(readme)
        if b == r'\n## ': end = m.end() + e.start()
        readme = readme[:m.start()] + '\n' + readme[end:]
readme = readme.replace('HospiMC', NAME).replace('Facturation department', 'Facturatie').replace('Facturatie', 'Facturation department')
lang = json.load(open(os.path.join(RES, 'assets/hospimc/lang/en_us.json'), encoding='utf-8'))
esc = lambda s: html.escape(str(s), quote=True)
slug = lambda s: re.sub(r'[^a-z0-9]+', '-', s.lower()).strip('-')

# ---------- items, icons, recipes ----------
items = {}
for k, v in lang.items():
    m = re.match(r'^(item|block)\.hospimc\.(\w+)$', k)
    if m and not m.group(2).startswith('examiner_') and m.group(2) != 'prescription':
        items[m.group(2)] = v
blocks = {k for k in items if f'block.hospimc.{k}' in lang}

def block_faces(i):
    side = os.path.join(TEX, 'block', i + '_side.png'); top = os.path.join(TEX, 'block', i + '_top.png')
    one = os.path.join(TEX, 'block', i + '.png')
    if os.path.exists(side): return F.icon(side), F.icon(top if os.path.exists(top) else side)
    if os.path.exists(one): return F.icon(one), None
    return None, None

icons, cubes = {}, {}
for i in items:
    p = os.path.join(TEX, 'item', i + '.png')
    if os.path.exists(p): icons[i] = F.icon(p)
    elif i in blocks:
        s, t = block_faces(i)
        if s: icons[i] = s
        if t: cubes[i] = (s, t)
    if i in blocks and i not in cubes:
        s, t = block_faces(i)
        if t: cubes[i] = (s, t)

recipes = {}
for f in sorted(glob.glob(os.path.join(RES, 'data/hospimc/recipe/*.json'))):
    d = json.load(open(f, encoding='utf-8'))
    recipes.setdefault(d['result']['id'].split(':')[1], []).append(d)

def ing(ident):
    if isinstance(ident, dict): ident = ident.get('item') or ('#' + ident.get('tag', ''))
    tag = ident.startswith('#'); ns, _, n = ident.lstrip('#').partition(':')
    if ns == 'hospimc': return {'id': n, 'n': items.get(n, n)}
    nm = n.replace('_', ' ').title()
    return {'v': n, 'n': ('Any ' + nm) if tag else nm}

name_to_id = {}
for k, v in items.items():
    name_to_id[v.lower()] = k; name_to_id[re.sub(r'\s*\(.*\)', '', v).lower()] = k
name_to_id.update({'textbook': 'textbook', 'medical textbook': 'textbook', 'textbooks': 'textbook', 'supply crate': 'supply_crate',
                   'circuit board': 'circuit_board', 'ects': 'ects', 'iv drip': 'iv_pole', 'boron & boulpaep': 'de_boron', 'prescription pen': 'prescription_pen'})
def find_id(t):
    t = re.sub(r'\*|`', '', t).strip().lower()
    return name_to_id.get(t) or name_to_id.get(re.sub(r'\s*\(.*\)', '', t)) or (name_to_id.get(t[:-1]) if t.endswith('s') else None)

# ---------- markdown ----------
def inline(s):
    out = []
    for p in re.split(r'(`[^`]+`)', s):
        if len(p) > 1 and p[0] == p[-1] == '`': out.append('<code>' + esc(p[1:-1]) + '</code>')
        else:
            t = esc(p)
            t = re.sub(r'\*\*(.+?)\*\*', r'<b>\1</b>', t)
            t = re.sub(r'(?<![\w*])\*(?!\s)(.+?)(?<!\s)\*(?![\w*])', r'<i>\1</i>', t)
            out.append(t)
    return ''.join(out)

def ico(iid, cls='ic'):
    return f'<img class="{cls}" src="{icons[iid]}" alt="">' if iid in icons else ''

def cell(c, first):
    iid = find_id(c) if first else None
    if iid and iid in icons:
        return f'<a class="il" href="#item-{iid}">{ico(iid)}{inline(c)}</a>'
    return inline(c)

tables = {}
def table_html(rows, sec):
    tables.setdefault(sec, []).append(rows)
    n = len(rows[0]); cls = 'stack' if n > 4 else ''
    h = f'<div class="tw"><table class="{cls}"><thead><tr>' + ''.join(f'<th>{inline(c)}</th>' for c in rows[0]) + '</tr></thead><tbody>'
    for r in rows[1:]:
        h += '<tr>' + ''.join(f'<td>{cell(c, True)}</td>' for j, c in enumerate(r)) + '</tr>'
    return h + '</tbody></table></div>'

lines = readme.split('\n'); sections = []; intro = []; cur = None
def emit(h): (cur['body'] if cur else intro).append(h)
i = 0
while i < len(lines):
    ln = lines[i]
    if ln.startswith('# '): i += 1; continue
    m = re.match(r'^(#{2,3}) (.+)$', ln)
    if m:
        cur = {'lvl': len(m.group(1)), 'title': m.group(2).strip(), 'body': []}; sections.append(cur); i += 1; continue
    if ln.startswith('```'):
        j = i + 1; code = []
        while j < len(lines) and not lines[j].startswith('```'): code.append(lines[j]); j += 1
        emit('<pre>' + esc('\n'.join(code)) + '</pre>'); i = j + 1; continue
    if ln.strip().startswith('|'):
        rows = []
        while i < len(lines) and lines[i].strip().startswith('|'):
            r = [c.strip() for c in lines[i].strip().strip('|').split('|')]
            if not all(re.fullmatch(r':?-+:?', c) for c in r): rows.append(r)
            i += 1
        emit(table_html(rows, cur['title'] if cur else '')); continue
    if re.match(r'^\s*\* ', ln):
        lst = []
        while i < len(lines) and (re.match(r'^\s*\* ', lines[i]) or (lines[i].startswith('  ') and lines[i].strip() and not lines[i].strip().startswith('|'))):
            if re.match(r'^\s*\* ', lines[i]): lst.append(re.sub(r'^\s*\* ', '', lines[i]))
            else: lst[-1] += ' ' + lines[i].strip()
            i += 1
        emit('<ul>' + ''.join(f'<li>{inline(t)}</li>' for t in lst) + '</ul>'); continue
    if not ln.strip(): i += 1; continue
    para = [ln.strip()]; i += 1
    while i < len(lines) and lines[i].strip() and not re.match(r'^(#|\s*\*\s|\s*\||```)', lines[i]):
        para.append(lines[i].strip()); i += 1
    emit(f'<p>{inline(" ".join(para))}</p>')

# ---------- where to get each item ----------
src = {k: [] for k in items}
def add(iid, s):
    if iid in src and s not in src[iid]: src[iid].append(s)
for rows in tables.get('Resources (where to find them)', []):
    for r in rows[1:]:
        for part in re.split(r'\s*/\s*', r[0]):
            add(find_id(part), f'Loot: {r[2]}' + (f' (worth {r[1]} when studied)' if 'XP' in r[1] else ''))
for rows in tables.get('Instruments (class weapons)', []) + tables.get('Ultimate weapons (one per specialist)', []):
    hdr = [h.lower() for h in rows[0]]
    if 'who' not in hdr: continue
    w = hdr.index('who')
    for r in rows[1:]:
        iid = find_id(r[0].split('(')[0])
        if iid: add(iid, f'Works for: {r[w]}')
for rows in tables.get('Upgrades and room blocks', []):
    for r in rows[1:]:
        add(find_id(r[4]), f'Room block of the {r[0]} upgrade ({r[2]} tier), bought in the Reception Desk menu for {r[3]}. Needs nearby: {r[5]}.')
for rows in tables.get('Shops', []):
    shop = 'Pharmacy' if any('Coffee' in r[0] for r in rows[1:]) else 'Facturation department'
    for r in rows[1:]:
        g = re.sub(r'^\d+\s+', '', r[0]); add(find_id(g), f'{shop} shop: {r[0]} for {r[1]}')
EXTRA = {
    'vaccine': 'Pandemic finale only: the vaccine button on a working Lab Bench (3 Blood Samples, 2 Textbooks, 1 Adrenaline Shot, 4 ECTS from the shared storage) makes 3.',
    'patient_gown': 'Sometimes dropped by an Escaped Patient (rare zombie variant). Leather level.',
    'coffee': 'Free from a working Cafeteria: 2 every 5 minutes, 4 with a Barista.',
    'supply_crate': 'The Helipad drops one in the desk storage every 10 minutes; operators can scatter them.',
    'training_position': 'Also: rare mob variants (15%) and killing a tier 4+ player (25%).',
    'riziv_number': 'Also: rare mob variants (5%). Never sold.',
    'patient_file': 'Also: curing sick villagers (2 each), surviving on call, rare mob variants, players you kill.',
    'reception_desk': 'Place it to found your hospital. One per player.',
    'exam_pencil': 'Comes in the starter kit for new players.',
    'study_desk': 'Turns XP items into career XP and holds the exam buttons.',
}
for k, v in EXTRA.items(): add(k, v)
for k in items:
    if k in recipes: src[k].insert(0, 'Crafted, see the recipe.')

ARMOR = ('scrub_', 'surgeon_', 'consultant_', 'huisarts_', 'surgical_cap', 'surgical_gown', 'surgical_drapes', 'surgical_clogs')
def kind(i):
    if i.startswith(ARMOR) or i in ('hoodie','jeans','name_badge','hospital_clogs','reinforced_coat','white_coat','patient_gown','student_pass','neusmasker','festival_wellies','steunkousen','halskraag','heupbeschermer','covid_suit'): return 'Armor'
    if i in ('clipboard','lead_shield'): return 'Shield'
    if i in ('prescription_pen','amputation_saw','mri_magnet'): return 'Ultimate'
    if i in ('sterile_steel','medical_fabric','surgical_kit','circuit_board'): return 'Component'
    if i in blocks: return 'Block'
    if i in ('bandage','pill_strip','blood_sample','ects','textbook','adrenaline','patient_file'): return 'XP resource'
    if i in ('training_position','riziv_number'): return 'Key item'
    if i in ('de_boron','hospital_badge','surgical_scissors'): return 'Throwable'
    if i in ('coffee','vaccine'): return 'Consumable'
    return 'Instrument'
KINDS = ['XP resource','Key item','Component','Instrument','Throwable','Ultimate','Shield','Armor','Consumable','Block']

def recipe_json(d):
    r = {'count': d['result'].get('count', 1)}
    if d['type'].endswith('shapeless'):
        r['shapeless'] = [ing(x) for x in d['ingredients']]
    else:
        key = {k: ing(v) for k, v in d['key'].items()}; w = max(len(p) for p in d['pattern'])
        r['grid'] = [[key.get(ch) if ch != ' ' else None for ch in p.ljust(w)] for p in d['pattern']]
    return r

ITEMS = [{'id': i, 'n': items[i], 'k': kind(i), 'src': src[i], 'r': [recipe_json(d) for d in recipes.get(i, [])]}
         for i in sorted(items, key=lambda i: (KINDS.index(kind(i)), items[i]))]

# ---------- figures ----------
SETS = [('casual','Aspirant','Hoodie + Jeans'), ('scrubs','Student','Scrubs'), ('white_coat','Stagiair / Co-assistent','White Coat set'),
        ('reinforced_coat','ASO / HAIO / ANIOS','Reinforced Coat'), ('surgeon','Specialist Heelkunde','Surgeon set'),
        ('consultant','Specialist Interne','Consultant set'), ('huisarts','Huisarts','Huisarts set'),
        ('surgical','Anyone','Surgical set'), ('patient_gown','Escaped Patient drop','Patient Gown')]
EXAM = [('examiner_proctor','Admission Exam Proctor','for Student',(96,140,70,255)),
        ('examiner_anatomy','Professor of Anatomy','for Stagiair',(210,210,205,255)),
        ('examiner_clinical','Clinical Skills Examiner','for Co-assistent',(96,140,70,255)),
        ('examiner_head','Head of Department','for tier 4',(96,140,70,255)),
        ('examiner_riziv','RIZIV Board Examiner','for tier 5',(45,45,48,255))]
fig = lambda img: F.uri(img, 1)
def figcard(img, t, s): return f'<figure class="fig"><img src="{fig(img)}" alt="{esc(t)}"><figcaption><b>{esc(t)}</b><span>{esc(s)}</span></figcaption></figure>'
sets_html = '<div class="figs">' + ''.join(figcard(F.humanoid(EQ, n), s, t) for n, t, s in SETS) + '</div>'
exam_html = '<div class="figs">' + ''.join(figcard(F.humanoid(EQ, n, skin=c), t, s) for n, t, s, c in EXAM) + '</div>'
mobs = []
if os.path.exists(MC + '/creeper/creeper.png'): mobs.append(figcard(F.creeper(MC + '/creeper/creeper.png'), 'Code Red', 'creeper in a patient gown'))
if os.path.exists(MC + '/witch/witch.png'): mobs.append(figcard(F.witch(MC + '/witch/witch.png'), 'Quack Doctor', 'witch in a nurse outfit'))
if os.path.exists(MC + '/spider/spider.png'): mobs.append(figcard(F.face(MC + '/spider/spider.png', (40, 12, 48, 20)), 'Lab Spider', 'spider with a red cross'))
mobs.append(figcard(F.humanoid(EQ, 'patient_gown', skin=(96,140,70,255)), 'Delirious Patient', 'zombie in a patient gown'))
mobs_html = '<div class="figs">' + ''.join(mobs) + '</div>'
def cube(i): s, t = cubes[i]; return f'<div class="cube"><i style="background-image:url({t})"></i><i style="background-image:url({s})"></i><i style="background-image:url({s})"></i></div>'
room_html = '<div class="figs">' + ''.join(f'<a class="fig blk" href="#item-{i}">{cube(i)}<figcaption><b>{esc(items[i])}</b></figcaption></a>' for i in sorted(cubes, key=lambda i: items[i])) + '</div>'
hero_figs = ''.join(f'<img src="{fig(F.humanoid(EQ, n))}" alt="{esc(s)}" title="{esc(s)}">' for n, _, s in [SETS[0], SETS[1], SETS[2], SETS[4], SETS[5], SETS[6]])

ADD_AFTER = {'Career ladder': exam_html, 'Armor': sets_html, 'Hospital-themed mobs': mobs_html, 'Upgrades and room blocks': room_html}

# ---------- assemble ----------
out = []
for s in sections:
    if s['title'] in SKIP: continue
    out.append((s['lvl'], s['title'], ''.join(s['body']) + ADD_AFTER.get(s['title'], '')))
    if s['title'] == 'Crafting tree':
        out.append((2, 'Items and recipes', '<div id="items-app"></div>'))
nav = ''.join(f'<a href="#{slug(t)}">{esc(t.split(" (")[0])}</a>' for l, t, _ in out if l == 2)
body = ''
open_sec = False
for l, t, b in out:
    if l == 2:
        if open_sec: body += '</section>'
        body += f'<section id="{slug(t)}"><h2>{esc(t)}</h2>{b}'; open_sec = True
    else:
        body += f'<h3 id="{slug(t)}">{esc(t)}</h3>{b}'
body += '</section>'

tpl = open(os.path.join(os.path.dirname(os.path.abspath(__file__)), 'template.html'), encoding='utf-8').read()
page = (tpl.replace('{{INTRO}}', ''.join(intro)).replace('{{NAV}}', nav).replace('{{BODY}}', body)
        .replace('{{HERO}}', hero_figs).replace('{{ITEMS}}', json.dumps(ITEMS).replace('</', '<\\/'))
        .replace('{{ICONS}}', json.dumps(icons)).replace('{{KINDS}}', json.dumps(KINDS)).replace('{{NAME}}', esc(NAME)))
open(OUT, 'w', encoding='utf-8').write(page)
print('wrote', OUT, len(page) // 1024, 'KB;', len(ITEMS), 'items;', sum(len(v) for v in recipes.values()), 'recipes;', len(icons), 'icons')
print('no source:', [it['n'] for it in ITEMS if not it['src']])
