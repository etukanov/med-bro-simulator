# Med-bro Simulator

A Fabric mod for Minecraft **26.4.1** (Fabric Loader 0.20.1+, Fabric API 0.170.0+26.4.1, Java 25).
Everyone on the server needs the mod and Fabric API installed, since it adds new items and blocks.

(Formerly HospiMC. The internal mod id and namespace stay `hospimc`, so existing worlds, items and commands keep working.)

You start as a *Geneeskunde-aspirant* and work your way up to Specialist or Huisarts by gathering
resources out in the world and bringing them home safely ("extraction"): whatever you carry is lost
when you die, and only resources you study at a Study Desk count towards your career.

Every player gets the **Med-bro Simulator Encyclopedia** (a written book) on their first join. It explains everything
below in short pages (key words in bold), starting with a clickable table of contents; every page has a "◀ Contents" button back to it. Lost it? `/career guide` gives a new copy.

## Career ladder

| Tier | Class | XP needed | Also needs | Instruments unlocked | Examiner to beat |
|---|---|---|---|---|---|
| 0 | Geneeskunde-aspirant | — | — | Exam Pencil | — |
| 1 | Geneeskunde student | 100 | — | Reflex Hammer, Tongue Depressor | Admission Exam Proctor |
| 2 | Stagiair | 350 | — | Stethoscope | Professor of Anatomy |
| 3 | Co-assistent | 900 | White Coat | Syringe | Clinical Skills Examiner |
| 4 | ASO | 2000 | Training Position | Suture Needle | Head of Department |
| 4 | HAIO | 2000 | Training Position | Blood Pressure Cuff | Head of Department |
| 4 | ANIOS (special class) | 1500 | — | Pager | Head of Department |
| 5 | Specialist Interne Geneeskunde (from ASO) | 4500 | RIZIV Number | Defibrillator, Oxygen Tank | RIZIV Board Examiner |
| 5 | Specialist Heelkunde (from ASO) | 4500 | RIZIV Number | Scalpel, Bone Saw, Surgical Scissors | RIZIV Board Examiner |
| 5 | Huisarts (from HAIO) | 4500 | RIZIV Number | Doctor's Bag, Prescription Pad | RIZIV Board Examiner |

* XP is lifetime XP; promoting does not spend it. Training Positions and RIZIV Numbers are used up when you pass;
  the White Coat is armor you keep (you just need to own one).
* ANIOS is cheaper and needs no training position. An ANIOS can later still become ASO or HAIO.
* Each tier adds +1 heart of max health and +0.5 melee damage (configurable).
* **Exams are boss fights.** Open a Study Desk and click the exam button in its bottom row. An examiner
  spawns next to you with a boss bar; defeat them within 5 minutes to be promoted. If you die, leave, or run out of time,
  you fail but keep your key items.
* **Examiners** wear their own outfits, so each one looks like who they are:

| Exam for | Examiner | Looks like | HP | Hit | Armor | Special |
|---|---|---|---|---|---|---|
| Student | Admission Exam Proctor (zombie) | gray cardigan, round glasses, gray mustache, clipboard | 35 | 2 | 0 | — |
| Stagiair | Professor of Anatomy (skeleton) | lab coat, red bow tie, mortarboard and glasses on the skull, swings a bone | 55 | 4 | 2 | fast |
| Co-assistent | Clinical Skills Examiner (zombie) | royal blue scrubs, navy cap, stethoscope | 70 | 5 | 4 | hard to knock back |
| ASO / HAIO / ANIOS | Head of Department (zombie) | black suit, gold tie, gold glasses, slicked gray hair | 110 | 7 | 6 | Resistance I; pages 2 Junior Residents every 20 s (max 4) |
| Specialist / Huisarts | RIZIV Board Examiner (wither skeleton) | judge's wig, black robe with gold chain and red bands | 170 | 7 | 8 | Resistance I, wither on hit, speeds up at half health |

  **Tuning check** (challenger with the best gear of the tier below; "real" assumes you hit about half the time):

| Exam | Challenger | Your DPS | Your HP / armor | Kill time pure → real | Damage you take |
|---|---|---|---|---|---|
| Student | Aspirant, Exam Pencil, Hoodie + Jeans | 4 | 20 / 5 | 9 s → ~20 s | ~1.6 per hit, about 16 of 20 HP |
| Stagiair | Student, Tongue Depressor, Scrubs | 7.8 | 22 / 12 | 7 s → ~15 s | ~2.1 per hit, about 16 of 22 HP |
| Co-assistent | Stagiair, Stethoscope, White Coat set | 9 | 24 / 14 | 9 s → ~18 s | ~2.2 per hit, about 20 of 24 HP |
| Tier 4 | Co-assistent, Syringe (+ self-heal 4 ♥/10 s), White Coat set | 12 | 26 / 14 | 12 s → ~22 s | ~3.1 per hit; ~15–20 of 26 HP after heals, plus the residents |
| Tier 5 | Tier 4 class, Suture Needle (+ stitch), Reinforced Coat | 13.6 | 28 / 15 | 17 s → ~30 s | ~2.8 per hit plus wither; you need your heals, bandages or coffee |

  Every exam should be won with a little health left if you fight well, and lost if you just stand still and trade hits.
  A Lecture Hall in your base takes 25% off the examiner's health.
* **Switching class.** At tier 4 and 5 you can retrain to another class of the same tier from the Study Desk
  (the 🔄 buttons bottom right), without an exam: ASO ↔ HAIO ↔ ANIOS costs 6 Patient Files; Surgeon ↔ Internist ↔
  Huisarts costs 1 Training Position + 6 Patient Files (instead of a RIZIV Number and an exam). You still need the
  XP of the new class (for example 2000 to go from ANIOS to ASO). You can then craft and use the new class's instruments; armor from your old class comes off.

## Instruments (class weapons)

Instruments are unbreakable and only work for the right classes; anyone else does no damage with them.
**You craft every instrument yourself**; nothing is handed out on promotion (only the Exam Pencil comes in the
starter kit, so a new player can fight from minute one). Anyone can craft any instrument, so you can prepare the
next one before your exam or craft one for a teammate, but it only works for its class. When you are promoted, chat
lists the recipes of your new instruments; `/career instrument` shows them again. All recipes are shapeless:

| Instrument | Tier | Recipe |
|---|---|---|
| Exam Pencil | 0 | Stick + Coal |
| Tongue Depressor | 1 | 2 Sticks + Planks |
| Reflex Hammer | 1 | Iron Ingot + Slime Ball + Stick |
| Stethoscope | 2 | 2 Iron Ingots + 2 String + Copper Ingot |
| Syringe | 3 | Sterile Steel + Glass Bottle + Pill Strip + Blood Sample |
| Suture Needle | 4 | 2 Sterile Steel + Diamond + String + Bandage |
| Blood Pressure Cuff | 4 | 2 Medical Fabric + Diamond + Sterile Steel |
| Pager | 4 | Circuit Board + Diamond + 2 Iron Ingots |
| Defibrillator | 5 | 2 Circuit Boards + 2 Diamonds + 2 Copper Ingots + Patient File |
| Oxygen Tank | 5 | 2 Iron Blocks + 2 Sterile Steel + 2 Diamonds + Patient File |
| Scalpel | 5 | Surgical Kit + 2 Sterile Steel + 2 Diamonds + Patient File |
| Bone Saw | 5 | Surgical Kit + 2 Sterile Steel + 2 Diamonds + Bone Block + Patient File |
| Surgical Scissors ×4 | 5 | Shears + Sterile Steel + Bandage |
| Doctor's Bag | 5 | 3 Leather + Medical Fabric + Surgical Kit + 2 Diamonds + Patient File |
| Prescription Pad | 5 | 3 Paper + Book + Ink Sac + 2 Diamonds + Patient File |

Costs climb with the tier: vanilla materials at tier 0–2, one crafted component from tier 3, a diamond plus
components at tier 4, and 2 diamonds + components + a Patient File at tier 5 (the ultimates above that cost
netherite and RIZIV Numbers). Instruments are dropped on death like everything else, so a death costs you a re-craft.

Damage is per hit before the tier bonus; DPS = damage × attacks per second.

| Instrument | Who | Damage | Speed | DPS | On hit | Right-click (cooldown) |
|---|---|---|---|---|---|---|
| Exam Pencil | everyone | 2 | 2.0 | 4 | — | cram session: Speed I 8s (30s) |
| Tongue Depressor | student+ | 2.5 | 2.6 | 6.5 | — (fast jabs) | — |
| Reflex Hammer | student+ | 5 | 1.2 | 6 | extra knockback, 30% slowness | — |
| Stethoscope | stagiair+ | 4.5 | 1.6 | 7.2 | — | players and hostile mobs within 20 blocks glow for 10s; diagnoses sick villagers (30s) |
| Syringe | co-assistent+ | 4 | 2.2 | 8.8 | Poison II 3s | heal yourself 4 ♥ or a teammate 6 ♥ (10s) |
| Suture Needle | ASO + specialists | 6 | 1.7 | 10.2 | slowness II + weakness 2.5s | stitch yourself: +6 ♥ and Absorption II (20s) |
| Blood Pressure Cuff | HAIO + Huisarts | 6.5 | 1.5 | 9.8 | Slowness III 2s | cure poison, bleeding and slowness, +2 ♥ (15s) |
| Pager | ANIOS | 6 | 1.6 | 9.6 | — | 15s Speed II, Strength I, Haste II, then 10s burnout (60s) |
| Defibrillator | Specialist Interne | 7 | 1.6 | 11.2 | spark | shock: 7 damage + knockback within 5 blocks, teammates +6 ♥ (15s) |
| Oxygen Tank | Specialist Interne | 8.5 | 1.0 | 8.5 | heavy knockback, Slowness I 1.5s | **code blue**: everyone within 8 blocks is taunted (mobs attack you, players glow 6s + Slowness I 3s); you get Resistance I + Absorption I 6s (25s) |
| Scalpel | Specialist Heelkunde | 6 | 2.0 | 12 | Bleeding 4s | **throw it**: 6 damage + bleeding, it comes straight back (4s) |
| Bone Saw | Specialist Heelkunde | 12 | 0.7 | 8.4 | bleeding 3s, **disables shields 5s** | — |
| Surgical Scissors (consumable, stack of 16) | Specialist Heelkunde | — | — | — | — | **throw a fan of 3 blades**, 2.5 damage + Bleeding 2s each, all three can hit (1.5s). Shears + Sterile Steel + Bandage → 4 |
| Doctor's Bag | Huisarts | 8.5 | 1.2 | 10.2 | — | house call: Speed III + invisibility for 6s (20s) |
| Prescription Pad | Huisarts | 3 | 1.6 | 4.8 | — | throw a prescription: enemies get Weakness + Slowness II for 8s, teammates a little Speed (1.5s) |

Everyone also has two throwables: **Boron & Boulpaep 4th edition** (the physiology textbook: 5 damage + nausea, crafted 4 at a time) and the
**Hospital Badge** (shuriken, 3 damage, fast; Iron Ingot + Paper + String → 8 badges).

### Ultimate weapons (one per specialist)

Three netherite-level weapons, **each locked to one specialist**, like the instruments. They are very
expensive, and like everything else you drop them when you die. Each recipe (shapeless) is
**2 Netherite Ingots + 2 RIZIV Numbers + 1 Training Position + 2 Patient Files** plus two items of its own:

| Ultimate | Who | Own items | Damage | Speed | DPS | Effect |
|---|---|---|---|---|---|---|
| Prescription Pen | Huisarts | Sterile Steel, Ink Sac | 5 | 2.4 | 12 | +3 damage from behind; **lifesteal**: heals you 1 HP per hit (2 HP from behind) |
| Amputation Saw | Specialist Heelkunde | Surgical Kit, Bone Block | 14 | 0.9 | 12.6 | Bleeding II 4s, disables shields 5s |
| MRI Magnet | Specialist Interne | Circuit Board, Lodestone | 9 | 1.0 | 9 | slowness on hit. Right-click (20s): pull enemies within 10 blocks to you, mobs target you, you get Resistance I + Absorption II for 6s |

### Shields (anyone)

| Shield | Recipe | Blocks | Durability |
|---|---|---|---|
| Clipboard | Planks–Iron Nugget–Planks / Planks–Paper–Planks / 3 Planks | melee fully, projectiles (badges, scissors, Boron & Boulpaep, arrows) by half | 150 |
| Lead X-ray Shield | Sterile Steel–Iron Block–Sterile Steel / Sterile Steel–Medical Fabric–Sterile Steel / Sterile Steel at the bottom | everything in front fully, and projectiles from almost any side; the Bone Saw disables it for half as long | 500 |

Both are normal shields: hold right-click to block. They slow you down no more than a vanilla shield does.

Teammates are players on the same vanilla scoreboard team (`/team add`, `/team join`).

## Class balance overview

Each tier adds +1 heart and +0.5 melee damage, so a tier 5 doctor has 15 hearts and +2.5 damage on
every hit. Within a tier the classes are roughly equal but strong in different ways.

| Tier | Class | Melee DPS | Best armor (bonus) | Strength | Weakness |
|---|---|---|---|---|---|
| 0 | Aspirant | 4 | Hoodie + Jeans, leather (Student Pass: Speed I) | fast, cheap | weakest at everything |
| 1 | Student | 6–6.5 | Scrubs, chainmail (XP items fly to you) | choice of fast stick or knockback hammer | no healing |
| 2 | Stagiair | 7.2 | White Coat set, iron (+10% study XP) | finds players and monsters within 20 blocks | low damage for the tier |
| 3 | Co-assistent | 8.8 | White Coat set, iron (+10% study XP) | poison and heals (self and team) | short range only |
| 4 | ASO | 10.2 | Reinforced Coat (instruments recharge 25% faster) | best duelist: control + self-heal | no team support |
| 4 | HAIO | 9.8 | Reinforced Coat | hard slowness, cures debuffs | lowest damage of tier 4 |
| 4 | ANIOS | 9.6 (much more during the Pager burst) | Reinforced Coat | cheapest tier 4 (1500 XP), big 15s burst | burnout after the burst |
| 5 | Specialist Heelkunde (damage) | 12, about 23 with tier bonus and set | Surgeon set (Strength I, Haste II, every melee hit makes the target bleed) | highest damage, ranged scalpel and scissors, shield breaker | no healing, no damage reduction |
| 5 | Specialist Interne (tank) | 11.2, about 15 with tier bonus | Consultant set (+3 hearts, Resistance I, immune to poison/bleeding/infection, hard to knock back) | 18 hearts that count as ~22, AoE shock + team heal, Oxygen Tank taunt | lowest damage of tier 5 |
| 5 | Huisarts (thief) | 10.2, about 17 from behind | Huisarts set (Speed II, Jump Boost, no fall damage, +3 damage from behind with any weapon) | fastest, invisibility dash, Prescription Pad cripples enemies | loses a straight-up duel without the Pad |

Each specialist has its own **full armor set**, its own **instruments** and its own **ultimate**:

| Specialist | Instruments | Ultimate | Set |
|---|---|---|---|
| Surgeon (damage) | Scalpel, Bone Saw, Surgical Scissors | Amputation Saw | Surgeon set |
| Internist (tank) | Defibrillator, Oxygen Tank | MRI Magnet | Consultant set |
| Huisarts (thief) | Doctor's Bag, Prescription Pad | Prescription Pen | Huisarts set |

The Surgeon has one more item, but the scissors are a consumable you have to keep crafting.

**Tier 5 balance check** (all three at 15 hearts, set bonus on, tier bonus +2.5 per hit, rough numbers without armor):

* **With instruments:** Surgeon vs Internist is a coin flip, about 2 seconds each way (the Internist's bleed immunity
  and extra hearts cancel the Surgeon's higher damage; the shock and the scalpel throw decide it). The Huisarts loses
  face to face (it now lasts about 2 s instead of 1.7 s, with its hearts back), but wins by opening from invisibility
  behind the target and landing the Prescription Pad (Weakness takes 4 off every enemy hit).
* **With ultimates:** Surgeon with the Amputation Saw does about 21 DPS plus Bleeding II. Huisarts with the Pen does
  about 18 DPS and heals 2.4 HP/s back (about 25 DPS and 4.8 HP/s from behind). Face to face the Surgeon wins by a hair
  (about 1.5 s vs 1.7 s); from behind the Huisarts wins. Internist with the MRI Magnet does about 11.5 DPS, but its
  pull gives it 8 Absorption HP, so the Surgeon needs about 2.6 s, the same time the Internist needs: coin flip.
  The Huisarts's lifesteal outlasts the Internist's low damage, so the Huisarts edges that one, especially with the Pad.
* Result: a rock-paper-scissors triangle. The Surgeon beats the Huisarts face to face, the Huisarts outlasts the
  Internist, and the Internist and Surgeon are even. Teams decide fights, not one class.

**Balance changes in this version:** the ultimates are class-exclusive again (Pen: Huisarts, Saw: Surgeon,
Magnet: Internist). New Internist instrument: the Oxygen Tank. The Huisarts has its 2 missing hearts back (15 hearts,
like the others); to compensate, the Pen's lifesteal went from 1.5/2.5 to 1/2 HP. The MRI Magnet's pull now gives
Resistance I instead of II (the Internist set already gives Resistance I, so the Absorption is what counts).

**Earlier balance changes:** Scalpel 9 → 6 damage and Bleeding II 5s → Bleeding I 4s (it was
about 50% stronger than any other tier 5 weapon; it gained the throw instead). Pager burst Strength II →
Strength I. Suture Needle a bit slower (12 → 10.2 DPS). Defibrillator and Blood Pressure Cuff a bit
faster, Doctor's Bag +0.5 damage, Bone Saw 13 → 12.

## Crafting tree

XP resources (bandages up to patient files) and the key items (Training Position, RIZIV Number) stay **loot only**,
so nobody can farm XP at a crafting table. Equipment is crafted, and the specialised gear needs four
crafted **components** (they have no XP value):

| Component | Recipe (shapeless) | Used for |
|---|---|---|
| Sterile Steel ×2 | 2 Iron Ingots + Pill Strip + Coal (or Charcoal) | most tier 3–5 instruments, Surgical Kit, Circuit Board, Surgical Scissors, Lead X-ray Shield, Helipad, Prescription Pen |
| Medical Fabric ×2 | 2 White Wool + Bandage + String | Blood Pressure Cuff, Doctor's Bag, Reinforced Coat, consultant set, Lead X-ray Shield |
| Surgical Kit | 2 Sterile Steel + 2 Bandages + Leather | Scalpel, Bone Saw, Doctor's Bag, surgeon set, Operating Room, Amputation Saw |
| Medical Circuit Board | 2 Redstone + Gold Ingot + Sterile Steel | Pager, Defibrillator, ICU, Radiology, Helipad, MRI Magnet |

```
Iron + Pill Strip ─► Sterile Steel ─┬─► Surgical Kit ─► Surgeon set, Operating Room, Amputation Saw
                                    ├─► Circuit Board ─► ICU, Radiology, Helipad, MRI Magnet
                                    └─► Scissors, Lead Shield, Helipad, Prescription Pen
White Wool + Bandage ─► Medical Fabric ─► Reinforced Coat, Consultant set, Lead Shield
```

## Pacing (how long things take)

Assuming about **3 hours of play per day** and an active player earning roughly 700–800 career XP per hour
(looting, mobs, patients, night shifts; hospital bonuses included). These are estimates, not measured in play:

| Goal | XP | About |
|---|---|---|
| Student | 100 | 10 min |
| Stagiair | 350 | 30 min |
| Co-assistent | 900 | 1.2 h |
| ASO / HAIO (ANIOS 1500) | 2000 | 2.7 h, end of day 1 |
| Specialist / Huisarts | 4500 | 6 h, end of day 2 |

Hospital XP comes only from studying, about 550 per member per hour:

| Hospital tier | Hospital XP | Team of 2 | Solo |
|---|---|---|---|
| Kliniek | 2000 | 2 h (day 1) | 3.5 h (day 2) |
| Regionaal Ziekenhuis | 6000 | 5.5 h (day 2) | 11 h (day 4) |
| UZ | 12000 | 11 h (day 4) | 22 h (day 7+) |

On top of the XP, every room of the current tier must be built and working before the next upgrade, so a UZ
also takes the materials for eleven rooms. Facturation department can turn euros (from klevertjes and spare ores) into a few hundred XP per hour at most. Key items (Training Positions, RIZIV Numbers) come from rare mobs,
good structures and PvP, and can slow a career down further.

## Resources (where to find them)

| Item | XP value | Where | Right-click |
|---|---|---|---|
| Bandage | 2 XP | chests, mobs, supply crates, pharmacy | +2 ♥ |
| Pill Strip | 3 XP | chests, supply crates, pharmacy | regeneration |
| Blood Sample | 5 XP | hostile mobs (35%) | — |
| ECTS Credit | 10 XP | chests, supply crates | — |
| Medical Textbook | 15 XP | chests (better in temples, shipwrecks…) | — |
| Adrenaline Shot | 20 XP | temples, outposts, supply crates | speed + strength |
| Patient File | 25 XP | treating sick villagers; players you kill (1 + their tier) | — |
| Training Position / RIZIV Number | key items | rarer the better the structure; supply crates | — |
| White Coat | key item + armor | loot, or crafted (see below) | wear it |

Ancient cities, end cities, bastions, mansions, trial chambers and strongholds have the best loot.

**Supply crates** are crafted, not dropped from the sky: Chest + 2 Bandages + 1 Pill Strip + 1 ECTS Credit
(shapeless). Place it and right-click to open it for a random roll of medical loot (sometimes a key item).
Mine it instead to pick it up unopened. Operators can still scatter crates with `/career admin drop`.

## Study Desk (your career XP)

Crafted from 1 Book over 5 Planks (table shape: ` B ` / `PPP` / `P P`). Right-click it, put your XP items
in the top two rows, and close the menu: the items turn into career XP, and the same amount goes to your
hospital's XP. Other items are handed back. Bonuses: +25% with a working Lab, +10% with a Lab Technician,
+10% in a UZ, +10% with the White Coat set. The bottom row shows your class and XP, a button for each exam you can take next, and at tier 4 and 5 the buttons to switch class.

## Coffee

Hospital Coffee: 2 Cocoa Beans + 1 Sugar + 1 Glass Bottle (shapeless), or free from a Cafeteria.
Drinking it gives Speed + Haste for 1:30. A third cup within 5 minutes gives you the shakes instead:
nausea, weakness and mining fatigue.

## Patients (sick villagers)

Every 90 seconds, a villager near each player may fall ill: it glows and slows down, and nearby players
get its coordinates. A Stagiair or higher right-clicks it with a **Stethoscope** to diagnose it; its name
then shows the disease and the treatment. Anyone who right-clicks it with the right item cures it and
gets 2 Patient Files, so rivals can steal a patient you diagnosed. Untreated villagers recover after 15 minutes.

| Disease | Treatment |
|---|---|
| Fracture | Bandage |
| Infection | Pill Strip |
| Anaphylactic shock | Adrenaline Shot |
| Anemia | Blood Sample |

## Hospital-themed mobs

Every hostile overworld mob gets a hospital name when it first appears (you see it when you look at it):
zombies are *Delirious Patients*, skeletons *Bone Density Cases*, creepers *Code Red*, spiders *Lab
Spiders*, witches *Quack Doctors*, endermen *Sleepwalkers*, phantoms *Insomniacs*, pillagers *Pharma
Reps*, and so on. Zombies wear patient gowns, some skeletons too. Creepers, spiders and witches have new
skins (a creeper in a gown, a spider with a red cross, a witch in a white nurse's outfit).

**Rare variants (about 1 in 60):** a gold ★ name that is always visible, 30% bigger and twice the health:
*Escaped Patient*, *Anatomy Lab Skeleton* (white coat and scrub cap), *Mass Casualty Event*, *Escaped Lab
Specimen*, *Homeopath*, *Night-Shift Ghost*, *Big Pharma* and more. Killed by a player, they drop 1–2
Patient Files, with a 15% chance of a Training Position and a 5% chance of a RIZIV Number. An Escaped
Patient sometimes drops its Patient Gown (wearable, leather level).

## On call

Some nights (40% chance) one random online player is **on call** until dawn; chat says who.

* **No sleep.** The doctor on call can't use a bed. Because they stay awake, the night can't be skipped
  by sleeping either (with the default rule that everyone must sleep): the rest of the server stays up with them.
* **Patients come to you.** Every 20 seconds 1–3 patients (themed zombies, skeletons, spiders, husks)
  turn up 14–25 blocks away, and every monster within 32 blocks goes for the doctor on call. New waves
  stop while 10 or more monsters are already around. They can be rare variants too.
* **Rewards.** Every monster the doctor kills pays +10 XP (up to 25 kills). Surviving until dawn without
  dying pays +75 XP, 2 coffees and a Patient File.

Unlike the night shift (waves at everyone's base), on call follows one player wherever they are, so
teammates can come and help. Operators: `/career admin oncall start|end`.

## Calls (raids): the extraction loop

The hospital is your guild base and every doctor is a hunter. Craft a **Spoedbord** (paper, red dye, paper over
3 planks, 2 legs of planks), place it in your hospital and right-click it to take a **call**.

1. **Take a call.** The board shows 3 calls (new ones every Minecraft day). Hospital members within 16 blocks
   come along; members who walk into the zone later join too. One call per hospital at a time.
2. **Drive to the smoke.** The address is 150–800 blocks out (by triage). A smoke column marks it and a bar at
   the top of the screen gives distance and direction.
3. **Treat the patients.** In the zone (40 blocks around the address) patients keep coming until you've killed
   enough, then the **mini-boss** turns up.
4. **Bring it home.** Everything a call pays is loot on the floor that you have to carry. Die and it lies where you
   fell, for anyone to pick up. The whole server is told roughly where you cleared the call, and **ambulance
   chasers** (Malpractice Lawyers, Debt Collectors, Rival Hospital Interns...) spawn around you every 45–65 s
   until you're back. Step inside your own hospital to **extract**.

**Loot.** *Ereloonnota* (unpaid invoice, €15 + ereloonsupplement): your secretary files them automatically
whenever you stand inside your own hospital, stolen ones included. *Casusverslag* (case report): study it for
40 XP. Call patients drop Ereloonnota's (30%), Casusverslagen (12%), klevertjes, bandages and ECTS; the
mini-boss drops a pile of both plus Patient Files, and from Oranje up a chance at a Training Position or
RIZIV Number. Extracting pays an **extraction bonus** in euros and hospital XP.

| Triage | Needs rank | Distance | Patients | Patient health / damage | Extra armor | Mini-boss loot | Extraction bonus |
|---|---|---|---|---|---|---|---|
| Groen (non-urgent) | any | 150–300 | 8 | ×1.2 / ×1.2 | +2 | 2 notas, 1 verslag | €25, 10 hospital XP |
| Geel (urgent) | Student | 250–450 | 12 | ×1.6 / ×1.5 | +5 | 4 notas, 2 verslagen | €60, 25 hospital XP |
| Oranje (very urgent) | Co-assistent | 350–600 | 16 | ×2.4 / ×2.0 | +8 (+30% knockback resistance) | 7 notas, 3 verslagen | €120, 50 hospital XP |
| Rood (life-threatening) | ASO/HAIO/ANIOS | 500–800 | 20 | ×3.5 / ×2.6 | +12 (+30% knockback resistance) | 12 notas, 5 verslagen | €250, 100 hospital XP |

Call mobs also get armor toughness (a third of the extra armor). Mini-bosses get +25% health per extra team
member, armor toughness, and from Oranje up permanent Resistance I.

**Modifiers** (+% on invoices and the extraction bonus): Pediatric Ward Outbreak (fast baby zombies, +25%),
Flu Season (hits can infect you, +25%), Strike Day (Weakness in the zone, +50%), Full Moon (twice the waves, +40%),
Power Outage (Darkness, +30%), Boron & Boulpaep Exam Week (textbook drops, the boss throws de Boron, +20%),
RIZIV Audit (boss +50% health, +60%), Hypochondriac Convention (50% more but weaker patients, +20%),
Lawyers on Site (more chasers, +75%).

**Mini-bosses:** Groen: The Hypochondriac, Drunk Student at the ER. Geel: The Chief Resident, The Patient's
Angry Mother. Oranje: Head Nurse Godelieve, Big Pharma Rep. Rood: The Medical Director, Professor Boulpaep
(throws de Boron). From Geel up they call in their Overworked Interns at half health.

**Specialised calls need the Emergency Department.** Without it the board only has routine Groen and Geel
calls (no modifiers). With a working Emergency Department a **Spoedarts** takes post at the Spoedbord and
hands out every call, up to Rood (your rank still decides what you may take).

**Structure calls (Code Zwart).** The endgame: once a working Emergency Department has a Spoedarts and a
huisarts or specialist is online, the board adds a fourth call each day that sends you into the nearest real
structure of its kind. Code Zwart patients have ×4.5 health, ×3.2 damage, +16 armor (+5 toughness) and 30%
knockback resistance; mini-bosses have 450–700 health, armor toughness and Resistance I. The zone is 64 blocks
around the structure, the fight has 30 minutes, and the mini-boss drops Patient Files, a Training Position,
Adrenaline, a 40% chance at a RIZIV Number and a 15% chance at an ultimate weapon (still class-locked).
In the Nether and the End you also have to get the loot back through a portal before you can extract.

| Call | Structure | Theme | Mini-boss | Bonus |
|---|---|---|---|---|
| Privékliniek | Woodland mansion | rich patients: vindicators, pillagers, witches | The CEO of the Private Clinic (evoker) | +100% |
| Brandwondencentrum | Nether fortress | you catch fire now and then; blazes, wither skeletons, brutes | The Head of the Burns Unit | +60% |
| Psychiatrie | Ancient city | Darkness the whole time | The Head Nurse of the Closed Ward (a Warden) | +80% |
| Hyperbare geneeskunde | Ocean monument | drowned and guardians | The Decompression Chamber (elder guardian) | +70% |
| Farmalobby | Pillager outpost | pharma reps with crossbows | The Big Pharma CEO (ravager) | +60% |
| Palliatieve zorg | End city | endermen, shulkers | Magere Hein (throws de Boron, calls interns) | +150% |

**Department doctors.** NPCs that come free with a working department (one of each per hospital, so four at
most; they don't count against the staff cap): the **Spoedarts** (Emergency), the **Dienstdoende radioloog** (Radiology:
the board shows each call's mini-boss, and call mobs and chasers glow through walls), the **Klinisch bioloog**
(Lab: right-click with 6 Blood Samples for a Casusverslag, and lab results on every extraction: +1 Casusverslag,
+2 from Oranje), and the **Anatoom-patholoog** (Pathology: when a member dies on a call, the autopsy recovers
half their Ereloonnota's and Casusverslagen into the desk storage).

**Huisbezoek bonus.** House calls are what a huisarts does: +30% extraction bonus and +50% chance on
Ereloonnota's from patients they kill on a call, to make up for the smaller ereloonsupplement (+15% against +25%).

**Ordinary mobs** in the wild pay a little: +1 XP each (+5 for a rare ★ one) and a 3% chance on an Ereloonnota,
on top of their usual drops.

Running calls are kept in memory: a server restart cancels them (what you carry stays in your inventory).
Commands: `/call` (status), `/call abandon`. Operators: `/call admin here <groen|geel|oranje|rood|zwart>` (a test
call 30 blocks away; zwart picks a random structure theme, without the structure), `/call admin boss` (skip to the mini-boss), `/call admin reroll` (new calls on the board).

**Voorschrift Liggend Vervoer** (teleport home). Shapeless: paper + Mutualiteit klevertje + redstone gives 2. Right-click
it, then stand still for 10 seconds while the ambulance comes; moving or taking damage cancels it. It drops you at
your hospital's reception desk and uses up one prescription. It can't skip the extraction risk: not usable on a call,
not while you carry Ereloonnota's or Casusverslagen, overworld only, and one ride per 10 minutes (kept through
relogs and death).

## Night shift

Every in-game night, delirious patients (tougher zombies) stagger towards the bases of players who are
home, in waves every 30 seconds. At dawn everyone who fought gets 10 XP per patient (max 80), plus 30
if they didn't die during the shift.

## Your hospital

Craft a **Reception Desk**: 3 White Wool on top, Planks – Bandage – Planks in the middle, 3 Planks at
the bottom. Place it to open your hospital:

* It claims a square area around the desk, full height. Other players can't break, place or open
  anything inside, unless they're on your team (`/team`).
* Inside your base you and teammates get regeneration; the owner also gets resistance.
* **See the border:** click *Show base border* in the desk menu (or `/career border`) to draw the edge with particles for 30 seconds. Walking into or out of a base shows a short message above the hotbar; `/career messages` turns those off for you.
* One desk per player. Break it to move it: you get the desk back and its storage spills out.

**Name it:** rename the desk in an anvil before placing it (free). To rename later, click the hospital
info icon (top left) in the desk menu: an anvil screen opens where you type the new name, then click the
result to pay **100 hospital XP**. Renaming never costs XP you need for your current tier. The tier is
always the prefix: "Kliniek Sint-Jan" becomes "UZ Sint-Jan" when you upgrade.

**Right-click the desk** (owner and teammates) for the hospital menu. The top row has the hospital info
(click it to rename), seven rooms and the tier upgrade. The second row has four more rooms, Security,
the staff overview and the *Show base border* button. The 36 slots below are **shared storage** that every
member sees; everything is paid from there. Members earn **hospital XP** by studying at a Study Desk.

### Hospital tiers

| Tier | Hospital XP | Cost (from storage) | Base size | Staff | Unlocks |
|---|---|---|---|---|---|
| Praktijk | — | — | 25×25 | 1 | Pharmacy, Waiting Room |
| Kliniek | 2000 | 12 ECTS, 4 Patient Files | 37×37 | 2 | Cafeteria, Lab, Emergency Department, Facturation department |
| Regionaal Ziekenhuis | 6000 | 24 ECTS, 8 Textbooks, 8 Patient Files | 49×49 | 3 | ICU, Operating Room, Radiology |
| UZ | 12000 | 1 RIZIV Number, 16 Patient Files, 32 ECTS | 65×65 | 4 | Lecture Hall, Helipad, +10% study XP for all members |

**Tier rule:** you can only upgrade once **every room of your current tier is built and working** (for a Kliniek
that means Pharmacy, Waiting Room, Cafeteria, Lab, Emergency Department and Facturation department).

### Upgrades and room blocks

Buying an upgrade puts its **room block** in the desk storage. Place it inside your base: the upgrade
only works while the blocks it needs are within 5 blocks of it. Right-click a room block to see what's
missing ("✔ 1× brewing stand (1 found)"); it re-checks every 5 seconds and tells members when a room
starts or stops working. Lost the room block? Click the upgrade in the desk for a new one.

| Upgrade | After | Tier | Cost | Room block | Needs nearby | Perk |
|---|---|---|---|---|---|---|
| Pharmacy | — | Praktijk | 8 Bandages, 8 Pill Strips | Medicine Cabinet | 2 chests or barrels | every 5 min: 2 Bandages + 1 Pill Strip into the storage |
| Waiting Room | — | Praktijk | 8 Blood Samples, 2 ECTS | Waiting Room Bench | 4 stairs (seats), 1 flower pot | +4 blocks of base radius |
| Cafeteria | Pharmacy | Kliniek | 16 Cocoa Beans, 4 ECTS | Coffee Machine | 1 smoker, 2 stairs | every 5 min: 2 Coffees into the storage |
| Lab | Pharmacy | Kliniek | 12 Blood Samples, 4 Textbooks | Lab Bench | 1 brewing stand, 1 cauldron | +25% study XP; vaccine brewing; a Klinisch bioloog (blood samples → Casusverslagen, lab results on extraction) |
| ICU | Pharmacy | Regionaal | 4 Adrenaline, 10 Blood Samples, 2 Patient Files, 1 Circuit Board | ICU Monitor | 2 beds, 1 IV drip | respawn at a bed in your base with Regeneration II, Absorption II and Resistance |
| Emergency Department | Pharmacy | Kliniek | 6 Bandages, 4 Adrenaline, 2 Patient Files | ER Trauma Bay | 1 bed, 1 IV drip, 1 bell | a Spoedarts at your Spoedbord: specialised calls (modifiers, Oranje, Rood); when a member is on call: +50% XP per kill (15) and +5 hospital XP each |
| Operating Room | Lab | Regionaal | 10 ECTS, 4 Adrenaline, 2 Surgical Kits | Operating Table | 1 IV drip, 2 lanterns or sea lanterns | regeneration II instead of I in your base |
| Facturation department | Pharmacy | Kliniek | 6 ECTS, 2 Patient Files, 4 Gold Ingots | Billing Counter | 1 barrel, 1 cartography table | billing counter: hand in klevertjes and ores for euros, buy XP items with euros (see Shops) |
| Radiology | Lab | Regionaal | 2 Circuit Boards, 6 Textbooks, 3 Patient Files | MRI Scanner | 3 iron blocks, 1 redstone lamp | intruders in your base glow and every member gets a warning; a Dienstdoende radioloog reveals call mini-bosses and makes call mobs glow |
| Lecture Hall | Waiting Room | UZ | 10 Textbooks, 16 ECTS, 4 Patient Files | Lecture Podium | 8 stairs, 1 lectern | exams taken in your base: the examiner starts with 25% less health |
| Helipad | Emergency Department | UZ | 8 Adrenaline, 8 Sterile Steel, 2 Circuit Boards, 6 Patient Files | Helipad Beacon | 8 smooth stone slabs, 1 lightning rod | every 10 minutes a Supply Crate lands in the desk storage |
| Pathology (Morgue) | Lab | Regionaal | 4 Patient Files, 4 Textbooks, 4 Bone Blocks | Autopsy Table | 2 bone blocks, 1 soul lantern | an Anatoom-patholoog: autopsies recover half the call loot of members who die on a call |

### Euros, klevertjes and the ereloonsupplement

XP is progress only: you bank it at the Study Desk and it is never spent. **Euros (€)** are what you spend. Your
wallet is a bank account: it is kept on death and shown in the HUD and in `/career`.

You earn euros like a hunter brings loot back to the guild: by carrying it home and handing it in at your
hospital's **Facturation department**. Zombies (escaped patients) drop **Mutualiteit klevertjes** (50% chance, 1–2,
when a player kills them). Like everything you carry, klevertjes are lost when you die, so they are only worth
something once you get them back to base.

**Ereloonsupplement**: huisartsen get **+15%** and specialists (Interne, Heelkunde) **+25%** on top of every
trade-in. Everyone else is "geconventioneerd" and gets the official tariff.

Admins: `/career admin addeuros <player> <amount>`.

### Shops

Right-click the room block and click an offer. Purchases are paid from your euro wallet.

**Pharmacy (Medicine Cabinet)**: consumables, no limit. They have no XP value, so this only saves crafting.

| You get | Price |
|---|---|
| 2 Hospital Coffee | €3 |
| 8 Hospital Badges | €6 |
| 2 Boron & Boulpaep 4th edition | €10 |
| 4 Surgical Scissors | €16 |

**Facturation department (Billing Counter)**, middle row: **Terugbetaling** (trade-in), no limit. Click hands in
one batch, shift-click hands in everything you carry. The ereloonsupplement is added on top.

| You hand in | You get |
|---|---|
| 1 Mutualiteit Klevertje | €3 |
| 16 Rotten Flesh | €2 |
| 1 Iron Ingot | €3 |
| 1 Gold Ingot | €10 |
| 1 Emerald | €15 |
| 1 Diamond | €30 |
| 1 Boron & Boulpaep (used) | €1 |

**Facturation department**, bottom row: XP items and loot-only items, **8 purchases per 20 minutes per hospital**.
Prices keep the old exchange rate (1 gold = €10, 1 diamond = €30), so with the limit a hospital can buy at most a
few hundred XP per hour: a boost, not a replacement for looting. RIZIV Numbers are never sold.

| You get | Price | XP value |
|---|---|---|
| 4 Bandages | €10 | 8 |
| 3 Pill Strips | €10 | 9 |
| 2 Blood Samples | €10 | 10 |
| 1 ECTS Credit | €20 | 10 |
| 1 Adrenaline Shot | €30 | 20 |
| 2 Medical Textbooks | €30 | 30 |
| 1 Patient File | €60 | 25 |
| 1 Training Position | €240 + 4 Patient Files | key item |

### Staff

Hire staff from their room block's menu (Security from the desk's second row), paid from the desk storage. Each
hospital can employ one of each, up to the tier's staff limit.

| Staff | Hired at | Cost | What they do |
|---|---|---|---|
| Nurse | Medicine Cabinet | 6 Bandages, 4 Pill Strips, 2 Patient Files | members within 6 blocks get Regeneration II |
| Barista | Coffee Machine | 8 Cocoa Beans, 2 Patient Files | the Cafeteria makes 4 coffees instead of 2 |
| Lab Technician | Lab Bench | 6 Blood Samples, 2 Textbooks, 2 Patient Files | +10% study XP for every member |
| Paramedic | ER Trauma Bay | 4 Bandages, 2 Adrenaline, 2 Patient Files | Regeneration I for your member while they are on call |
| Security Guard | Reception Desk | 8 Iron Ingots, 2 Patient Files | an iron golem (100 health) that attacks intruders in your base |

Nurses, baristas and lab technicians stay at their post and can't be hurt. The Security Guard can be
killed by raiders; you can then hire a new one.

**IV drip:** a two-block-tall drip stand (it needs a free block above it; break either half to pick it up). Everyone within 3 blocks of it gets Regeneration I, friend
or foe. Recipe: Iron – Glass Bottle – Iron / Iron Bars in the middle / Iron – Pill Strip – Iron.

**Raids:** if an enemy kills you inside your own base, they wreck one random upgrade (plus anything built
on top of it) and half its materials drop for them.

## Armor

The armor follows the career. Only the specialist sets are locked, each to its own class; if someone else puts a
piece on, it pops back into their inventory.

| Career stage | Pieces | Level | Recipe | Set bonus |
|---|---|---|---|---|
| Aspirant | Hoodie (chest), Jeans (legs) | leather | Gray Wool chestplate shape; Blue Wool leggings shape | — |
| Aspirant | Student Pass (carry it) | — | Paper + String + ECTS | Speed I while you carry it |
| Student | Scrub Cap, Top, Pants, Shoes | chainmail | Light Blue Wool in the usual armor shapes | XP items within 6 blocks fly to you |
| Stagiair / Co-assistent | Name Badge (head), White Coat (chest), Hospital Clogs (feet) | iron | Badge: String over Paper–Iron–Paper. Coat: see below. Clogs: White Wool over Iron Ingots | +10% study XP with all three |
| ASO / HAIO / ANIOS | Reinforced Coat (chest) | between iron and diamond | Iron–White Coat–Iron / Fabric–ECTS–Fabric / Fabric–Textbook–Fabric (Medical Fabric) | Pager clip: instruments recharge 25% faster |
| Specialist Heelkunde | Surgical Loupes, Surgeon's Gown, Trousers, OR Shoes | diamond | Diamonds + Surgical Kit | damage: Strength I + Haste II, every melee hit makes the target bleed |
| Specialist Interne Geneeskunde | Consultant's Glasses, Suit Jacket, Suit Trousers, Oxfords | diamond | Diamonds + Medical Fabric | tank: +3 hearts, Resistance I; immune to poison, bleeding and infection; hard to knock back |
| Huisarts | Flat Cap, Cardigan, Corduroys, Walking Boots | diamond | Diamonds + Medical Textbooks | thief: Speed II, Jump Boost, no fall damage, +3 damage from behind |
| Anyone | Surgical Cap, Gown, Drapes, Clogs | about iron | Cyan Wool (+ Bandage / Pill Strip / Leather) | — |

* Each specialist set has its own look: the surgeon in a teal gown with loupes, head lamp, mask, blue gloves and a few blood stains; the internist in a navy pinstripe suit with a red tie, glasses and a stethoscope; the Huisarts in a tweed flat cap, mustard cardigan with elbow patches, corduroys and hiking boots with red laces.
* Surgeons wear only the surgeon set, internists only the consultant set, and the Huisarts only the Huisarts set.
* Specialist recipes use the diamond armor shapes with the set's item in the middle (helmet `DXD/D D`,
  chest `D D/DXD/DDD`, legs `DDD/DXD/D D`, boots `D D/X X`).
* White Coat: 6 White Wool + 1 Medical Textbook (middle) + 1 ECTS Credit (bottom middle), chestplate shape.
  It is still the key item for Co-assistent.

## Boron & Boulpaep 4th edition

A throwable copy of the infamous 1,300-page physiology textbook. Right-click to throw it: 5 damage,
nausea and a short slowness ("information overload"). Crafted from 1 Medical Textbook + 2 Books → 4 copies.

## Rank HUD

A bar at the top of your screen shows your class, XP, progress to the next exam, and "(ready!)"
once you have the XP. `/career hud` turns it on or off.

## Map and minimap

The mod has its own map, so nobody has to install a separate map mod. It needs the mod on your client too
(it already needs to be there for the items and blocks).

- **Minimap** in the top-left corner: north is up, you're the arrow in the middle. **N** cycles the zoom
  (1, 2 or 4 blocks per pixel) and then turns it off. Below it: your coordinates and how far your call is.
- **Big map** with **M**: drag to look around, scroll to zoom, right-click to jump back to yourself. The list on the
  right shows everything you've discovered in this dimension; click an entry to look at it.
- Terrain is drawn from the chunks your client has loaded (your render distance). Markers show at any distance;
  on the minimap, anything off the edge is pinned to the edge so you can see which way to go.

What shows up, and when:

| Marker | When you see it |
|---|---|
| White tile with a red cross, green edge | Your own hospital: always |
| White tile with a red cross, red edge | Another hospital, once you've walked within 48 blocks of its claim. Remembered forever (also after death). |
| Blinking diamond in the triage color, with its zone | Your hospital's running call, as soon as dispatch gives the address |
| Diamond with a black dot | Another hospital's call, once you come within 64 blocks of its zone. Gone when that call ends. Their loot drops just as well as yours. |
| Cyan dot | A colleague of your hospital, online in the same dimension |

Keys can be changed under Options → Controls → "Med-bro Simulator: map".

## PvP

PvP is on. Killing a player drops their Patient Files (XP when studied) and, for tier 4+ victims,
a 25% chance of a Training Position. Kills are announced in chat.

## Pandemic finale (admin only)

`/career admin pandemic start` begins the finale. One random player is patient zero. Infected players
lose a heart every 4 seconds for 20 minutes, cough on anyone within 3 blocks (30% chance every 2s), and
hostile mobs can infect on hit. Outside your own base you can also catch it out of nowhere.

Race to the cure: right-click a working **Lab Bench** and click the vaccine button. It
takes 3 Blood Samples, 2 Textbooks, 1 Adrenaline Shot and 4 ECTS from the shared storage and puts
3 Vaccines in it. The first player to do it is announced and gets +300 XP.
A Vaccine cures you and makes you immune for 20 minutes. `/career admin pandemic stop` ends it and
cures everyone.

## Commands

Gameplay happens in the desk menus, so chat commands are information only:

* `/career`: your class, XP and next exam; your hospital, its XP, upgrades and members online
* `/career guide`: a new copy of the Med-bro Simulator Encyclopedia
* `/career hud`: show or hide the rank bar
* `/career border`: show the edge of the base you're in (or your own) with particles for 30 seconds
* `/career messages`: turn the "Entering / Leaving <hospital>" messages on or off (just for you; saved)
* `/career instrument`: show the recipes of your class's instruments
* `/career top`: leaderboard
* Operators: `/career admin setrank <player> <class>` (skips the exam), `/career admin addxp <player> <xp>` (career XP only, no hospital XP),
  `/career admin addhospitalxp <player> <xp>` (adds hospital XP to the hospital that player owns or belongs to; negative removes),
  `/career admin drop` (scatter supply crates), `/career admin pandemic start|stop`, `/career admin nightshift start|end`,
  `/career admin oncall start|end`
* `/call`, `/call abandon`, operators `/call admin here|boss|reroll`: see Calls

## Config

`config/hospimc.json` on the server is created on first start: admin supply-drop count/radius,
claim size, base protection, PvP on/off, night shift on/off, how often villagers fall ill,
stat bonus per tier and the instrument cooldown.

## Building

```
./gradlew build      # needs JDK 25; jar ends up in build/libs/
```
