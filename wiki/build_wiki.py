#!/usr/bin/env python3
"""Build the Med-bro Simulator wiki page (index.html).

The page text comes from wiki/content.md (hand-written, kept short for new players). The Download section comes
from CHANGELOG.md: its button points to the jar in download/ on main, so run tools/download_page.py and merge that first. The item cards and recipe
grids come from the mod itself: recipes, lang file and textures, plus the README's tables for where to find things.

Usage: python3 -I wiki/build_wiki.py [repo_dir] [out.html]
Re-run after content.md, the recipes or the textures change, then republish index.html.
"""
import html, json, glob, os, re, sys
from collections import Counter
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import figures as F
sys.path.insert(0, os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'tools'))
import room_furniture as furniture
import room_decor   # its pieces join furniture.PIECES
import big_furniture   # and these too

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = sys.argv[1] if len(sys.argv) > 1 else os.path.dirname(HERE)
OUT = sys.argv[2] if len(sys.argv) > 2 else os.path.join(HERE, 'index.html')
RES = os.path.join(ROOT, 'src/main/resources')
if not os.path.isdir(RES): RES = os.path.join(ROOT, 'source/src/main/resources')
TEX = os.path.join(RES, 'assets/hospimc/textures')
EQ = os.path.join(TEX, 'entity/equipment')
MC = os.path.join(RES, 'assets/minecraft/textures/entity')
SKIP = {'About', 'Building', 'Pacing (how long things take)', 'Config'}
NAME = 'Med-bro Simulator'

readme = open(os.path.join(ROOT, 'README.md'), encoding='utf-8').read()
readme = readme.replace('Facturation department', 'Facturatie').replace('Facturatie', 'Facturation department')
lang = json.load(open(os.path.join(RES, 'assets/hospimc/lang/en_us.json'), encoding='utf-8'))
esc = lambda s: html.escape(str(s), quote=True)
slug = lambda s: re.sub(r'[^a-z0-9]+', '-', s.lower()).strip('-')

# ---------- items, icons, recipes ----------
items = {}
for k, v in lang.items():
    m = re.match(r'^(item|block)\.hospimc\.(\w+)$', k)
    if m and not m.group(2).startswith('examiner_') and m.group(2) not in ('prescription', 'bouwhek', 'emergency_generator', 'next_button', 'number_743', 'kerstcadeau'):   # four never leave the bouwwerf, the last is only thrown by De Kerstman
        items[m.group(2)] = v
blocks = {k for k in items if f'block.hospimc.{k}' in lang}

def block_faces(i):
    side = os.path.join(TEX, 'block', i + '_side.png'); top = os.path.join(TEX, 'block', i + '_top.png')
    one = os.path.join(TEX, 'block', i + '.png')
    if os.path.exists(side): return F.icon(side), F.icon(top if os.path.exists(top) else side)
    if os.path.exists(one): return F.icon(one), None
    return None, None

icons, cubes = {}, {}
drawn = {n for n in furniture.PIECES if n in items} | {'paaz_couch', *furniture.LONG}   # blocks with a real shape: a picture of the model
for i in items:
    if i in drawn:
        icons[i] = cubes[i] = F.uri(furniture.picture(i, 96))
        continue
    p = os.path.join(TEX, 'item', i + '.png')
    if i.endswith(('_stairs', '_slab')) and i in blocks: icons[i] = F.icon(os.path.join(TEX, 'block', i.rsplit('_', 1)[0] + '.png')); continue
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
    if d['type'] == 'minecraft:stonecutting': continue   # the crafting recipe is enough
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

def parse(text):
    lines = text.split('\n'); sections = []; intro = []; cur = None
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
        if re.match(r'^\d+\. ', ln):
            lst = []
            while i < len(lines) and (re.match(r'^\d+\. ', lines[i]) or (lines[i].startswith('   ') and lines[i].strip())):
                if re.match(r'^\d+\. ', lines[i]): lst.append(re.sub(r'^\d+\. ', '', lines[i]))
                else: lst[-1] += ' ' + lines[i].strip()
                i += 1
            emit('<ol>' + ''.join(f'<li>{inline(t)}</li>' for t in lst) + '</ol>'); continue
        if re.match(r'^\s*[*-] ', ln):
            lst = []
            while i < len(lines) and (re.match(r'^\s*[*-] ', lines[i]) or (lines[i].startswith('  ') and lines[i].strip() and not lines[i].strip().startswith('|'))):
                if re.match(r'^\s*[*-] ', lines[i]): lst.append(re.sub(r'^\s*[*-] ', '', lines[i]))
                else: lst[-1] += ' ' + lines[i].strip()
                i += 1
            emit('<ul>' + ''.join(f'<li>{inline(t)}</li>' for t in lst) + '</ul>'); continue
        mph = re.fullmatch(r'\{\{(\w+(?::\w+)?)\}\}', ln.strip())
        if mph: emit('@@' + mph.group(1) + '@@'); i += 1; continue
        if not ln.strip(): i += 1; continue
        para = [ln.strip()]; i += 1
        while i < len(lines) and lines[i].strip() and not re.match(r'^(#|\s*[*-]\s|\d+\.\s|\s*\||```)', lines[i]):
            para.append(lines[i].strip()); i += 1
        emit(f'<p>{inline(" ".join(para))}</p>')
    return intro, sections

parse(readme)  # fills `tables`, used for where to find each item

# ---------- where to get each item ----------
src = {k: [] for k in items}
def add(iid, s):
    if iid in src and s not in src[iid]: src[iid].append(s)
shop_n = 0
for sec, tl in tables.items():
    for rows in tl:
        hdr = [h.lower() for h in rows[0]]
        col = lambda name: next((k for k, h in enumerate(hdr) if h.startswith(name)), None)
        where, who, room, get, price, how = col('where'), col('who') if col('who') is not None else (col('class') if 'weapon' in hdr else None), col('room block'), col('you get'), col('price'), col('how to get')
        for r in rows[1:]:
            if len(r) < len(hdr): continue
            if where is not None and sec.startswith('Resources'):
                for part in re.split(r'\s*/\s*', r[0]):
                    add(find_id(part), f'Loot: {r[where]}' + (f' (worth {r[1]} when studied)' if 'XP' in r[1] else ''))
            elif who is not None:
                iid = find_id(r[0].split('(')[0])
                if iid: add(iid, f'Works for: {r[who]}')
            elif room is not None:
                need = col('needs nearby')
                add(find_id(r[room]), f'Room block of the {r[0]} room, bought in the hospital menu.' + (f' Needs nearby: {r[need]}.' if need is not None else ''))
            elif get is not None and price is not None and sec == 'Shops':
                shop = 'Pharmacy' if 'xp value' not in hdr else 'Facturation department'
                g = re.sub(r'^\d+\s+', '', r[get]); add(find_id(g), f'{shop}: {r[get]} for {r[price]}')
            elif how is not None:
                add(find_id(r[0]), r[how] if r[how] != 'loot only' else 'Loot only: call mini-bosses and supply crates')
EXTRA = {
    'kerstmuts': 'Dropped by De Kerstman, and now and then by patients who wear one (24 December to 6 January).',
    'ereloonnota': 'Call loot (unpaid invoice): filed as euros when you stand in your own hospital.',
    'casusverslag': 'Call loot (case report): study it for 40 XP. The Klinisch bioloog also makes them from 6 Blood Samples.',
    'klevertje': 'Dropped by zombies (50%). Right-click your hospital receptionist with them for €3 each.',
    'dafalgan': 'Dropped by any hostile monster you kill (4%).',
    'perfusie': 'Dropped by any hostile monster you kill (2%).',
    'eastpak': 'Backpack (open with B). Sold at the Pharmacy.',
    'orgaankoelbox': 'Bigger backpack (open with B). Craft it, or mini-bosses of Geel calls and up (15%).',
    'mug_rugzak': 'Biggest backpack (open with B). Rood (10%) and Code Zwart (30%) mini-bosses.',
    'de_boron': 'Very rare loot only: bosses who throw it on Oranje calls and up (5 to 10%), the best structure chests (1%), Legendary supply crates (2%) and Rare ones (0.5%), player-killed monsters (1 in 2000). Stays in your hand when thrown.',
    'huismiddeltje': 'What a vanilla potion turns into when it has no medication match.',
    'volle_bedpan': 'What a vanilla thrown potion turns into when it has no medication match.',
    'vervallen_dafalgan': 'Thrown by witches only, never sold.',
    'vaccine': 'Pandemic finale only: the vaccine button on a working Lab Bench (3 Blood Samples, 2 Textbooks, 1 Adrenaline Shot, 4 ECTS from the shared storage) makes 3.',
    'patient_gown': 'Sometimes dropped by an Escaped Patient (rare zombie variant). Leather level.',
    'coffee': 'Free from a working Cafeteria: 2 every 5 minutes, more at higher levels.',
    'supply_crate': 'Hidden in small structures such as villages and mineshafts. The Helipad also brings one a day when the first member clocks in.',
    'rare_supply_crate': 'Hidden in structures, most often the harder ones. A Helipad delivery is a Rare one 10% of the time.',
    'legendary_supply_crate': 'Hidden in one in four of the hardest structures: ancient and end cities, bastions, mansions, trial chambers, strongholds, ocean monuments.',
    'training_position': 'Also: rare ★ monsters (15%), ★★ ones (40%) and killing a tier 4+ player (25%).',
    'riziv_number': 'Also: rare ★ monsters (5%), ★★ ones (20%). Never sold.',
    'patient_file': 'Also: curing sick villagers (2 each), surviving on call, rare mob variants, players you kill.',
    'reception_desk': 'Place it and right-click it to open your praktijk.',
    'bouwvergunning': 'Bought at the Reception Desk of a UZ: €5.000 for the first, €1.000 more for each next one, 8 at most.',
    'exam_pencil': 'Comes in the starter kit for new players.',
    'study_desk': 'Turns XP items into career XP and holds the exam buttons.',
}
for k, v in EXTRA.items(): add(k, v)
for k in ('morgue_drawer', 'waiting_patient'): add(k, 'Take it home from the Jessa Ziekenhuis bouwwerf.')
for k in items:
    if k in recipes: src[k].insert(0, 'Crafted, see the recipe.')

# Item kinds come from how ModItems registers each item, so new items sort themselves.
JAVA = os.path.join(os.path.dirname(RES), 'java/nl/hospimc')
mi = open(os.path.join(JAVA, 'registry/ModItems.java'), encoding='utf-8').read()
helper = {m.group(2): m.group(1) for m in re.finditer(r'= ([a-zA-Z]+)\("([a-z_]+)"', mi)}
backpacks = set(re.findall(r'register\("([a-z_]+)", p -> new nl\.hospimc\.item\.BackpackItem', mi))
meds = set(re.findall(r'^\s+[A-Z_]+\("([a-z_]+)"', open(os.path.join(JAVA, 'item/Medication.java'), encoding='utf-8').read(), re.M))
for m in re.finditer(r'trinket\("([a-z_]+)".*?"[^"]*"\);', mi, re.S):   # trinket bonus and perk lines
    texts = re.findall(r'bonus\([^;]*?, "([^"]+)"\)', m.group(0))
    perk = re.search(r'Perk\.\w+, "([^"]+)", "', m.group(0))
    if perk: texts.append(perk.group(1))
    if texts: src.setdefault(m.group(1), []).append('Bonus: ' + ', '.join(texts))
def kind(i):
    h = helper.get(i)
    if i in ('amputation_saw', 'da_vinci_arm'): return 'Ultimate'
    if i == 'bone_saw': return 'Instrument'
    if h in ('armor', 'classArmor', 'oddArmor') or i == 'student_pass': return 'Armor'
    if h == 'trinket': return 'Trinket'
    if h == 'ultimate': return 'Ultimate'
    if i in backpacks: return 'Backpack'
    if i in meds: return 'Medication'
    if i in ('sterile_steel','medical_fabric','surgical_kit','circuit_board'): return 'Component'
    if i in blocks: return 'Block'
    if i in ('bandage','pill_strip','blood_sample','ects','textbook','adrenaline','patient_file','casusverslag'): return 'XP resource'
    if i in ('training_position','riziv_number'): return 'Key item'
    if i in ('de_boron','hospital_badge','surgical_scissors'): return 'Throwable'
    if h == 'weapon': return 'Instrument'
    return 'Misc'
for i in items:
    if kind(i) == 'Trinket' and i not in ('decaansring', 'trouwring_uit_de_buik'): add(i, 'Trinket slot. Drops from call patients and mini-bosses; rarer ones on harder calls.')
    if kind(i) == 'Medication' and not src[i]: add(i, 'Medication, the mod\'s potions: Pharmacy, loot, or thrown by witches.')
for i in ('decaansring', 'trouwring_uit_de_buik'): add(i, 'Trinket slot. Only from Code Zwart calls.')
KINDS = ['XP resource','Key item','Component','Instrument','Throwable','Ultimate','Armor','Trinket','Backpack','Medication','Block','Misc']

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
CLASS_SETS = [('surgeon','Chirurg','Surgeon set'), ('anesthesia','Anesthesist','Anesthesia set'),
        ('consultant','Internist','Medicine consultant set'), ('radiology','Radioloog','Lead apron set'), ('huisarts','Huisarts','Huisarts set')]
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
def cube(i):
    if i in drawn: return f'<img src="{cubes[i]}" alt="" style="width:96px;height:96px">'
    s, t = cubes[i]
    return f'<div class="cube"><i style="background-image:url({t})"></i><i style="background-image:url({s})"></i><i style="background-image:url({s})"></i></div>'
room_html = '<div class="figs">' + ''.join(f'<a class="fig blk" href="#item-{i}">{cube(i)}<figcaption><b>{esc(items[i])}</b></figcaption></a>' for i in sorted(cubes, key=lambda i: items[i])) + '</div>'
hero_figs = ''.join(f'<img src="{fig(F.humanoid(EQ, n))}" alt="{esc(s)}" title="{esc(s)}">' for n, _, s in [SETS[1], SETS[2], CLASS_SETS[0], CLASS_SETS[1], CLASS_SETS[3], CLASS_SETS[4]])

BLOCKS = {'fig:sets': '<div class="figs">' + ''.join(figcard(F.humanoid(EQ, n), s, t) for n, t, s in CLASS_SETS) + '</div>',
          'fig:rooms': room_html, 'fig:exams': exam_html, 'fig:mobs': mobs_html, 'items': '<div id="items-app"></div>'}
# ---------- download section, from CHANGELOG.md ----------
GH = 'https://github.com/etukanov/med-bro-simulator'
log = re.sub(r'<!--.*?-->', '', open(os.path.join(ROOT, 'CHANGELOG.md'), encoding='utf-8').read(), flags=re.S)
versions = [(v, date, '<ul>' + ''.join(f'<li>{inline(b)}</li>' for b in re.findall(r'^- (.+)$', text, re.M)) + '</ul>')
            for v, date, text in re.findall(r'^## (\d[\w.]*) \((.+?)\)$(.*?)(?=^## |\Z)', log, re.M | re.S)]
NEWEST, newest_date, newest_html = versions[0]
if not os.path.exists(os.path.join(ROOT, f'download/med-bro-simulator-{NEWEST}.jar')): sys.exit(f'No {NEWEST} jar in download/: run tools/download_page.py first.')
mc = re.search(r'^minecraft_version=(.+)$', open(os.path.join(ROOT, 'gradle.properties'), encoding='utf-8').read(), re.M).group(1).strip()
ext = lambda url, t, cls='': f'<a{cls} href="{url}" target="_blank" rel="noopener">{t}</a>'
BLOCKS['download'] = (
    f'<div class="dl"><div>{ext(f"{GH}/raw/main/download/med-bro-simulator-{NEWEST}.jar", f"Download {NEWEST}", " class=btn")}'
    f'<p>For Minecraft {mc}, {esc(newest_date)}. Button not working? Get the jar from the {ext(GH + "/tree/main/download", "download page on GitHub")}.</p></div>'
    f'<ol><li>Install {ext("https://fabricmc.net/use/installer/", "Fabric")} for Minecraft {mc}.</li>'
    f'<li>Put the Med-bro jar and {ext("https://modrinth.com/mod/fabric-api", "Fabric API")} in your <code>mods</code> folder.</li>'
    '<li>Updating? Take the old Med-bro jar out first.</li><li>The server and every player need the same version.</li></ol></div>'
    f'<h3 id="new-in-this-version">New in {NEWEST}</h3>{newest_html}<h3 id="older-versions">Older versions</h3>'
    + ''.join(f'<details class="ver"><summary><b>{v}</b> <span>{esc(d)}</span></summary>{h}</details>' for v, d, h in versions[1:]))

content = open(os.path.join(HERE, 'content.md'), encoding='utf-8').read()
intro, sections = parse(content)
fill = lambda h: re.sub(r'@@([\w:]+)@@', lambda m: BLOCKS.get(m.group(1), ''), h)
intro = [fill(h) for h in intro]
out = [(s['lvl'], s['title'], fill(''.join(s['body']))) for s in sections]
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
        .replace('{{ICONS}}', json.dumps(icons)).replace('{{KINDS}}', json.dumps(KINDS)).replace('{{VERSION}}', NEWEST).replace('{{NAME}}', esc(NAME)))
open(OUT, 'w', encoding='utf-8').write(page)
print('wrote', OUT, len(page) // 1024, 'KB;', len(ITEMS), 'items;', sum(len(v) for v in recipes.values()), 'recipes;', len(icons), 'icons')
print('no source:', [it['n'] for it in ITEMS if not it['src']])
