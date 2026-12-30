# Med-bro Simulator

## [⬇ Download the newest version](download/README.md)

You need Minecraft 26.4.1 with [Fabric](https://fabricmc.net/use/installer/) and [Fabric API](https://modrinth.com/mod/fabric-api). Put both jars in your `mods` folder and take out any older Med-bro jar. The server and every player need the same version.

[What's new](CHANGELOG.md) · [Wiki](https://claude.ai/artifact/86eX5VsY3A2dUUrF5DJzHr)

## About

A Fabric mod for Minecraft **26.4.1** (Fabric Loader 0.20.1+, Fabric API 0.170.0+26.4.1, Java 25).
Everyone on the server needs the mod and Fabric API installed, since it adds new items and blocks.

(The mod id and namespace are `hospimc`.)

You start as a *Geneeskunde-aspirant* and work your way up to Specialist or Huisarts by gathering
resources out in the world and bringing them home safely ("extraction"): whatever you carry is lost
when you die, and only resources you study at a Study Desk count towards your career.

Every player gets the **Med-bro Survival Guide** (a written book) on their first join. Page 1 is a checklist for your next rank with
the one thing to do now, page 2 the same for your hospital; both update every time you open the book. Then comes a step-by-step
walkthrough from your first loot to Professor, and a short part to look things up. Lost it? `/medbro guide` gives a new copy. The text lives in `tools/guide_gen.py`.

## Career ladder

| Tier | Class | XP needed | Also needs | Instruments unlocked | Examiner to beat |
|---|---|---|---|---|---|
| 0 | Geneeskunde-aspirant | — | — | Exam Pencil | — |
| 1 | Geneeskunde student | 100 | — | Reflex Hammer, Tongue Depressor | Admission Exam Proctor |
| 2 | Stagiair | 350 | — | Stethoscope | Professor of Anatomy |
| 3 | Co-assistent | 900 | White Coat | Syringe | Clinical Skills Examiner |
| 4 | ASO | 2000 | Training Position | Suture Needle, the three tier 4 Epics | Head of Department |
| 4 | HAIO | 2000 | Training Position | Blood Pressure Cuff, the three tier 4 Epics | Head of Department |
| 4 | ANIOS (special class) | 1500 | — | DECT, the three tier 4 Epics | Head of Department |
| 5 | Chirurg (from ASO): melee DPS, crits and stacking bleeding | 4500 | RIZIV Number | the five Chirurg weapons, Surgical Scissors | RIZIV Board Examiner |
| 5 | Anesthesist (from ASO): frontline bruiser and crowd control | 4500 | RIZIV Number | the five Anesthesist weapons | RIZIV Board Examiner |
| 5 | Internist (from ASO): sustain and life-steal | 4500 | RIZIV Number | the five Internist weapons | RIZIV Board Examiner |
| 5 | Radioloog (from ASO): ranged DPS, sees through walls | 4500 | RIZIV Number | the five Radioloog weapons | RIZIV Board Examiner |
| 5 | Huisarts (from HAIO): versatile melee/ranged all-rounder | 4500 | RIZIV Number | the five Huisarts weapons | RIZIV Board Examiner |
| 6 | Staflid Heelkunde / Anesthesie / Interne / Radiologie | 9000 | — | (keeps your class's) | Hoofdgeneesheer |
| 6 | Praktijkhouder (from Huisarts) | 9000 | — | (keeps your class's) | Accreditation Inspector |
| 7 | Diensthoofd Heelkunde / Anesthesie / Interne / Radiologie | 16000 | — | (keeps your class's) | Chairman of the Board |
| 7 | Kringvoorzitter (from Praktijkhouder) | 16000 | — | (keeps your class's) | RIZIV Controlearts |
| 8 | **Professor** (one per branch) | 30000 | own a Boron & Boulpaep (kept) + PhD | (keeps your class's) | Professor of Biostatistics |

### Endgame ranks (tier 6-8)

Once you are a specialist or huisarts there is still something to climb. Every branch gets three more ranks, and
**tier 8 is its own Professor rank for each of the five branches** (Professor Heelkunde, Interne, Anesthesie,
Radiologie, Huisartsgeneeskunde), each in its branch colour. An endgame rank still counts as your tier-5 class, so
your instruments, armor set and ultimate keep working (a Professor Heelkunde still throws scalpels). There are **no
new weapons or gear for tiers 6-8**.

**Ranks give no buffs.** Only tier 1 gives +1 heart and +0.5 damage (config `rankStatMaxTier`); the other ranks have no
stat, XP or euro bonuses. You get stronger through
your weapons, armor sets and sub-specialties.

| Rank | Unlocks |
|---|---|
| Staflid (any specialist) / Praktijkhouder | Fellowship: a second sub-specialty |
| Diensthoofd (any specialist) / Kringvoorzitter | your hospital can become a Ziekenhuisnetwerk |
| Professor (one per branch) | Leerstoel: a third sub-specialty; your hospital can become a UZ; a free Lecture Podium; bold tag and the "Prof." title |

**Professor also needs a PhD** (below).

### PhD (optional side quest)

From ASO / HAIO / ANIOS up you can enroll for a PhD with the **PhD button** in Het Dossier, at a Study Desk.
The same button then does whatever comes next:

1. **Write 3 papers.** Each paper needs research data: 6 Blood Samples + 2 Patient Files. 35% of papers are accepted straight away ("Reviewer 2 was on holiday");
   otherwise **Reviewer 2** shows up: a zombie with a book and quill (105 + 45×tier HP), "Major revisions" every 15 s
   (Slowness II 3 s) and asks for additional experiments at half health (heals 15% once). 4 minutes. The data is only
   handed in when the paper is accepted.
2. **Public defense.** A jury of three at once: Promotor (zombie, 145 HP), Co-promotor (skeleton, 125 HP) and the External
   Jury Member (wither skeleton, 250 HP, Resistance I, holds a De Boron), all +15% per tier above 4. The external member asks
   about your methods section every 20 s (Weakness I 4 s). 6 minutes; announced to the server.

While enrolled you live on a **PhD salary**: trade-ins at the billing counter pay 30% less (this eats your ereloonsupplement
first). Passing gives **"Dr."** in front of your name (chat, tab list, nametag; **"Prof. Dr."** for professors), +2 hearts and
+5% study XP for good. The title uses a scoreboard team, so a player who is already in a vanilla team keeps that one.

Hospital bonuses of the same kind don't stack (the best one counts). You can still retrain within your tier at the
Study Desk (e.g. Staflid Heelkunde to Praktijkhouder) at the tier-5 cost.

* XP is lifetime XP; promoting does not spend it. Training Positions and RIZIV Numbers are used up when you pass;
  the White Coat is armor you keep (you just need to own one).
* ANIOS is cheaper and needs no training position. An ANIOS can later still become ASO or HAIO.
* **Exams are boss fights.** Right-click a Study Desk and click the exam in the Class tree. An examiner
  spawns next to you with a boss bar; defeat them within 5 minutes (6 to 10 for the endgame ranks) to be promoted. If you die, leave, or run out of time,
  you fail but keep your key items.
* **Only the student can hurt the examiner** (and the residents, consultants... they call in). Hits, throws, beams and effects
  from other players do nothing and earn them a comment about cheating; pets (your own too), golems, lava, falls and other
  surroundings do nothing either. Friends may still heal you and cheer. An examiner who falls into the void climbs back up
  next to you. The same goes for Reviewer 2 and the PhD jury. Code: `Exams.blocksDamage` / `blocksEffect`; a weapon that
  sets things on fire must use `Exams.ignite`, or its fire does nothing to an examiner.
* **Examiners** each have their own look and signature attack (see "Signature attacks" in the chapter on calls):

| Exam for | Examiner | Looks like | HP | Hit | Armor | Special |
|---|---|---|---|---|---|---|
| Student | Admission Exam Proctor (zombie) | purple cardigan, a stack of exams and a giant clock | 80 | 2.5 | 0 | — |
| Stagiair | Professor of Anatomy (skeleton) | half professor, half anatomical model, a femur on the back | 110 | 4.5 | 2 | fast |
| Co-assistent | Clinical Skills Examiner (zombie) | station number 7, headset and an oversized reflex hammer | 125 | 6 | 4 | hard to knock back |
| ASO / HAIO / ANIOS | Head of Department (zombie) | white coat, tie, a ringing DECT and a "best boss" mug | 195 | 8 | 6 | Resistance I; pages 2 Junior Residents every 20 s (max 4) |
| Specialist / Huisarts | RIZIV Board Examiner (wither skeleton) | judge's wig, dark red robe and a big stamp | 300 | 8 | 8 | Resistance I, wither on hit, speeds up at half health |
| Staflid / Praktijkhouder | Hoofdgeneesheer / Accreditation Inspector (zombie) | golf trousers, bag and club / hard hat, clipboard and red tape | 380 | 8 | 10 | Resistance I; every 15 s budget cuts / an accreditation check give you Weakness I 4 s. 6 minutes |
| Diensthoofd / Kringvoorzitter | Chairman of the Board / RIZIV Controlearts (wither skeleton) | top hat, cane and a falling chart / trench coat, magnifying glass and endless paperwork | 500 | 9 | 12 | Resistance I; every 20 s 2 Management Consultants / Mutualiteit Advisers join (max 4); speeds up at half health. 6 minutes |
| Professor | Professor of Biostatistics (wither skeleton) | a bell curve for a hat, a die on a stick, a calculator and a printout that says p = .051 | 680 | 10 | 14 | Resistance I; pop quiz every 15 s (Slowness II + Mining Fatigue 4 s); 3 Outliers every 25 s (max 5); Speed + Strength at half health; runs the test again at 25% (heals 20%, once). **Weak moment:** after his third sample he divides by zero and takes double damage for 5 s. 10 minutes, announced to the server |

* **Switching class.** At tier 4 and 5 you can retrain to another class of the same tier from the Class tree at your Study
  Desk, without an exam: ASO ↔ HAIO ↔ ANIOS costs 6 Patient Files; switching between the five
  tier 5 classes costs 1 Training Position + 6 Patient Files (instead of a RIZIV Number and an exam). You still need the
  XP of the new class (for example 2000 to go from ANIOS to ASO). You can then craft and use the new class's instruments; armor from your old class comes off.

## Instruments (class weapons)

Instruments wear out with use (one point per hit and per ability; the Legendary ones never break, see [Durability and repair](#durability-and-repair)) and only work for the right classes: without the qualification, neither the hit (left click) nor the ability (right click, either hand) works, in creative mode too (`creativeIgnoresQualification` in the config turns that back on for creative).
**You craft every instrument yourself**; nothing is handed out on promotion (only the Exam Pencil comes in the
starter kit, so a new player can fight from minute one). Anyone can craft any instrument, so you can prepare the
next one before your exam or craft one for a teammate, but it only works for its class. When you are promoted, chat
lists the recipes of your new instruments; `/medbro instrument` shows them again. All recipes are shapeless:

| Instrument | Tier | Recipe |
|---|---|---|
| Exam Pencil | 0 | 2 Sticks + Coal |
| Tongue Depressor | 1 | 2 Sticks + Wooden Slab |
| Reflex Hammer | 1 | Iron Ingot + Slime Ball + Stick |
| Stethoscope | 2 | 2 Iron Ingots + 2 String + Copper Ingot |
| Syringe | 3 | Sterile Steel + Glass Bottle + Pill Strip + Blood Sample |
| Suture Needle | 4 | 2 Sterile Steel + Diamond + String + Bandage |
| Blood Pressure Cuff | 4 | 2 Medical Fabric + Diamond + Sterile Steel |
| DECT | 4 | Circuit Board + Diamond + 2 Iron Ingots |
| Defibrillator | 5 | 2 Circuit Boards + 2 Diamonds + 2 Copper Ingots + Patient File |
| Oxygen Tank | 5 | 2 Iron Blocks + 2 Sterile Steel + 2 Diamonds + Patient File |
| Scalpel | 5 | Surgical Kit + 2 Sterile Steel + 2 Diamonds + Patient File |
| Bone Saw | 5 | Surgical Kit + 2 Sterile Steel + 2 Diamonds + Bone Block + Patient File |
| Surgical Scissors ×4 | 5 | Shears + Sterile Steel + Bandage |
| Doctor's Bag | 5 | 3 Leather + Medical Fabric + Surgical Kit + 2 Diamonds + Patient File |
| Prescription Pad | 5 | 3 Paper + Book + Ink Sac + 2 Diamonds + Patient File |
| Overdrachtslijst | 4 | 3 Paper + Book + Sterile Steel + 2 Diamonds + Patient File |
| Wondhaak | 4 | Surgical Kit + Sterile Steel + 2 Diamonds + Stick + Patient File |
| Fietspomp | 4 | 2 Iron Blocks + 2 Diamonds + Leather + Slime Ball + Patient File |
| Skin Stapler | 5 | 2 Sterile Steel + Diamond + Iron Ingot + Bandage |
| Diathermy Pen | 5 | Surgical Kit + Sterile Steel + 2 Diamonds + Blaze Powder + Patient File |
| Da Vinci Arm | Chirurg | Legendary | 15 | 1.3 | 19.5 | **+1 block reach**; stacking Bleeding (up to II); precision cut +5 | operate from a distance: 3 cuts of 4 damage + Bleeding II (4s) to the enemy you look at, 12 blocks (10s) |
| Glucometer | 5 | Circuit Board + Diamond + Sugar + Blood Sample |
| Gastroscope | 5 | Circuit Board + 2 Sterile Steel + 2 Diamonds + String + Patient File |
| Dialysis Filter | 5 | Circuit Board + Sterile Steel + 2 Diamonds + Glass Bottle + Charcoal + Patient File |
| Fecal Transplant | Internist | Legendary | 17 | 1.6 | 27.2 | life-steal 3 HP; 25% nausea 3s | transplant: 12 damage + Weakness II + nausea 5s to the enemy you look at (14 blocks) and everyone within 4 blocks of it; you and teammates within 8 blocks +8 HP and no more bad effects, except Burnout (12s) |
| Ambu Bag | 5 | 2 Medical Fabric + Diamond + Leather + Sterile Steel |
| Laughing Gas Cylinder | 5 | 2 Iron Blocks + Sterile Steel + 2 Diamonds + Gunpowder + Patient File |
| Crash Cart | Anesthesist | Legendary | 21 | 1.1 | 23.1 | heavy hit: Slowness II + Weakness I 3s | ram 6 blocks forward: 8 damage, a shove and Slowness II + Weakness II 3s to everyone in the way; Absorption I 8s for you (12s) |
| Contrast Injector | 5 | Sterile Steel + Diamond + Glass Bottle + Glowstone Dust |
| Ultrasound Probe | 5 | Circuit Board + Sterile Steel + 2 Diamonds + Slime Ball + Patient File |
| PACS Mouse | 5 | 2 Circuit Boards + 2 Diamonds + Redstone + Patient File |
| Gamma Knife | Radioloog | Legendary | 11 | 1.6 | 17.6 | glow 5s | all beams meet on the first enemy in line, 36 blocks: 18 damage, and 10 to everyone within 3 blocks of it (1.75s) → **10.3 ranged DPS** |
| Rectal Thermometer | 5 | Glass + Diamond + Sterile Steel + Redstone |
| House-call Coffee Thermos | 5 | 2 Sterile Steel + 2 Diamonds + 2 Coffee + Patient File |

Costs climb with the tier: vanilla materials at tier 0–2, one crafted component from tier 3, a diamond plus
components at tier 4, and 2 diamonds + components + a Patient File at tier 5 (the ultimates above that cost
netherite and RIZIV Numbers). Instruments are dropped on death like everything else, so a death costs you a re-craft.

Damage is per hit (without the tier-1 +0.5); DPS = damage × attacks per second. The tier 5 weapons have their own table below.
Except for the starter Exam Pencil and Tongue Depressor, every class weapon hits harder than a stone axe (9 per hit), and from Rare up also harder than
a netherite axe (10), apart from four Radioloog weapons (9.5) that are made for shooting. An attack speed above 2.0 is wasted:
a monster can only be hurt twice a second. The mod's own monsters (examiners, patients on calls, mini-bosses, chasers, the Rampenplan) have more
health to go with it: about 35% for patients, 50 to 80% for
bosses. Bosses also hit 10 to 25% harder, except the last three examiners.

A weapon with a minimum tier keeps working in every higher tier. The three tier 4 class weapons (Suture Needle, Blood Pressure Cuff,
DECT) are for their own class within tier 4 and for everyone from tier 5 up. Tier 5 weapons stay with their class.

| Instrument | Who | Damage | Speed | DPS | On hit | Right-click (cooldown) |
|---|---|---|---|---|---|---|
| Exam Pencil | everyone | 5 | 2.0 | 10 | — | cram session: Speed I 8s (30s) |
| Tongue Depressor | student+ | 6 | 2.0 | 12 | — (fast jabs) | — |
| Reflex Hammer | student+ | 9.5 | 1.2 | 11.4 | extra knockback, 30% slowness | — |
| Stethoscope | stagiair+ | 9.5 | 1.6 | 15.2 | — | players and hostile mobs within 20 blocks glow for 10s; diagnoses sick villagers (30s) |
| Syringe | co-assistent+ | 10 | 1.6 | 16 | Poison II 3s | heal yourself 4 ♥ or a teammate 6 ♥ (10s) |
| Suture Needle | ASO, tier 5+ | 11 | 1.7 | 18.7 | slowness II + weakness 2.5s | stitch yourself: +6 ♥ and Absorption II (20s) |
| Blood Pressure Cuff | HAIO, tier 5+ | 11.5 | 1.5 | 17.2 | Slowness III 2s | cure poison, bleeding and slowness, +2 ♥ (15s) |
| Overdrachtslijst (Epic, like a sword) | ASO, HAIO, ANIOS, tier 5+ | 12 | 1.6 | 19.2 | fully charged: 4 damage to enemies within 2 blocks of the target | handover: the enemy you look at gets all your bad effects (10s at most), plus Slowness I + Weakness I 3s (15s) |
| Wondhaak (Epic, like a spear) | ASO, HAIO, ANIOS, tier 5+ | 14 | 0.95 | 13.3 | reach 2 to 4.5 blocks, hits every enemy in line | hold to charge like a vanilla spear: more damage the faster you run, Bleeding II 4s on a charge hit |
| Fietspomp (Epic, like an axe) | ASO, HAIO, ANIOS, tier 5+ | 16 | 1.0 | 16 | disables shields for 5s | pump: 6 damage and strong knockback to enemies in front of you, 5 blocks (12s) |
| DECT | ANIOS, tier 5+ | 11.5 | 1.6 | 18.4 | — | 15s Speed II, Strength I, Haste II, then 10s burnout (60s) |
| Surgical Scissors (consumable, stack of 16) | Chirurg | — | — | — | — | **throw a fan of 3 blades**, 4 damage + Bleeding 2s each, all three can hit (1.5s). Shears + Sterile Steel + Bandage → 4 |

Everyone also has two throwables: **Boron & Boulpaep 4th edition** (the physiology textbook: Legendary and very rare, 18 damage, 9 to enemies around the target + information overload, see below) and the
**Hospital Badge** (shuriken, 5 damage, fast; Iron Ingot + Paper + String → 8 badges).

### Final classes: what makes each one different

| Class | Role | Class mechanic |
|---|---|---|
| Huisarts | all-rounder | Doctor's Bag and Prescription Pen have a **melee and a ranged stance**: sneak + right-click switches (the weapon glints while ranged), also while it recharges; in ranged stance right-click throws |
| Chirurg | melee DPS | **Precision cuts**: a jump crit, or 25% of hits, deal bonus damage. **Bleeding stacks**: every hit adds a level (Scalpel and Bone Saw up to II, Amputation Saw up to III) |
| Anesthesist | bruiser, crowd control | **Heavy hits**: a fully charged swing slows and weakens (Oxygen Tank, Laryngoscope, Propofol Pump) |
| Internist | sustain | **Life-steal** on every hit (Defibrillator, Transfusion Bag) and team buffs |
| Radioloog | ranged DPS | **X-ray beams pierce** every enemy in a line (X-ray Gun, MRI Magnet). Sneak + right-click with either: **fluoroscopy**, every hostile mob and player within 40 blocks glows through walls for 10s (30s). All radioloog weapons share one recharge |

### Tier 5 arsenal: 6 weapons per class

Every final class has exactly **six weapons: 1 Rare** (cheap, 1 diamond, no Patient File), **3 Epic** (2 diamonds +
a Patient File) **and 2 Legendary** (the ultimates). The two Legendaries are about equally strong and play differently. Tiers 6-8 get no weapons or gear of their own: they keep using
their class's. Damage is per hit (without the tier-1 +0.5).

| Weapon | Class | Tier | Damage | Speed | Melee DPS | On hit | Right-click (cooldown) |
|---|---|---|---|---|---|---|---|
| Skin Stapler | Chirurg | Rare | 11 | 1.6 | 17.6 | Bleeding I; precision cut +4 | staple burst: 3 staples, 4 damage each (2s) |
| Scalpel | Chirurg | Epic | 14 | 1.6 | 22.4 | stacking Bleeding (up to II); precision cut +5 | throw it: 10 damage + bleeding, it comes back (4s) |
| Bone Saw | Chirurg | Epic | 20 | 0.9 | 18 | stacking Bleeding (up to II); precision cut +8; disables shields 5s | — |
| Diathermy Pen | Chirurg | Epic | 14.5 | 1.6 | 23.2 | sets the target on fire 3s; precision cut +5 | cauterise yourself: stops bleeding and infection, +2 ♥ (15s) |
| Amputation Saw | Chirurg | Legendary | 22 | 1.0 | 22 | stacking Bleeding (up to III); precision cut +10; disables shields 5s | spin: 5 damage + Bleeding II (4s) to every enemy within 4 blocks (10s) |
| Glucometer | Internist | Rare | 11 | 1.6 | 17.6 | life-steal 1 HP | hypo! +4 ♥ and a bit of food (20s) |
| Defibrillator | Internist | Epic | 14 | 1.6 | 22.4 | life-steal 2 HP | shock: 8 damage + knockback within 5 blocks, teammates +6 ♥ (15s) |
| Gastroscope | Internist | Epic | 16 | 1.4 | 22.4 | life-steal 2 HP | scope: pull the enemy you look at (10 blocks), 5 damage + heal 4 HP (10s) |
| Dialysis Filter | Internist | Epic | 14.5 | 1.6 | 23.2 | life-steal 2 HP | dialysis: steal one buff from the enemy you look at (6 blocks) for 8s, 5 damage + heal 4 HP (20s). Bosses keep their own Resistance |
| Transfusion Bag | Internist | Legendary | 16 | 1.6 | 25.6 | life-steal 3 HP | transfusion: 5 damage to every enemy within 6 blocks, heal 4 HP for each; team Regeneration II + Strength I 8s (20s) |
| Ambu Bag | Anesthesist | Rare | 15 | 1.2 | 18 | heavy hit: Slowness I 2s | bag them: blow back everyone in front (4 blocks), Weakness I 3s (12s) |
| Oxygen Tank | Anesthesist | Epic | 20 | 1.1 | 22 | knockback; heavy hit: Slowness II + Weakness I 3s | code blue: taunt everyone within 8 blocks; you get Resistance I + Absorption I 6s (25s) |
| Laryngoscope | Anesthesist | Epic | 16.5 | 1.4 | 23.1 | heavy hit: Slowness I + Weakness I + nausea 3s | intubate: the enemy in front of you is frozen 2s (15s) |
| Laughing Gas Cylinder | Anesthesist | Epic | 19 | 1.2 | 22.8 | heavy hit: Weakness I + nausea 3s | laughing gas: everyone within 5 blocks Slowness II + Weakness I 4s (20s) |
| Propofol Pump | Anesthesist | Legendary | 20 | 1.1 | 22 | every hit slows; heavy hit: Slowness IV + Weakness II + darkness 3s | induction: everyone within 6 blocks Slowness III + Weakness II 5s, mobs forget you (25s) |
| Contrast Injector | Radioloog | Rare | 9.5 | 1.6 | 15.2 | — | shoot contrast: 8 damage + glow 5s (0.75s) → **10.7 ranged DPS** |
| Portable X-ray Gun | Radioloog | Epic | 9.5 | 1.6 | 15.2 | — | X-ray beam: pierces every enemy in a line, 32 blocks, 9 damage (1s) → **9 ranged DPS** |
| Ultrasound Probe | Radioloog | Epic | 9.5 | 1.6 | 15.2 | — | ultrasound wave: every enemy in a cone within 7 blocks, 7 damage + Slowness I 2s (1s) → **7 DPS to each** |
| PACS Mouse | Radioloog | Epic | 9.5 | 1.6 | 15.2 | — | double-click: a 48-block piercing beam, 12 damage + glow 5s (1.5s) → **8 ranged DPS** |
| MRI Magnet | Radioloog | Legendary | 15 | 1.0 | 15 | slowness | gradient pulse: piercing beam, 40 blocks, 21 damage, yanks them to you (1.5s) → **14 ranged DPS** |
| Rectal Thermometer | Huisarts | Rare | 11 | 1.6 | 17.6 | 20% nausea 3s | melee: fever check, everyone within 4 blocks burns 3s (15s). Ranged: throw it, 8 damage (1s) |
| Doctor's Bag | Huisarts | Epic | 16 | 1.2 | 19.2 | — | melee: Speed III + invisibility 6s (20s). Ranged: pill, 9 damage (0.75s) |
| Prescription Pad | Huisarts | Epic | 11 | 1.6 | 17.6 | — | throw a prescription: 7 damage, Weakness + Slowness II 8s (players 3s); teammates a little Speed (1.5s) |
| House-call Coffee Thermos | Huisarts | Epic | 15 | 1.2 | 18 | — | melee: +4 ♥, shake off slowness/weakness/mining fatigue (20s). Ranged: hot coffee, 8 damage + fire 2s (1s) |
| Prescription Pen | Huisarts | Legendary | 13 | 1.6 | 20.8 | +4 from behind; life-steal 1 HP (2 from behind) | melee: +4 ♥ and Speed I (15s). Ranged: throw the pen, 12 damage + 1 HP (0.75s) |
| Praktijk-PC | Huisarts | Legendary | 16 | 1.4 | 22.4 | life-steal 1 HP; 25% Slowness II + blindness 2s | melee: "updating, please wait", everyone within 5 blocks Slowness IV 3s, mobs forget you, +4 ♥ (15s). Ranged: throw a floppy disk, 16 damage (1s) |

### Ultimate weapons (two per final class, Legendary)

Ten netherite-level weapons, **each locked to one final class**, like the instruments. They are very
expensive, and like everything else you drop them when you die. Code Zwart (structure call) bosses can drop any of the ten (15%). Each recipe (shapeless) is
**2 Netherite Ingots + 2 RIZIV Numbers + 1 Training Position + 2 Patient Files** plus two items of its own:

| Ultimate | Who | Own items | Damage | Speed | DPS | Effect |
|---|---|---|---|---|---|---|
| Prescription Pen | Huisarts | Sterile Steel, Ink Sac | 13 | 1.6 | 20.8 | +4 damage from behind; **lifesteal** 1 HP per hit (2 from behind). Melee stance right-click: +4 ♥ and Speed I (15s). **Ranged stance**: throw it like a dart, 12 damage + 1 HP lifesteal (0.75s) |
| Amputation Saw | Chirurg | Surgical Kit, Bone Block | 22 | 1.0 | 22 | **stacking** bleeding (up to III), **precision cut** +10, disables shields 5s. Right-click (10s): **spin**, 5 damage + Bleeding II for 4s to every enemy within 4 blocks |
| MRI Magnet | Radioloog | Circuit Board, Lodestone | 15 | 1.0 | 15 | slowness on hit. Right-click (1.5s): **gradient pulse**, a beam that pierces every enemy in a line (21 damage, 40 blocks) and yanks them to you. Sneak + right-click: fluoroscopy |
| Propofol Pump | Anesthesist | Circuit Board, Milk Bucket | 20 | 1.1 | 22 | every hit slows; **heavy hit**: Slowness IV + Weakness II + darkness 3s. Right-click (25s): **induction**, every enemy within 6 blocks gets Slowness III + Weakness II for 5s and mobs forget you |
| Transfusion Bag (O-negative) | Internist | Blood Sample, Medical Fabric | 16 | 1.6 | 25.6 | **life-steal** 3 HP per hit. Right-click (20s): **transfusion**, 5 damage to every enemy within 6 blocks and 4 HP for you per enemy; you and teammates get Regeneration II + Strength I for 8s |
| Da Vinci Arm | Chirurg | Surgical Kit, Circuit Board | 15 | 1.3 | 19.5 | **+1 block reach**, stacking bleeding (up to II), precision cut +5. Right-click (10s): **operate from a distance**, 3 cuts of 4 damage + Bleeding II for 4s to the enemy you look at (12 blocks) |
| Crash Cart | Anesthesist | Circuit Board, Minecart | 21 | 1.1 | 23.1 | **heavy hit**: Slowness II + Weakness I 3s. Right-click (12s): **ram** 6 blocks forward, 8 damage, a shove and Slowness II + Weakness II for 3s to every enemy in the way, Absorption I for you |
| Fecal Transplant | Internist | Glass Bottle, Cocoa Beans | 17 | 1.6 | 27.2 | **life-steal** 3 HP per hit, 25% nausea. Right-click (12s): **transplant**, 12 damage + Weakness II + nausea 5s to the enemy you look at and those within 4 blocks of it; you and teammates within 8 blocks heal 8 HP and lose all bad effects, except Burnout |
| Gamma Knife | Radioloog | Circuit Board, Block of Amethyst | 11 | 1.6 | 17.6 | glow on hit. Right-click (1.75s): **all beams meet** on the first enemy in line (36 blocks), 18 damage, and 10 to enemies within 3 blocks of it. Sneak + right-click: fluoroscopy |
| Praktijk-PC | Huisarts | Circuit Board, Hospital Coffee | 16 | 1.4 | 22.4 | **lifesteal** 1 HP, 25% Slowness II + blindness 2s. Melee stance right-click (15s): **updating, please wait**, Slowness IV for 3s within 5 blocks, mobs forget you, +4 ♥. **Ranged stance**: throw a floppy disk, 16 damage (1s) |

## Class balance overview

Reaching a tier gives no stat buffs: only tier 1 adds +1 heart and +0.5 melee damage, so everyone from
Student up has 11 hearts before armor. Within a tier the classes are roughly equal but strong in different ways.

| Tier | Class | Melee DPS | Best armor (bonus) | Strength | Weakness |
|---|---|---|---|---|---|
| 0 | Aspirant | 10 | Hoodie + Jeans, leather (Student Pass: Speed I) | fast, cheap | weakest at everything |
| 1 | Student | 11–12 | Scrubs, chainmail (XP items fly to you) | choice of fast stick or knockback hammer | no healing |
| 2 | Stagiair | 15 | White Coat set, iron (+10% study XP) | finds players and monsters within 20 blocks | low damage for the tier |
| 3 | Co-assistent | 16 | White Coat set, iron (+10% study XP) | poison and heals (self and team) | short range only |
| 4 | ASO | 19 | Reinforced Coat (instruments recharge 25% faster) | best duelist: control + self-heal | no team support |
| 4 | HAIO | 17 | Reinforced Coat | hard slowness, cures debuffs | lowest damage of tier 4 |
| 4 | ANIOS | 18 (much more during the DECT burst) | Reinforced Coat | cheapest tier 4 (1500 XP), big 15s burst | burnout after the burst |
| 5 | Chirurg (damage) | 18–23 + bleeding, crits and fire | Surgeon set (+6 hearts, Strength I, Haste II, 40% less knockback, every melee hit makes the target bleed, +1.5 hearts for a hit on a bleeding monster) | highest damage, ranged scalpel and scissors, shield breaker | no damage reduction, heals only from monsters |
| 5 | Internist (sustain) | 18–26 + 1.6–4.8 HP/s life-steal | Medicine consultant set (+3 hearts, Resistance I, immune to poison/bleeding/infection, hard to knock back) | outheals everyone, team heals, pulls enemies in | lower damage |
| 5 | Anesthesist (bruiser, control) | 18–23 + slow/weaken | Anesthesia set (+4 hearts, Resistance I, immune to slowness and weakness) | locks enemies down, taunts, hard to kill | slow swings, short range |
| 5 | Radioloog (ranged) | 7–14 at range, piercing | Lead apron set (+6 hearts, Resistance I, Night Vision, Speed I, beams +1 damage) | hits from 32-48 blocks, through every enemy in a line; sees through walls | weak in melee |
| 5 | Huisarts (all-rounder) | 18–21 melee or 5–16 ranged, +4 from behind with the pen | Huisarts set (+8 hearts, Resistance I, Strength I, Speed II, Jump Boost, no fall damage, +3 damage from behind) | switches melee/ranged, fastest, invisibility dash, cripples | master of none |

**How tier 5 is balanced:** each class has the same weapon ladder (one Rare, three Epic, two Legendary), and the class mechanic
makes up the difference in damage. The Chirurg gets the most raw damage (bleeding adds 1-4 DPS) and heals only from bleeding monsters, never in a duel; the Internist
does less damage but heals 2-5 HP per second; the Anesthesist swings slowly but slows, weakens and freezes; the Radioloog
has the lowest single-target damage but does it from 30+ blocks to every enemy in a line; the Huisarts is in the middle and
picks melee or ranged per fight.

A fully trained Legendary weapon and class set (see [Bijscholing](#upgrades-and-room-blocks)) beat a diamond sword with Sharpness V and full
Protection IV diamond. The damage course is a percentage of everything the weapon deals (hits, precision cuts, beams, throws), so
it favours no class.

## Crafting tree

XP resources (bandages up to patient files) and the key items (Training Position, RIZIV Number) stay **loot only**,
so nobody can farm XP at a crafting table. Equipment is crafted, and the specialised gear needs four
crafted **components** (they have no XP value):

| Component | Recipe (shapeless) | Used for |
|---|---|---|
| Sterile Steel ×2 | 2 Iron Ingots + Pill Strip + Coal (or Charcoal) | most tier 3–5 instruments, Surgical Kit, Circuit Board, Surgical Scissors, Helipad, Prescription Pen, Orgaankoelbox |
| Medical Fabric ×2 | 2 White Wool + Bandage + String | Blood Pressure Cuff, Doctor's Bag, Reinforced Coat, medicine consultant set |
| Surgical Kit | 2 Sterile Steel + 2 Bandages + Leather | Scalpel, Bone Saw, Doctor's Bag, surgeon set, Operating Room, Amputation Saw |
| Medical Circuit Board | 2 Redstone + Gold Ingot + Sterile Steel | DECT, Defibrillator, ICU, Radiology Dept., Helipad, Legendary weapons |

**Trinkets** (two at a time, in the slots next to your character; two of the same don't fit). Call patients (2%) and mini-bosses drop them, better ones
on harder calls. Legendary trinkets only come from Code Zwart mini-bosses: two rolls of 8% each, split evenly between the two rings.

| Trinket | Rarity | What it does |
|---|---|---|
| Klikpen | Common | +10% attack speed |
| Penlampje | Common | night vision |
| Farmalobby-lanyard | Uncommon | +10% speed |
| Badeendje van de Spoed | Uncommon | +1 heart |
| Kersenpitkussen | Uncommon | no freezing, and Slowness wears off twice as fast |
| Oordopjes | Uncommon | 25% less damage from explosions |
| Koffiekaart (10 beurten) | Rare | +25% mining speed, +5% speed |
| Pocket-Harrison | Rare | +2 armor, +1 armor toughness |
| Antigif ampoule | Rare | Poison and Wither hurt half as much and wear off twice as fast |
| Parkeerkaart Personeel | Rare | the MUG ride costs half (€12, Code Zwart €50) when you call it |
| Gelukspieper | Epic | +1 luck, +25% loot chance from call patients |
| Bob sleutelhanger | Epic | survive a killing blow with 3 hearts, once per 5 minutes |
| Vergeten Wattenstaafje | Epic | +10% damage to call mini-bosses, Rampenplan boss included |
| Tweede Paar Handschoenen | Epic | blocks one bad effect completely, once per 60 seconds (not burnout, and not one you already have) |
| Zegelring van de Decaan | Legendary | +3 attack damage, +2 hearts, +10% speed, +2 armor |
| Trouwring uit de Buik | Legendary | every monster or player you kill heals half a heart and gives +3% damage for 15 s, up to +15%; each kill restarts the 15 s |

**Backpacks** (worn in the backpack slot, opened with B):

| Backpack | Slots | Recipe | Other ways to get it |
|---|---|---|---|
| Eastpak | 9 | 6 Leather + 2 String + Wool | Pharmacy, €40 |
| Orgaankoelbox | 18 | 4 Sterile Steel + 2 Diamonds + 2 Leather + Snow Block (Steel–Diamond–Steel / Leather–Snow–Leather / Steel–Diamond–Steel) | mini-bosses of Geel calls and up, 15% |
| MUG-rugzak | 27 | not craftable | Rood boss 10%, Code Zwart boss 30% |

```
Iron + Pill Strip ─► Sterile Steel ─┬─► Surgical Kit ─► Surgeon set, Operating Room, Amputation Saw
                                    ├─► Circuit Board ─► ICU, Radiology Dept., Helipad, MRI Magnet
                                    └─► Scissors, Helipad, Prescription Pen
White Wool + Bandage ─► Medical Fabric ─► Reinforced Coat, Medicine consultant set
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
| Staflid / Praktijkhouder | 9000 | 12 h |
| Diensthoofd / Kringvoorzitter | 16000 | 21 h |
| Professor | 30000 | 40 h (the long endgame) |

There is no hospital XP: hospital tiers, rooms, room levels and renaming cost **euros** (from the hospital kas or the wallet of
whoever clicks) plus items from the desk storage.

Every room of the current tier must be built and working before the next upgrade, rooms of
earlier tiers must be expanded to level II (the Praktijk rooms to level III for a UZ), each tier costs euros, and
the last two tiers need a high-ranked member, so a UZ takes a long time. Facturation department can turn euros (from klevertjes and spare ores) into a few hundred XP per hour at most. Key items (Training Positions, RIZIV Numbers) come from rare mobs,
good structures and PvP, and can slow a career down further.

## Resources (where to find them)

| Item | XP value | Where | Right-click |
|---|---|---|---|
| Bandage | 2 XP | chests, mobs, supply crates, pharmacy | +2 ♥ |
| Pill Strip | 3 XP | chests, supply crates, pharmacy | regeneration |
| Blood Sample | 5 XP | hostile mobs (35%) | — |
| ECTS Credit | 10 XP | chests, supply crates | — |
| Medical Textbook | 15 XP | chests (better in temples, shipwrecks…), supply crates | — |
| Adrenaline Shot | 20 XP | temples, outposts, supply crates | speed + strength |
| Patient File | 25 XP | treating sick villagers; players you kill (1 + their tier) | — |
| Training Position / RIZIV Number | key items | rarer the better the structure; supply crates | — |
| White Coat | key item + armor | loot, or crafted (see below) | wear it |

Ancient cities, end cities, bastions, mansions, trial chambers and strongholds have the best loot.

### Small places

Ten small buildings to stumble on in the overworld. Every kind of land has its own, about one per 320 by 320 blocks and never right
next to a village. They only appear in land that nobody has explored yet. Each has two or three chests or barrels with loot that fits the
place (on top of the usual medical loot), signs worth reading, and a few patients who never left. Everything in it can be taken home,
but it is no gold mine: cheap building blocks, and about as much metal per chest as in a dungeon.

| Place | Where | Typical loot |
|---|---|---|
| **Wachtapotheek**: the pharmacy on duty. Not on duty | plains, mushroom fields | Dafalgan, Placebo, Oogdruppels, Ventolin |
| **Frituur De Bypass**: sponsored by Cardiologie | forest | baked potatoes, Statines, coffee |
| **MUG helicopter**: it has landed, technically | desert, badlands | Baxter, Adrenaline, Sterile Steel, Circuit Board |
| **Quarantainekamp**: two weeks, day 2,114 (five patients, medium loot) | savanna | Vaccine, Medical Fabric, paper, Covid Suit |
| **Pesthuis**: the plague doctor still practises (a witch, medium loot) | swamp, dark forest, pale garden | Huismiddeltje, Blood Samples, golden apple |
| **Bloedmobiel**: blood donation, night shifts only | birch and flower forest, cherry grove, meadow | Blood Samples, cookies, Baxter |
| **Tropische Geneeskunde, afdeling Boom**: a tree hut on stilts | jungle | Imodium, Vaccine, melon, cocoa |
| **Strandpost**: first aid on the beach. Sea closed, reason: wet | beaches, stony shore | Oogdruppels, expired Dafalgan, fish |
| **Ski-EHBO**: everybody leaves with a cast | snowy land and peaks | Valium, Dafalgan, bone meal, Loopgips |
| **Thermen van Spa**: healing water, reimbursed for 0% | taiga, windswept hills | klevertjes, Lavement, quartz |

Operators: `/locate structure hospimc:pesthuis` (or `wachtapotheek`, `frituur_de_bypass`, `mug_crash`, `quarantainekamp`,
`bloedmobiel`, `boomhut`, `strandpost`, `gipskamer`, `thermen`). `tools/small_structures.py` draws them and holds their loot, biomes and
how often they appear.

### Places to explore

Three bigger buildings that you play without a call. They are never locked, so rivals can walk in, and the boss and the loot are there
once per building. The Studentenkot and the Rusthuis together appear about once per 650 by 650 blocks (most are a Studentenkot), the Wachtzaal about once per 800 by 800
in the outer End, only in unexplored land and never close to a village or another building of the mod.

| Place | Where | What to do | Reward |
|---|---|---|---|
| **Studentenkot** (easy) | plains, forest, savanna | Eight doorbells: each one brings one student down. Something lives under the dishes, and the **Landlord** lives in the cellar. His **Indexation** makes every hit that lands raise the next one; at half health he cuts the electricity | the deposits in the cellar, a barrel under the dishes, barrels upstairs, a Common or Rare crate in the attic |
| **Rusthuis Avondrood** (medium) | taiga, birch forest, meadow | Turn the drum on the stage and the hall locks for bingo night. **The Bingo Caller** calls a square: it lights up, blows up two seconds later and stays lit. Five in a row is BINGO, and then every regular gets up. Leave the seated ones alone and they leave you alone | the prize table, barrels, a Common or Rare crate in the director's office |
| **Wachtzaal** | the outer End, on its own floating island | You are number 98,214, now serving 12. Every purple door leads back into the same hall. Is something different from the first time, turn around; is all well, walk on. Five right in a row opens the steel door at counter 3, one mistake and it's 12 again. The endermen are patients: don't stare | a Rare crate and a chest behind counter 3 |

Operators: `/locate structure hospimc:studentenkot` (or `rusthuis`, `wachtzaal`). `tools/explorable_places.py` draws them and holds their
loot, biomes and how often they appear; `world/Kot`, `Rusthuis` and `Wachtzaal` play them.

### Supply crates

Glowing crates hidden in structures, on top of the medical loot in the normal chests. A structure never has more than
one. They can't be crafted and never drop on their own. The harder the structure, the better the crate:

| Structures | Chance of a crate | Common | Rare | Legendary |
|---|---|---|---|---|
| Ancient city, end city, bastion, mansion, trial chambers, stronghold, ocean monument | always | — | 75% | 25% |
| Nether fortress, desert pyramid, jungle temple, pillager outpost, Quarantainekamp, Pesthuis | 60% | 40% | 55% | 5% |
| The Code Zwart buildings (bouwwerf, ferry, Mutualiteit, car park, UHasselt) | always | 40% | 55% | 5% |
| Studentenkot, Rusthuis Avondrood | always | 65% | 35% | — |
| Wachtzaal | when you finish it | — | 100% | — |
| Villages, mineshafts, shipwrecks, ruined portals, igloos, camps, the other small places above | 25% | 90% | 10% | — |

"Always" is nearly always: if none of five random spots has room for a crate, there is none. Buried treasure, trail
ruins and nether fossils have none. Only land that is explored for the first time gets crates. The Helipad delivers
Common crates, each with a 10% chance of being a Rare one instead.

| Inside | Common | Rare | Legendary |
|---|---|---|---|
| Bandages | 2-5 | 2-5 | 2-5 |
| Pill Strips | 70%: 1-3 | 70%: 1-3 | 70%: 1-3 |
| ECTS Credits | 1-3 | 2-5 | 4-7 |
| Medical Textbooks | 40%: 1 | 60%: 1-3 | 1-3 |
| Adrenaline Shots | 20%: 1 | 40%: 1-2 | 1-2 |
| White Coat | 15% | 25% | 25% |
| Training Position | 8% | 20% | 40% |
| RIZIV Number | — | 7% | 20% |
| Odd armor piece | 8% | 15% | 35% |
| Boron & Boulpaep | — | 0.5% | 2% |

Right-click a crate to open it, or mine it to take it home unopened. Operators can scatter Common crates with
`/medbro admin drop`.

## Het Dossier and the hospital menu

The mod has two menus, custom screens in the style of a perk menu: a framed panel with dark tiles that show
*Claimed*, *Unclaimed* or *Locked*. Both keys can be rebound under Controls → Med-bro Simulator.

* **Het Dossier** (the med-bro menu): press **Y**, type `/medbro menu`, or right-click your Study Desk. Tabs: 🌳 Class tree and 🩺 Sub-specialty. The **Settings** button at the top right opens the HUD settings.
* **The hospital menu**: press **U**, type `/medbro hospital`, or right-click your Reception Desk (or the Receptionist). Tabs: 🏥 Hospital, 👥 Members, 💶 Kas and ⚙ Settings.

The tabs:

* **🌳 Class tree**: every class from Aspirant to Professor as a top-down tree with your place, passed classes, the next exam and class switches. Hover a tile for its XP,
  key item, instruments and perks.
* **🩺 Sub-specialty**: the perk grid (see below).
* **🏥 Hospital**: the hospital upgrades as an upgrade screen, one column per hospital tier, with the tier upgrade on
  top and its rooms below (with their level I/II/III), plus buttons for the shared storage, the border and renaming.
* **👥 Members**: everyone in your hospital, with their hospital role (see Hospital roles below), rank,
  sub-specialty, and whether they are online, on a call or on wachtdienst. Offline colleagues show their last known rank.
* **⚙ Settings**: the house rules of your hospital (see Hospital settings below).

You can **look** from anywhere, but you **unlock** at a desk: exams, class switches, the PhD and sub-specialties at your
**Study Desk** (right-clicking it opens the Dossier; the 📚 Study button opens the study slots), and hospital
upgrades at your **Reception Desk** (right-clicking it opens the hospital menu; 📦 Storage opens the shared storage).

**The Receptionist** (Ingrid, Martine, Chantal, Patrick or Nadia) stands behind every Reception Desk, as seen by
whoever placed it (beside it if there's no room, in front if there's no other way). Right-click them for the same
hospital screen as the desk. They can't be hurt and go home when the desk is broken; strangers get told to take a number.
The Hoofdgeneesheer can give them another name and look in the ⚙ Settings tab.

### Sub-specialties

On reaching **Chirurg**, **Anesthesist**, **Internist**, **Radioloog** or **Huisarts** you
claim **one** sub-specialty from that class's own list: click it, then *Confirm Selection*, at your Study Desk.
From Staflid / Praktijkhouder you can start a **Fellowship**: a second sub-specialty from the same list (more work, same pay). A Professor gets a **Leerstoel**: a third one. Choices stay with that class: if you retrain, that pick
sleeps until you switch back.

**Changed your mind?** At your Study Desk, click *🔄 Switch* (or the sub-specialty you want to give up), pick another one from
your class's list and confirm. It costs **€500** from your own wallet each time, and the menu asks "are you sure?" before you pay.
With a Fellowship or a Leerstoel you switch one at a time; the others stay. Not possible during an exam.

| Class | Sub-specialty | Motto | Effect |
|---|---|---|---|
| Chirurg | Algemene heelkunde | "Als je alleen een scalpel hebt…" | +10% melee damage |
| Chirurg | NKO | "WAT ZEGT U? IK HOOR U NIET!" | monsters within 20 blocks glow; 1 in 10 hits misses you |
| Chirurg | Oftalmologie | "Leest u de onderste regel eens voor?" | permanent night vision; precision cuts 50% of the time instead of 25% |
| Chirurg | Orthopedie | "Hamer, beitel, klaar." | charged hits give Slowness I for 2 s; +1 attack knockback, 40% knockback resistance |
| Anesthesist | Intensieve zorg | "Alles onder controle. Behalve de monitor." | below 4 hearts: Regeneration II for 8 s (once a minute) |
| Anesthesist | Pijnkliniek | "Op een schaal van 1 tot 10?" | 10% less damage taken |
| Anesthesist | Kinderanesthesie | "Tel maar tot tien… één… twee…" | monsters and enemy players within 5 blocks get Slowness |
| Anesthesist | Locoregionale anesthesie | "Niet bewegen. Oei. Nog een keer." | +0.5 block melee reach |
| Internist | Cardiologie | "Een hart van goud (en een reserve)." | +2 hearts |
| Internist | Gastro-enterologie | "Scopie van boven of van onder?" | every meal gives Regeneration II for 8 s; immune to Hunger and Nausea |
| Internist | Nefrologie | "Het filter van de dienst." | bad effects last half as long; immune to Wither |
| Internist | Pneumologie | "Diep inademen… en weer uit." | +10% movement speed; permanent water breathing |
| Radioloog | Interventionele radiologie | "Even een klein prikje in de lies." | instruments (beams too) recharge 10% faster; +15% attack speed |
| Radioloog | Neuroradiologie | "Ik zie iets… maar het is waarschijnlijk niets." | monsters and players within 24 blocks glow; +8% damage to glowing targets |
| Radioloog | Echografie | "Even koud gelletje, sorry." | immune to Slowness and Mining Fatigue; 5% less damage taken |
| Radioloog | Nucleaire geneeskunde | "Vandaag even geen baby's knuffelen." | whoever hits you within 5 blocks glows and gets Slowness II for 3 s (once every 6 s) |
| Huisarts | Sportgeneeskunde | "Even rekken voor we beginnen." | +15% movement speed |
| Huisarts | Kind & Gezin | "Malariapil niet vergeten!" | +1 heart; immune to Poison and Infection; 10% less damage from monsters |
| Huisarts | Stagemeester | "Doe jij het maar eens." | +20% study XP; +10% ereloonsupplement |
| Huisarts | Huisbezoek | "De koffie staat al klaar, dokter." | heal half a heart every 6 seconds |

**How they are balanced:** a combat perk is worth roughly 10-15% in a fight, or a little less when it also has a utility
side. The "less damage" and "+8%" perks count before armor.

## Study Desk (your career XP)

Crafted from 1 Book over 5 Planks (table shape: ` B ` / `PPP` / `P P`). Right-click it, click **📚 Study**, put your XP items
in the top two rows, and close the menu: the items turn into career XP. Other items are handed back. Bonuses: +25% with a working Lab,
+5% in a Ziekenhuisnetwerk, +10% in a UZ, +10% with the White Coat set. The bottom row also has buttons for your next exams, the PhD and, at tier 4 and 5, switching class.

## Coffee

Hospital Coffee: 2 Cocoa Beans + 1 Sugar + 1 Glass Bottle (shapeless), or free from a Cafeteria.
Drinking it gives Speed + Haste for 1:30, and keeps you Wide Awake: weapon abilities recharge 20% faster (a 10 s
ability takes 8 s), for every class. This stacks with the Reinforced Coat. A third cup within 5 minutes gives you the shakes instead:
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
Spiders*, witches *Quack Doctors*, endermen *Sleepwalkers*, pillagers *Pharma
Reps*, and so on. Zombies wear patient gowns, some skeletons too. Creepers, spiders and witches have new
skins (a creeper in a gown, a spider with a red cross, a witch in a white nurse's outfit).

**Rare variants (about 1 in 60):** a gold ★ name that shows from a distance, also through walls, twice the health and 30% bigger (normal size where there is no room, like a low cave, and on calls and other events, where they have to fit through doors):
*Escaped Patient*, *Anatomy Lab Skeleton* (white coat and scrub cap), *Mass Casualty Event*, *Escaped Lab
Specimen*, *Homeopath*, *Night-Shift Ghost*, *Big Pharma* and more. Killed by a player, they drop 1–2
Patient Files, with a 15% chance of a Training Position and a 5% chance of a RIZIV Number. An Escaped
Patient sometimes drops its Patient Gown (wearable, leather level).

**Therapy-Resistant variants (about 1 in 400):** a red ★★ name, such as *★★ Therapy-Resistant Escaped Patient*. When you see one, run, or
come prepared. They only appear at night or underground, never as patients of a call, a wachtdienst or a Rampenplan:

* five times the health, armor like a full iron set, and just as big as a ★ one
* double damage with hits, arrows and thrown medication. Explosions stay as they are, so a creeper leaves the same hole
* killed by a player, they drop 3–5 Patient Files, with a 40% chance of a Training Position, a 20% chance of a RIZIV Number and a 5% chance of
  a random Epic weapon (of any class)
* the small slimes of a ★ or ★★ slime are ordinary slimes

Operators can summon one with `/summon zombie ~ ~ ~ {Tags:["hospimc_tough"]}` (any monster with a hospital name).

## Wachtdienst

Some nights (20% chance, and never in a world's first 7 nights) one random online player has **wachtdienst** (is on call) until dawn; chat says who.

* **No sleep.** The doctor on wachtdienst can't use a bed. Because they stay awake, the night can't be skipped
  by sleeping either (with the default rule that everyone must sleep): the rest of the server stays up with them.
* **Patients come to you.** Every 30 seconds 1 or 2 patients (themed zombies, skeletons, spiders, husks)
  turn up 14–25 blocks away, and every monster within 24 blocks goes for the doctor on wachtdienst. New waves
  stop while 7 or more monsters are already around. They can be rare ★ variants too.
* **You can't forget it.** While on duty the doctor has a red `📞 WACHTDIENST: no sleep, extra monsters` bar at
  the top of the screen that counts down to dawn, a DECT that keeps ringing (music notes above their head, so
  teammates can find them) and the night nurse, who phones every 30 seconds above
  the hotbar with a joke and the number of new patients. No joke repeats until all 54 have been used.
* **Rewards.** Every monster the doctor kills pays +10 XP (up to 25 kills). Surviving until dawn without
  dying pays +75 XP, 2 coffees and a Patient File.

Unlike the night shift (waves at everyone's base), the wachtdienst follows one player wherever they are, so
teammates can come and help. There are no phantoms (config
`disablePhantoms`), because staying awake would bring them every night. Operators: `/medbro admin wachtdienst start|end`
(this also works in the first week). Config: `wachtdienstChancePercent` (20, 0 turns it off) and `wachtdienstFreeNights` (7).

## Day length

Days are longer than in vanilla so there is time to go out on a call and get home: by default daylight
(sunrise to sunset) lasts **15 minutes** and the night (sunset to sunrise) **10 minutes**, as in vanilla.
Change `dayLengthMinutes` and `nightLengthMinutes` in `config/hospimc.json` (0 means vanilla). The mod sets
the overworld clock's speed for this, so `/time rate` is overridden. The billing counter's purchase limit
resets every in-game day (at sunrise, or when the night is slept through).

## Clocking in

The first time each in-game day you walk into your own hospital (as owner or member), you **clock in**:
a beep, a chat line and a complaint about your locker. If the hospital has a **Helipad**, the first clock-in
of the day also brings in that day's Supply Crate (into the desk storage). Nobody shows up, no helicopter.

## Calls (raids): the extraction loop

The hospital is your guild base and every doctor is a hunter. Craft a **Spoedbord** (paper, red dye, paper over
3 planks, 2 legs of planks), place it in your hospital and right-click it to take a **call**. Click a wall and it
hangs there; click the floor and it stands on its own legs. It needs a free space 3 blocks wide and 2 high.

The Spoedbord is a digital screen, live for everyone who looks at it: the running calls (triage colour, patients left or the
mini-boss's health, time left, how far away, who is on it) and the calls still waiting. It shows the hospital it hangs in; anywhere
else it says NO SIGNAL. Today's calls appear by themselves as soon as a colleague is online. They fit the highest rank online, and are fixed for the
day once somebody opens the board.

1. **Take a call.** The board gets 3 to 6 calls every Minecraft day, more in a bigger hospital (see below), with Code Zwart on top; a new set also comes once every call is taken. Hospital members within 16 blocks
   come along; members who walk into the zone later join too, up to
   the moment the mini-boss is down. Colleagues elsewhere see the running call in their call tracker, with the way there.
2. **Get to the smoke**, on foot or with the MUG (see below). The address is 150–800 blocks out (by triage). A smoke column marks it and a bar at
   the top of the screen gives distance and direction. Dispatch spreads the work: every call on the board is in another
   direction, and a new address stays 100 blocks away from your last 10 calls if there is room (Code Zwart is at a building).
3. **Treat the patients.** In the zone (40 blocks around the address) patients keep coming until you've killed
   enough, then the **mini-boss** turns up.
   Patients on a call don't burn in daylight.
   **Bigger team, more patients:** every colleague in the zone after the first adds 30% (Rood: 20 alone, 26 with two, 44 with
   five). The patients don't get tougher. Whoever leaves the zone, dies or disconnects stops counting after a minute; patients
   you already treated keep counting. Players from other hospitals never count.
4. **Bring it home.** Everything a call pays is loot you have to carry. Patients drop it where they fall; the mini-boss leaves
   everything it drops in a **loot chest** where it went down (sparkling, its coordinates are in the chat). Anyone can open it,
   rivals too, and it disappears once it is empty. If there is no room for a chest nearby, the loot lies on the floor. Once the mini-boss is down, everyone
   on the call gets a **free ride home** with all their loot: click **[Ride home]** in the chat or type `/call home` (right-clicking a
   Voorschrift Liggend Vervoer works too, and doesn't use it up). Pick up the loot first: the ambulance takes 10 seconds, and if you
   move or get hit you have to call it again. It also comes to the Nether and the End. Walking is fine too. Die and the loot lies where you
   fell, for anyone to pick up. The whole server is told roughly where you cleared the call.
   Pharma Reps and ambulance chasers that are still around leave the moment the mini-boss is down, and no new ones come.
5. **First one home finishes the call for everyone.** As soon as one colleague who went to the address steps inside your hospital, the
   whole team gets the extraction bonus and the hospital can take the next call. Whoever is still out there keeps the free ride home for
   **3 minutes** (with a reminder in the last one); after that they walk. Their loot still only counts once they're home. A colleague
   who is offline at that moment gets the bonus if they're back within 5 minutes.

**Loot.** *Ereloonnota* (unpaid invoice, €15 + ereloonsupplement): your secretary files them automatically
whenever you stand inside your own hospital, stolen ones included. *Casusverslag* (case report): study it for
40 XP. Call patients drop Ereloonnota's (30%), Casusverslagen (12%), klevertjes, bandages and ECTS; the
mini-boss leaves a chest with a pile of both plus Patient Files, and from Oranje up a chance at a Training Position or
RIZIV Number. Finishing the call pays everyone an **extraction bonus** in euros.

| Triage | Needs rank | Distance | Patients | Patient health / damage | Extra armor | Mini-boss loot | Extraction bonus |
|---|---|---|---|---|---|---|---|
| Groen (non-urgent) | any | 150–400 | 8 | ×1.6 / ×1.2 | +2 | 2 notas, 1 verslag | €25 |
| Geel (urgent) | Student | 250–550 | 12 | ×2.2 / ×1.5 | +5 | 4 notas, 2 verslagen | €60 |
| Oranje (very urgent) | Co-assistent | 350–600 | 16 | ×3.2 / ×2.0 | +8 (+30% knockback resistance) | 7 notas, 3 verslagen | €120 |
| Rood (life-threatening) | ASO/HAIO/ANIOS | 500–800 | 20 | ×4.7 / ×2.6 | +12 (+30% knockback resistance) | 12 notas, 5 verslagen | €250 |

| Triage | Career XP per patient | Career XP when the mini-boss is down |
|---|---|---|
| Groen | 2 | 25 |
| Geel | 4 | 50 |
| Oranje | 6 | 75 |
| Rood | 8 | 100 |
| Code Zwart | 10 | 150 |

**Career XP on the spot.** Whoever treats a patient gets the XP (your hired helper's patients count as yours). The mini-boss pays every
colleague who was in the zone in the last minute, whoever lands the last hit. Interns that a mini-boss calls in pay like patients,
ambulance chasers +1. No study bonuses apply, and you keep this XP if you die on the way home.

Call mobs also get armor toughness (a third of the extra armor). Mini-bosses get +25% health per extra
colleague in the zone when they appear, armor toughness, and from Oranje up permanent Resistance I.

**Tier 5 and up get tougher mini-bosses.** If anyone of tier 5 or higher is in the zone when an Oranje or Rood mini-boss appears, it has
+50% health and +25% damage, and every extra colleague adds 60% health instead of 25%. Lower ranks among themselves get the normal one.
The Medical Director and the CEO of the Private Clinic are evokers, but they don't run from players: they stay and fight.

**Several calls at once.** The bigger the hospital, the more calls it can run at the same time, each with its own team:

| Tier | Calls at the same time | New calls a day (one Code Zwart on top) |
|---|---|---|
| Praktijk, Kliniek | 1 | 3 |
| Regionaal Ziekenhuis | 2 | 4 |
| Ziekenhuisnetwerk | 3 | 5 |
| UZ | 4 | 6 |

A hospital that grows gets a new board with its extra calls right away.

**Don't like today's calls?** The DECT in the top row of the Spoedbord swaps all waiting calls for a full new set. It asks for a second click, and works twice per
Minecraft day for the whole hospital, whoever clicks. Running calls and today's Code Zwart stay as they are. If only managers may take calls (hospital settings), only
they can do this. It doesn't work during an IT-storing. Config: `callRefreshesPerDay` (2, 0 turns it off), also in the admin menu under Settings, Hospitals.

- **You are on one call at a time.** Whoever takes a call brings the colleagues within 16 blocks who aren't on one yet.
- **Splitting up.** Already signed up for a colleague's call? You can still take another one from the board, or click a running call of your
  colleagues in the bottom row of the Spoedbord to join it. You leave the first call, and your helper comes along. Not if you're the only one online on your
  call, or if its mini-boss is down: then finish it (or `/call abandon`) first.
- Walking through the zone of another team doesn't sign you up if you're on a call yourself. Click **[Join this call]** in the chat (or type `/call join` in the
  zone) to stay and help.
- Every team has its own patients, mini-boss, ride and way home. Coming home finishes only your own call, and cancelling only cancels your own.
- A Rampenplan or surprise event waits until all teams are home.

**Big announcements stay in the zone.** The mini-boss's name, new objectives and "call cleared" only fill the screen of players who are in the call zone (the mini-boss's
name also for rivals there). Teammates elsewhere read it in the chat.

**One team per place.** Two calls never get the same or overlapping zones. If another team is already on a call in
the structure a Code Zwart would send you to, you get the next one nearby; if there is none, the board says so and the call
stays up. Zones aren't locked: rivals can still walk in, attack and loot. Only the Code Zwart buildings are (see below).

**Hired helpers.** Short on colleagues? The third row of the Spoedbord hires one helper per player, for your next call only,
paid from your own wallet. Booked helpers show up when the call starts and leave when you're home.

| Helper | Price | Health | Armor | What they do |
|---|---|---|---|---|
| Co-assistent | €40 | 40 | 4 | melee, 6.5 damage; 20% chance to faint for 4 s when a patient dies within 6 blocks (at most every 24 s) |
| Verpleegkundige | €90 | 30 | 4 | stays behind you; every 5 s 1 heart for the most wounded doctor within 10 blocks, and at the same time at least 8% of their health for the most wounded helper within 16 (or themselves); doesn't fight |
| Ambulancier | €150, from Regionaal | 80 | 12 | 4 damage; every 3 s up to 4 patients within 8 blocks turn on them, the mini-boss for 4 s out of 10 |

Health and damage go up 25% per triage colour. On a Code Zwart both are four times as high, everyone gets +6 armor and 8 armor toughness, and the Verpleegkundige heals 3 hearts at a time. Nobody hits them for 5 s? Then they slowly patch themselves up. What they kill counts
as yours, loot included. They never attack players, but rivals can attack them. If they die, or you do, the euros are gone.
They don't count as colleagues, so no extra patients. Only teams of 1 or 2 get helpers: with a third colleague at the start, or
walking into the zone later, all helpers go home and everyone gets their euros back. No hiring during a call. A server restart
cancels the call and pays the helper back.

**Code Zwart on your own?** Then bring up to **three helpers, one of each** (€280). The first one you book goes along on any call, the second and
third only on a Code Zwart: take another call first and they stay booked. When a colleague walks in, it's one helper each again and the
others go home with a refund. You can book a second helper once the Emergency Department is at level III.

**The Stagiair.** From ASO, HAIO or ANIOS you may supervise a student: click them next to the helpers on the Spoedbord, once. From
then on they come along on every call you take or join, on top of a helper and whatever the size of your team, until you click again.

- **Free.** Students don't get paid.
- **A second bag.** They carry 18 extra stacks: right-click them to open the bag, and what doesn't fit in your own full inventory they
  pick up themselves within 5 blocks (not what you threw away). Back home they hand everything over and leave; if the call ends
  while you're still out, they walk home with you.
- **They faint.** They don't fight, and when a patient dies within 6 blocks there's a 12% chance that they faint (at most once a minute
  after getting up). They stay down, bag shut, until you or a colleague right-clicks them and stays within 4.5 blocks for 2.5 seconds.
  The screen tells you where they lie. They also faint when you die, so the bag waits there with them.
- **They can be robbed.** 40 health, 4 armor, +25% health per triage colour. Patients can't hurt them while they lie there, but rivals can.
  Knocked out for real, the bag falls on the ground and there is no new student until the next in-game day.
- **Out of reach?** Click them twice on the Spoedbord and the faculty collects them. The bag is gone then.

Logging off or a server restart loses nothing: the student and the bag come back with you.

**A ride to the call: the MUG.** Once you've taken a call, the bottom row of the Spoedbord calls a ride. After 10 seconds it takes
every colleague within 16 blocks of the board, with their helpers, to just outside the zone. Sneak (or walk away) to stay behind.

| Ride | Price | |
|---|---|---|
| MUG | €25, Code Zwart €100 | once for the whole team (not for colleagues on another call), from the wallet of whoever calls it, paid when it leaves |
| MUG helicopter | free | needs a working level III Helipad; one flight per in-game day |

Get hit while you wait and you miss the ride; if that happens to whoever called it, or they leave, the ride is cancelled and costs nothing.
Only while the team is still on its way: once somebody is in the zone, latecomers walk. It stops on dry land at the surface, or on
the water if there's nothing else. On the MS Norovirus the helicopter lands on the helideck.
Both go to the Nether too, onto the square in front of De Mutualiteit. If you want to leave before the call is cleared, you need your own portal.
The ride home, once the call is cleared, is free (see above).

**Modifiers** (+% on invoices and the extraction bonus): Pediatric Ward Outbreak (fast baby zombies, +25%),
Flu Season (hits can infect you, +25%), Strike Day (Weakness in the zone, +50%), Full Moon (twice the waves, +40%),
Power Outage (Darkness, +30%), Boron & Boulpaep Exam Week (textbook drops, the boss throws de Boron and may drop it from Oranje up, +20%),
RIZIV Audit (boss +50% health, +60%), Hypochondriac Convention (50% more but weaker patients, +20%),
Lawyers on Site (**ambulance chasers**: Malpractice Lawyers, Debt Collectors, Rival Hospital Interns... join the mini-boss after 3 s, a new
group every 25–45 s once the last one is beaten; they leave when the mini-boss is down, +75%).

**Special calls.** Nearly half of the Oranje and Rood calls have a story of their own, and one in five Groen and Geel calls: always the same colour, with their own patients, twist and mini-boss, at a normal address.
The mini-bosses are as tough as the others of that colour. They need a Spoedarts, like every call with a modifier, except the springkasteel (`world/SpecialCall.java`).

| Call | Colour | Patients | Twist | Mini-boss | Bonus |
|---|---|---|---|---|---|
| Fall on the Springkasteel | Groen or Geel | zombies and husks, 60% of them toddlers; most of them on the castle | Everybody bounces | Het Feestvarken (80 on Groen, 150 on Geel) | +25% |
| Anatomy Night | Oranje | skeletons, strays, bogged | One in four gets up again after you treated it, once | Skelet van de anatomieles (270 health) | +40% |
| Diving Club Party | Oranje | drowned, zombies | Everything moves as if under water: you jump high and fall slowly | The Decompression Chamber (280) | +40% |
| Pharma Congress | Oranje | pillagers, vindicators, witches | A free sample every 20 s: a random side effect for 8 s, good or bad | The Big Pharma CEO (270) | +45% |
| House Call in a Krot | Oranje | zombie villagers, skeletons, cave spiders, vindicators; most of them in the house | Every 20 s the lights go out for 4 s and an extra patient turns up | Bomma Germaine (280) | +45% |
| Private Clinic | Rood | vindicators, pillagers, witches, zombie villagers | They are insured: 6 extra hearts each | The CEO of the Private Clinic (455) | +80% |
| Burns Unit Overflow | Rood | husks, zombies, magma cubes (the small ones they split into are just as tough for their size), wither skeletons | 40% of their hits set you on fire for 3 s; Fire Resistance helps | The Head of the Burns Unit (470) | +65% |
| Closed Ward Open Day | Rood | zombies, skeletons, strays, cave spiders | Sprinting brings an extra patient, at most every 8 s | The Head Nurse of the Closed Ward (490) | +60% |

**Every call has its own building**, and most of the patients and the mini-boss are in it. Code Zwart has its own permanent ones. `tools/call_buildings.py` draws them, `world/CallBuilding.java` puts them up
within 24 blocks of the address when the team gets close, on natural ground only: never where somebody has built or on hospital grounds. Without room for one (steep hills, water) the call goes on without it.
Nobody can break, build or blow up anything there. Once the call is over and nobody is within 24 blocks, the world gets back exactly what was there, trees included, also after a restart. A chest with loot in it stays.

| Call | Building |
|---|---|
| Routine Call | an ordinary Flemish house, or frituur 't Infarctje |
| Pediatric Ward Outbreak | daycare De Bijtertjes, with a ball pit |
| Flu Season | the vaccination tent |
| Strike Day | the picket line: three union tents and burning barrels (outdoors) |
| Full Moon | the observatory |
| Power Outage | the emergency generator, which is being looked at |
| Boron & Boulpaep Exam Week | the study library |
| RIZIV Audit | the RIZIV office, four counters, none of them open |
| Hypochondriac Convention | the parish hall |
| Lawyers on Site | the courthouse |
| Anatomy Night | the anatomical theatre |
| Diving Club Party | the pool, with the decompression chamber |
| Pharma Congress | the congress hall |
| Private Clinic | Kliniek De Gouden Heup, two floors |
| Burns Unit Overflow | the burnt-out wing |
| Closed Ward Open Day | the closed ward |
| House Call in a Krot | the krot |
| Fall on the Springkasteel | the springkasteel |
| Man Stuck in a Chimney | the house under the chimney |

**Mini-bosses:** Groen: The Hypochondriac, Drunk Student at the ER. Geel: The Chief Resident, The Patient's
Angry Mother. Oranje: Head Nurse Godelieve, Big Pharma Rep. Rood: The Medical Director, Professor Boulpaep
(throws de Boron). From Geel up they call in their Overworked Interns at half health. During Exam Week **Professor Boron**
takes over, exactly as tough as the boss that would have come (Professor Boulpaep stays).

**Vanilla loot.** Twelve mini-bosses are rich enough to always leave some of it behind, mostly three kinds, on top of the normal loot (the call's bonus and extra colleagues don't
change the amount). When Professor Boron takes over a call, there is none.

| Mini-boss | Call | Drops |
|---|---|---|
| The Patient's Angry Mother | Geel | 3–5 gold ingots, 4–6 iron ingots, 2–4 golden carrots (her packed lunch) |
| Het Feestvarken | Groen and Geel, Fall on the Springkasteel | 1 cake |
| Bomma Germaine | Oranje, House Call in a Krot | 4–6 iron ingots (the silverware), 8–12 cookies |
| Big Pharma Rep | Oranje | 5–8 Bottles o' Enchanting (free samples), 4–8 lapis lazuli, 1 golden apple |
| The Medical Director | Rood | 2–3 diamonds, 4–6 gold ingots, 4–6 Bottles o' Enchanting |
| The Big Pharma CEO | Oranje, Pharma Congress | 5–8 Bottles o' Enchanting, 3–5 gold ingots, 1 golden apple |
| The CEO of the Private Clinic | Rood, Private Clinic | 1–3 diamonds, 5–8 gold ingots, 1 golden apple |
| The Head of the Burns Unit | Rood, Burns Unit Overflow | 2–4 blaze rods, 3–5 gold ingots, 2–4 magma cream |
| The Ship's Cook | Code Zwart, Infectieziekten | 8–12 golden carrots, 2–3 golden apples, 1–2 diamonds |
| The Clerk of Loket 4 | Code Zwart, Verzekeringsgeneeskunde | 1 netherite scrap, 4–8 gold ingots, 8–12 Bottles o' Enchanting |
| The Barrier | Code Zwart, Geriatrie | 5–8 gold ingots, 8–12 iron ingots, 2–3 diamonds |
| De Giscorrectie | Code Zwart, Studentengeneeskunde | 10–14 Bottles o' Enchanting, 12–20 lapis lazuli, 1–2 diamonds |

**Kerstwacht (24 December to 6 January).** Somebody has to work over Christmas. By the server's own calendar:
One day in four, one of the calls on the board is a **Man Stuck in a Chimney** (+50%), in the hardest colour somebody in the hospital
can take right now, with or without a Spoedarts. Once the patients are treated he gets out: **De Kerstman** (BMI 41, refuses his statins), about as tough as the other
mini-bosses of that colour, with Overworked Elves instead of interns. He drops cookies and a lump of coal, on top of the normal loot. The chimney's top is made of display entities,
so it leaves no blocks behind. After the holidays it all stops by itself; the config option `kerstwacht` can force it `"on"` or `"off"`. `tools/kerst_assets.py` makes the present.

**Signature attacks.** Every boss (calls, Code Zwart, exams and the PhD) has its own look and one attack of its own, about every 10 seconds.
It always warns first with a pose, a line of text and particles where it will land, and the boss stands still meanwhile
(except during the pop quiz). Damage is a multiple of the boss's normal hit; armor and a vanilla shield help, hired helpers take half.

**On a Rood call and a Code Zwart a hit also poisons you**, and that goes straight through your armor: **Poison II** for 6 seconds from Professor Boulpaep,
Professor Boron, the Head of the Burns Unit, De Kerstman, the Ship's Cook and De Giscorrectie, **Wither II** for 5 seconds from all the others. The Internist set and Kind & Gezin stop
the Poison, Nefrologie the Wither, and the Antigif ampoule makes both shorter. The ordinary hits of these bosses don't do this. Below half health the five Code Zwart bosses
wait only half as long between two attacks.

**The whole room.** Every Code Zwart boss takes turns with a second attack: every third one, and every second one below half health. It jumps to a corner of its
room, the floor turns red, and 5.5 seconds later it hits **everybody in the room** for 1.3× its normal damage (helpers half), however far away you are. The only safe
places are the **green circles** marked SAFE: at least one within 14 blocks' walk of everybody, usually two to choose from, and more for a big team. Afterwards the boss is out of breath for 2 seconds.

**Three Code Zwart bosses hit through your armor**: Number 743, the Barrier and De Giscorrectie ignore 30% of it with every hit, helpers' armor included. They say so when they show up.

**Mini-bosses and hostile mobs are on the same side.** They can't hurt each other, so a stray arrow no longer makes a boss turn round and fight its own patients.
In a Code Zwart building the patients don't hurt each other either.

| Boss | Attack | How to dodge | Damage without armor |
|---|---|---|---|
| The Hypochondriac | Sneezes in a cone; you catch a random symptom for 5 s | Leave the yellow cone | 4.5 |
| Drunk Student at the ER | Charges in a line, then naps for 2 s | Step aside, then hit back | 5 |
| The Chief Resident | Ward round: spins with discharge letters, Slowness I | Stay 4 blocks away | 10 |
| The Patient's Angry Mother | Jumps to where you stood, handbag first; Weakness I | Leave the circle | 10.5 |
| Het Feestvarken | Belly flop: jumps to where you stood; Nausea | Leave the circle | 1.5 × a normal hit |
| Head Nurse Godelieve | Throws three IV poles, each aimed anew; Slowness II | Keep sidestepping the red line | 13 each |
| Big Pharma Rep | Five free pens in a fan; patients within 10 blocks get Speed I and Strength I for 8 s | Stand between the lines | 11.5 |
| The Medical Director | Budget cuts: two rings along the ground, Slowness II | Jump over them | 15 each |
| Professor Boulpaep | Drops a giant Boron & Boulpaep on you | Leave the circle | 22 |
| Professor Boron | Pop quiz: true or false, 5 seconds | Stand in the right circle (a right answer gives Regeneration I) | 1.5 × a normal hit |
| Skelet van de anatomieles | "I need a VOLUNTEER": a circle follows you and stops, the skeleton appears there and strikes; Wither II | Run when the circle turns red | 16 |
| Bomma Germaine | "Give bomma a KISS": a circle follows you and stops, and there she is; Slowness II | Run when the circle turns red | 16 |
| The Decompression Chamber | Decompression stop, 2.5 s; Nausea | When the bell rings, stay inside the ring around you | 17 |
| The Big Pharma CEO | Two walls of pills | Stand between the green lines, they move for the second wall | 11.55 each |
| The CEO of the Private Clinic | Two invoices fly after you | Keep walking | 17 |
| The Head of the Burns Unit | Four turning jets of fire | Walk along with them, or stay 7 blocks away | 14, and you burn |
| The Head Nurse of the Closed Ward | "SHHHHHH": a wave through the whole ward; Slowness II | Crouch until it has passed | 8.5 |
| De Kerstman | Throws three presents, each at somebody; Slowness I | Leave the circles | 1.2 × a normal hit |
| Number 743 | "I was here FIRST!": three rows of waiting patients shuffle across the room; Slowness II | Stand in the gap in each row, between the green lines | 31 each |
| The Ship's Cook | "Second helping!": two waves of soup across the whole deck; Nausea and Hunger III | Get up on something, or jump over them | 26 each |
| The Clerk of Loket 4 | REFUSED: five giant stamps, each lands where you just stood; Slowness II | Don't stand still | 24 each |
| The Barrier | Swings its arm all the way round, twice, the second time faster; Slowness II | Jump over it | 34 each |
| De Giscorrectie | A multiple choice question: the floor around it is split in A, B, C and D, and the red pen comes down on the wrong ones; Weakness | Stand on the right answer (6 s). Off the sheet counts as blank, and hurts a little too | 34, blank 14 |

Examiners and the PhD jury do the same, but only ever hit their own candidate. They wait while you have Slowness, and the
jury attacks one at a time.

| Boss | Attack | How to dodge | Damage without armor |
|---|---|---|---|
| Admission Exam Proctor | "Pencils down!" | Stop hitting until the ring is gone | 4.5 |
| Professor of Anatomy | Throws a femur, and it comes back | Sidestep, twice | 6 |
| Clinical Skills Examiner | "Next station!" | Run to the green circle before the bell | 9.5 |
| Head of Department | "My office. NOW.": pulls you in, then slams the desk | Run out of the red circle | 11.5 |
| RIZIV Board Examiner | A giant DENIED stamp with lines in a cross | Leave the circle along a diagonal | 17 |
| Hoofdgeneesheer | "FORE!": a golf swing in front of them | Get behind them, or far away | 11 |
| Accreditation Inspector | Three strips of red tape | Step off the strips | 7 each |
| Chairman of the Board | A merger: two gold walls close in on you | Walk out between them | 19 |
| RIZIV Controlearts | A burning beam through the magnifying glass follows you | Keep walking | 12 each, three at most |
| Professor of Biostatistics | Takes three samples of you: a bell curve of bars comes up around you, the mean | Be an outlier: get out of the marked area, three times. Then hit back: for 5 s he stands still and takes double damage | 17 each |
| Reviewer 2 | Five comments, each lands where you just stood | Keep walking | 5 each |
| Promotor | The deadline: a ring closes in on you | Jump over it | 6 |
| Co-promotor | Takes a flight and lands next to you | Leave the circle | 7.5 |
| External Jury Member | "More of a comment than a question", in a fan | Stand between the lines; they shift | 11.5 each |

Code: `world/BossMoves.java` and `world/ExamMoves.java` (attacks), `world/BossLook.java`, `client/boss/*`; shapes in `assets/hospimc/boss_shapes.txt`, textures from `tools/boss_looks.py`.

**Specialised calls need the Emergency Department.** Without level II the board only has routine Groen and Geel
calls (no modifiers). At **Emergency level II** a **Spoedarts** takes post at the Spoedbord and hands out calls
with modifiers and Oranje calls; at **level III** also Rood and Code Zwart (your rank still decides what you may take).

**Code Zwart.** The endgame: once the Emergency Department is at level III and a
huisarts or specialist is online, the board adds an extra call that sends you into one of
the mod's own buildings, the nearest of its kind. **One a day** for every hospital, whatever its tier: once you've taken it, a refilled board has no new one until tomorrow. Code Zwart patients have ×6 health, ×5 damage (×3.2 on the ferry and in the Mutualiteit, and only ×2 for the vindicators and piglin brutes there, whose axes add their own damage: 18 and 20 a hit), +16 armor (+5 toughness) and 30%
knockback resistance; mini-bosses have 2370 health for up to three colleagues (+395 for every one after that), armor toughness and Resistance I. The zone is 64 blocks
around the building, the fight has 30 minutes, and the mini-boss drops Patient Files, a Training Position,
Adrenaline, a 40% chance at a RIZIV Number and a 15% chance at an ultimate weapon (still class-locked).
To get to the Nether you need your own portal, the MUG or the helicopter; the free ride home works from there too.

| Call | Building | Where | Mini-boss | Bonus |
|---|---|---|---|---|
| Longziekten | Jessa Ziekenhuis bouwwerf | taiga, dark forest | Number 743 (waiting since 1953) | +80% |
| Infectieziekten | MS Norovirus, the Oostende-Dover ferry | any ocean, on the surface | The Ship's Cook | +80% |
| Verzekeringsgeneeskunde | De Mutualiteit, the head office | the Nether | The Clerk of Loket 4 | +100% |
| Geriatrie | The hospital car park, down to level -5 | under plains, forests, deserts and savannas | The Barrier | +80% |
| Studentengeneeskunde | UHasselt, a small campus | plains, forests, meadows, savannas | De Giscorrectie | +80% |

**Made for a team.** A Code Zwart counts on a **team of 3**, or one doctor with helpers. With fewer colleagues you still get the patients and the
mini-boss for three (38 patients); from the fourth colleague on it grows as usual. And it notices when it's **understaffed**: for every
pair of hands short of three, everybody there hits 5% harder and walks 5% faster. That goes by the people you bring, helpers included: whoever dies or leaves
afterwards still counts, and a colleague who walks in later makes up for a missing pair. A Stagiair doesn't count. Going alone isn't forbidden: the Spoedbord warns you and asks for a second click. Without courses on your weapon
and armor (see [Bijscholing](#upgrades-and-room-blocks)) you'll most likely come home on a stretcher.

Each call goes step by step, for the whole team together: see *The Code Zwart buildings*.

**Department doctors.** NPCs that come free with a working department at **level II** (one of each per hospital, so seven at
most): the **Spoedarts** (Emergency), the **Radiologisch technoloog** (Radiology Dept.:
the board shows each call's mini-boss, and call mobs and chasers glow through walls), the **Klinisch bioloog**
(Lab: right-click with 6 Blood Samples for a Casusverslag, and lab results on every extraction: +1 Casusverslag,
+2 from Oranje), and the **Anatoom-patholoog** (Pathology: when a member dies on a call, the autopsy recovers
half their Ereloonnota's and Casusverslagen into the desk storage), and the **Psychiater** (PAAZ: paid sessions, see below).
The **Apotheker** (Pharmacy) gives members within 6 blocks Regeneration II, and the
**Boekhouder** (Facturation) stands behind the Billing Counter (beside it if there is no room) and opens its menu; no bonus. Every one of them, and the receptionist, has
their own outfit (`tools/staff_looks.py` paints them). The department NPCs turn to a player within 5 blocks they can see, and
back to their own room block (the Spoedarts: the Spoedbord) when nobody is near.

**Huisbezoek bonus.** House calls are what a huisarts does (Praktijkhouder, Kringvoorzitter and Professor huisartsgeneeskunde too): +30% extraction bonus and +50% chance on
Ereloonnota's from patients they kill on a call, to make up for the smaller ereloonsupplement (+15% against +25%).

**Ordinary mobs** in the wild pay a little: +1 XP each (+5 for a rare ★ one, +15 for a ★★ one) and a 3% chance on an Ereloonnota,
on top of their usual drops. Night-shift patients who are still around after dawn count as ordinary mobs too.

Running calls are kept in memory: a server restart cancels them (what you carry stays in your inventory).
Commands: `/call` (status), `/call home` (the free ride after a cleared call), `/call abandon`. Operators: `/call admin here <groen|geel|oranje|rood|zwart>` (a test
call 30 blocks away; zwart only works at one of its own buildings, stand at the door), `/call admin here <colour> chimney` (the Christmas call, also outside the season), `/call admin here <colour> <name>` (a special call or a modifier, such as `rood burns_unit`, `groen springkasteel`, `geel flu_season` or `groen none`), `/call admin boss` (skip to the mini-boss), `/call admin reroll` (new calls on the board).

**Voorschrift Liggend Vervoer** (teleport home). Shapeless: paper + Mutualiteit klevertje + redstone gives 2. Right-click
it, then stand still for 10 seconds while the ambulance comes; moving or taking damage cancels it. It drops you at
your hospital's reception desk and uses up one prescription. Not usable in the middle of a call (after it, the ride home is free), overworld only, and one ride per 10 minutes (kept through
relogs and death).

### The Code Zwart buildings

Five buildings of our own, in land that nobody has explored yet. `/locate structure hospimc:jessa_bouwwerf`, `hospimc:ms_norovirus`,
`hospimc:mutualiteit` (in the Nether), `hospimc:hospital_parking` and `hospimc:uhasselt` find the nearest one (operators).

**They are locked.** Nobody gets in without a Code Zwart at that very building: whoever tries is put back outside, and can't break, place or
open anything in there either. Once your hospital has cleared a building, all of its members can come and go there **for good** (that one, not
the others of its kind). Rivals stay out until they clear it themselves. **No breaking or placing blocks** in there until the building is cleared, also
not for the team on the call: no blocks, buckets or fire, and explosions leave the walls alone. Buttons, lokets, barrels and crates work as always. On a
new Code Zwart in a building you cleared before, that counts again until the mini-boss is down. Give up halfway and you have 3 minutes to leave. The bouwwerf's garden and
the square in front of De Mutualiteit are open to everybody. Creative and spectator mode ignore the lock.

**The patients come with you.** Whoever is left behind more than 18 blocks away or on another floor, or is stuck where nobody can reach them, turns up in the room
you're in after a few seconds, as wounded as they were (at most 4 a second, not while you or a helper are fighting them). The 38 patients are also
spread over the steps: once you've treated your share for a step, at most 6 are around until you get on with it.

**The room of the boss locks too.** Once the mini-boss is there, whoever is in its room (the waiting hall, the pool deck, the top floor, level -1 without
the ramps, the agora) can't leave it until the boss is down: you're put back where you last stood. Not inside yet? Then you can still walk in, late colleagues too, but not out
again, and from outside you can't hurt the boss. If you die you're out, and you may walk back in. Log out and you're still in there when you come back. The boss can't leave either. Giving up the
call opens the room.

**Doors don't stop the patients.** Nobody on a Code Zwart is taller than 2 blocks (wither skeletons are a bit shorter there), only the mini-boss can be, and they walk through open cabin doors, gates and tape.

**They repair themselves.** When a team arrives for a new Code Zwart, the whole building is put back the way it was: walls, furniture, patients, the loot in
the barrels and a new supply crate. So it doesn't matter if the last visitors looted it and took the walls home. Anything players built or
stored inside is replaced; what was in their chests lies on the floor. Don't live there.

There is loot in the barrels and one supply crate per building. The buildings are cheap concrete, so demolishing one won't make you rich.

**Jessa Ziekenhuis bouwwerf (Longziekten).** A hospital that has been "nearly finished" since 1953: three floors, a basement, a roof terrace and a yellow crane you can see from far away.

1. **Take a ticket** at the machine in the waiting hall. You are number 744. Until then the stairs are fenced off.
2. **Pull the power lever** in the boiler room, in the basement. It's dark, and patients come at you on the way. When the lights go
   on, the morgue drawers open behind you.
3. **Clear the ward** on the first floor. They get out of the beds and the iron lungs.
4. **Press NEXT** on the director's desk, on the second floor.
5. **Number 743** gets up in the waiting hall. At half health the skeletons on the benches decide they have waited long enough too.

**MS Norovirus (Infectieziekten).** The Oostende-Dover ferry, in quarantine since the seafood buffet. Climb aboard over the car ramp at the back.

1. **Wash your hands** at the hand gel, everybody on board, or the quarantine tape stays up.
2. **Close the three seafood buffets.** The guests don't let you while they're still eating: treat them first.
3. **Find Patient Zero** in the cabins upstairs. Every cabin has a Bristol stool chart next to the door, and you want a **type 7**. Knock on a wrong door and you wake two patients.
4. **Sound the horn** on the bridge, all the way up.
5. **The Ship's Cook** is waiting at the pool bar. At half health he rings the dinner bell and the guests come up for seconds. Fall overboard with him if you like: a second later he's back at the bar.

**De Mutualiteit (Verzekeringsgeneeskunde).** The head office of the health insurance, on a rock over the lava. Of course it's down there.

1. **Take a form** at the machine by the front door. Nobody goes upstairs without one.
2. **Get three stamps**, at Lokets 1, 2 and 3, in whatever order they feel like today. Click the loket and stay within 8 blocks for 25 seconds while the queue behind you gets impatient. The stamp comes after those 25 seconds, however many patients are left; Loket 4 does want everybody treated first.
3. **Ring the bell** at Loket 4, on the top floor, once everybody has been treated.
4. **The Clerk of Loket 4** comes back from her break. At half health her three colleagues are open after all.

**The hospital car park (Geriatrie).** Five levels under the grass, look for the big blue P. Three visitors went looking for their car. In 2009.

1. **Take a ticket** at the barrier.
2. **Find the three lost visitors**: their car honks and its license plate flashes. Each one is further down than the last.
3. **Pay** at the machine on level -5. Coins only, and the patients have the coins.
4. The lights go out. **Get back up** to level -1.
5. **The Barrier** doesn't accept your ticket. Every 15 seconds it lets in a Traffic Warden, a Wheel Clamper or a Double-Parked Visitor for every colleague there
   (two each at once at most). They're worth nothing and leave when it's down. At half health every driver on level -1 gets out as well.

**UHasselt (Studentengeneeskunde).** A small version of the campus in Diepenbeek: the glass hall and the white Gebouw D in the west, the brick Gebouw E in the east, and
"de straat" in between. The whole campus is sick, and it has nothing to do with the exams.

1. **Get a student card** at the info desk in the glass hall, or the gates stay shut.
2. **Follow the lecture**: start the projector in the aula and stay there. It takes 30 seconds, and then there are two "last" slides.
3. **Take the exam** in the exam hall. The question is on the blackboard and in the chat; press the box under A, B, C or D. You need **4 points**, and a wrong answer
   costs one and wakes up three patients.
4. **Hand it in** at the dean's office, on the top floor of Gebouw E, once everybody has been treated.
5. **De Giscorrectie** ("the guess correction") waits in the agora. At half health it calls the exam committee.

## Burnout

Too many calls in a row wear you out. Every call you show up for adds **25** to your burnout meter (0–100).
It goes down by itself, **4 per minute**, as long as you're not on a call or wachtdienst, so a normal break between
calls is enough. A night's sleep or the couch of the **PAAZ** (see *Your hospital*) clears it completely. Dying doesn't.

| Meter | Effect |
|---|---|
| 45 | Burnout I: 4% slower, 5% less melee damage |
| 70 | Burnout II: 8% slower, 10% less melee damage |
| 90 | Burnout III: 12% slower, 15% less melee damage |

`/medbro` shows your meter. Config: `burnoutEnabled` (default `true`), `burnoutPerCall` (25) and
`burnoutRecoveryPerMinute` (4). Operators: `/medbro admin burnout <player> <0-100>`.

## Night shift

Every in-game night, delirious patients (tougher zombies) stagger towards the bases of players who are
home, in waves every minute: 2 new patients per player at home, 3 from tier 3. There are never more
than 4 around one hospital at once, plus 1 for every extra colleague at home (at most 8). At dawn everyone who fought gets 10 XP per patient (max 80), plus 30
if they didn't die during the shift.

Light doesn't stop them: they also appear next to torches. Operators can change that for the whole server with
`/medbro admin nightshift respectlight on` (`off` to undo, without either to see the current setting). Patients then only
appear where no torch, lamp or other block gives light, like normal monsters. That doesn't call off the shift: if it's all
lit around your border, they appear further away in the dark (up to 44 blocks outside it) and walk in, straight through the light.
It works from the next wave and is saved in the config
(`nightShiftRespectsLight`, default `false`).

## Your hospital

Everyone can open their own praktijk, whatever their rank, or work in someone else's hospital after an invite (see
Members below). Growing it is another story: the top hospital tiers and level III rooms still need high-ranked members.

Craft a **Reception Desk**: 3 White Wool on top, Planks – Bandage – Planks in the middle, 3 Planks at
the bottom. Place it and **right-click** it: *"Do you want to open your own praktijk?"* Say yes and the desk is
**bound to you** and your hospital opens:

* It claims a square area around the desk, full height. Other players can't break, place or open
  anything inside, unless they're members of your hospital.
* **Members:** the owner or a Ziekenhuismanager invites colleagues with `/medbro hospital invite <player>` (online; valid 5 minutes); they
  answer with `/medbro hospital accept` or `decline` (clickable in chat). `/medbro hospital kick <player>` (see the roles),
  `/medbro hospital leave` (members) and `/medbro hospital info` (who works here). One hospital per player.
  Colleagues count as teammates for heals, buffs and area attacks.
* A non-member who right-clicks your desk or Receptionist is told they are not part of the hospital.
* **Only the owner can break the desk, or place it again after packing it** (operators too, unless `operatorsCanBreakDesks` is `false` in the config).
* **Explosions:** creepers, TNT and other explosions break no blocks, paintings, item frames or armor stands inside the border. They still hurt whoever stands next to them.
* **Withers and endermen:** a Wither can't smash or blow up blocks inside the border, and endermen can't take blocks or put them down there.
* **Fire:** nothing burns down inside the border. Fire doesn't spread there, also not from outside, and lightning, lava and
  blazes light nothing. Fire you light yourself still burns: on netherrack it stays (so a fireplace works), elsewhere it goes out after a while.
* Inside your base you and teammates get regeneration; the owner also gets resistance.
* **See the border:** click *Show base border* in the desk menu (or `/medbro border`) to draw the edge with particles for 30 seconds. Walking into or out of a base shows a short message above the hotbar; `/medbro messages` turns those off for you.
* **Annexes** (UZ only): when the square around the desk isn't enough, a Hoofdgeneesheer or Ziekenhuismanager buys a
  **Bouwvergunning** (building permit) in the hospital menu: €5.000 for the first, €1.000 more for each next one, 8 at
  most, kas first. Place the yellow poster and the 65×65 blocks around it join the hospital, with everything the border
  does (protection, bonuses, rooms, handing in loot). That area has to **border** the hospital or another annex, so the
  poster itself can stand up to 33 blocks outside the border. It can't touch another hospital. Breaking the poster removes
  its annex, and annexes that were only connected through it stop working until they're connected again. Right-click a
  poster to see the whole border; the maps show it too. Lost the block? The menu gives you a new one for free.
  Night-shift and Rampenplan patients still come from outside; guards patrol around the desk and go into an annex after
  someone they saw there. Size and maximum: `annexRadius` and `annexMax` in the config.
* One desk per hospital. **Moving:** when the owner breaks the desk, they get a *Packed Reception Desk* with the
  whole storage inside. Place it somewhere else and the same hospital reopens there: tier, rooms and their levels,
  name and storage all come along. (Move your room blocks inside the new border afterwards.)
  The hospital data isn't stored in the block, so even a lost desk never deletes the hospital: the owner
  right-clicks any new desk and chooses to reopen it there.

### Hospital roles

Three roles decide what you may do in the hospital. They are separate from your career rank and give no perks.

| Role | Who | May do |
|---|---|---|
| **Hoofdgeneesheer** | the owner | everything; the only one who hands out roles, fires managers, renames the hospital, changes its settings, moves the desk and can hand the hospital over |
| **Ziekenhuismanager** | members the owner picks | buy tiers, rooms and room levels, hire and fire guards, invite people, fire Artsen |
| **Arts** | everyone else, and every new member | build, take calls, use the rooms, shops, storage and lab |

The owner clicks a colleague in the **👥 Members** tab to pick their role or fire them, or uses
`/medbro hospital role <player> manager|arts` (also for offline members). Someone who leaves and comes back starts as Arts.
If you aren't allowed to do something, the game tells you which role you need.

**Handing over the hospital:** the owner clicks a colleague in the **👥 Members** tab and picks **🔑 Hand over**, or uses
`/medbro hospital handover <player>` (also for offline members). After an "are you sure?" the colleague is the new
Hoofdgeneesheer and the old owner stays on as Ziekenhuismanager. Tier, rooms, storage, archives and members all stay.
If the owner is gone, an operator does it with `/medbro admin handover <owner> <new owner>`; the new owner may then also be
someone who doesn't work in a hospital yet. The new owner can have any rank.

### Bewakingsagenten (guards)

A security guard with a flashlight, a hi-vis vest and one judo lesson. **🔦 Guards** in the hospital menu, at the Reception
Desk; the owner and Ziekenhuismanagers can hire. You pay once, from the kas first and then your own wallet.

| Guard | Cost | From |
|---|---|---|
| first | €500 | Praktijk |
| second | €1.500 | Regionaal Ziekenhuis |
| third | €4.000 | UZ |

* They patrol inside the border, open doors with their own keys (and close them again), and fight **monsters** there. Not
  creepers, not examiners, and endermen and the like only when those are after your staff. Their
  kills give no euros, XP, klevertjes or other player rewards, only what the monster drops anyway.
* An **outsider** gets a warning and **10 seconds** to leave before the guard attacks. Whoever hurts staff inside the border, or a guard,
  gets no warning for a minute. A target in the flashlight's beam glows.
* Players with an **open invite** are left alone. Expecting more friends? Turn on **Visiting hours** in the settings.
* 60 health, 6.5 damage and 8 armor, plus 10 health and 0.6 damage per hospital tier. Staff can't hurt them. One who dies is back **the next
  in-game day**, for free. Firing one gives nothing back.
* With `pvpEnabled: false` they only fight monsters.

### Rampenplan (hospital siege)

Sometimes you don't have to go to the patients: all of them come to you. On some in-game days (20% chance per hospital, and at least
3 days after the last one) the Spoedbord offers a **Rampenplan** and your colleagues hear about it in chat. Nothing happens until
somebody clicks its goat horn twice, on a Spoedbord inside your own border, so nobody gets raided while offline.
Whoever may take calls may start it. No calls while it lasts, and it counts as one call for burnout.

* You get **30 seconds** to prepare. Then waves of patients storm in, each from one side, with 15 seconds between them: Monday Morning,
  the School Trip, the Ski Bus, the Festival Shuttle, Everyone Who Googled It (from Kliniek) and the Complaints Department (from Regionaal).
  After the last wave the Minister of Health comes in person: **Frank Vandenbroucke**, see below.
* Patients head for the **Reception Desk**, and fight every player or guard they meet on the way. Those who reach it with nobody
  keeping them busy wear out **reception's patience**, the minister most of all. It recovers between waves. At 0% you lose.
* **Closed doors** hold them up until they force them, and a door closes again by itself. Nothing breaks. Walling in the desk doesn't work:
  patients know about the laundry chute.
* **Guards** fight along, hired helpers and Stagiairs don't. Every extra colleague inside the border brings 30% more patients and gives the minister 25% more health.
* You also lose if nobody is around the hospital for a minute, or after 20 minutes. Losing only costs you the reward.

| Hospital | Waves | Patients in the first wave | Minister's health | Subsidy for the kas |
|---|---|---|---|---|
| Praktijk | 3 | 6 | 390 | €400 |
| Kliniek | 3 | 8 | 525 | €800 |
| Regionaal Ziekenhuis | 4 | 8 | 680 | €1.600 |
| Ziekenhuisnetwerk | 4 | 9 | 900 | €3.000 |
| UZ | 5 | 10 | 1150 | €5.000 |

**Frank Vandenbroucke, Minister of Health**, thinks your hospital is far too popular. He takes turns with three attacks, and below half
health consultation is over and they follow each other faster:

| Attack | What happens | What to do |
|---|---|---|
| Ribbon Cutting | he opens a new wing, twice, with very large scissors | don't stand on the red ribbon |
| The Supplement Cap | a ceiling comes down around him | get out from under it, or sneak |
| The Reform Package | files rain down on marked spots | keep moving |

He doesn't die: when he has had enough, his patients go home and he signs your budget. A parody of the job, not of the person. None of his lines are real quotes.

Everybody who defended for at least a minute also gets 2 to 6 **Casusverslagen**, and the minister leaves some loot behind.
Give up by clicking the horn again, twice. A server restart ends a Rampenplan without a winner; you can start it again that day.
Operators: `/call admin rampenplan` puts one on your Spoedbord. Config: `rampenplanChancePercent` (20, 0 turns it off) and `rampenplanRestDays` (3).

### Surprise events

Every now and then something odd happens at a hospital where somebody is home. Rare on purpose: about once every 4 in-game days on the whole server,
one at a time, never the same one twice in a row, and only by day. Never while that hospital is on a call or has a Rampenplan, or while a colleague takes an exam.
Everyone who works there sees it in chat and on a bar at the top. Nothing breaks and nobody loses anything: ignore one and it passes.

| Event | What happens | Done right |
|---|---|---|
| **Accreditatie** | Two inspectors walk past your rooms for 5 minutes (needs 2 rooms). A monster they see must be gone within 20 seconds, and every room must work when they leave. | €100 for the kas, €75 more per hospital tier, and a Casusverslag for everybody there. Fail: a very long report. |
| **IT-storing** | The Spoedbord shows nonsense. You can still take a call, but only find out which one afterwards. Nothing above your rank, no Code Zwart. | +50% on invoices and the extraction bonus |
| **Corpus alienum** | Somebody walks in with something stuck somewhere. Right-click, pick one of three methods, two tries. | €20, 15 XP, the object itself, three odd items, sometimes a trinket |
| **Farma-rep** | Didier sells five things next to the reception desk, each once. One is always a placebo (never the most expensive one), and his sales talk gives it away. | trinkets, odd armor, medication and coffee at suspicious prices |
| **Staking** | Your department NPCs stand outside with signs. Their rooms keep working. Give each a Hospital Coffee. | 10 XP per coffee, €25 per striker for the kas once all are back |
| **Lost minister** | The Minister of Waiting Lists (made up) is lost 120 to 220 blocks away. Right-click to be followed. Every hospital with somebody home hears it, and rivals can take over after 10 seconds. | first hospital: €150 for the kas, €100 more per tier. Escort: 25 XP and 2 Casusverslagen |

A server restart ends an event without a result. Operators: `/medbro admin event` shows what is going on,
`/medbro admin event accreditatie|it_storing|corpus_alienum|farma_rep|staking|lost_minister` starts one at your own hospital, `stop` ends it,
`on|off` and `days <n>` change the settings. Config: `randomEventsEnabled` (true) and `randomEventDays` (4, the average gap; the real one is up to a quarter shorter or longer).

### Spreekuur (seeing patients)

Completely **optional**. Nobody comes until a colleague opens the doors, and nothing else in the mod needs it: no rank, item, room or
hospital tier. Only players inside the hospital get its messages. The owner can switch it off in the hospital settings, the server
with `spreekuurEnabled`.

**Opening:** at the Reception Desk, hospital menu (U), **🤒 Spreekuur** tab, **Open the doors**. You need rank Stagiair, a working Waiting
Room and daylight. It ends at dusk, when a Rampenplan starts, when everyone is seen, or when you press **Close the doors** (whoever wasn't
treated can come back the same day). Patients walk in from outside and open the doors of the hospital they visit themselves:
entrance, SPOED, Hospital and normal doors. Nobody else gets that favour. Can't get in for 30 seconds? They take the lift.

**A patient has 5 patience**, the hearts under their name. Right-click them for their file. Each of the three questions costs 1, listening with a Stethoscope 1, a test in
the Lab, Radiology Dept. or PAAZ 2 (1 if that room is level II; at level III it also crosses out a wrong diagnosis). Waiting on a
seat costs 1 every 3 minutes, but only while a colleague is in the hospital. At zero they leave.
Then pick one of the diagnoses: one try, and you need its treatment with you (advice is free, an operation needs a working
Operating Room). The first colleague to treat a patient gets the money.

| Patient | Pay | Career XP |
|---|---|---|
| Simple | €10 | 8 |
| Needs one test | €20 | 15 |
| Rare (two tests) | €40 | 25 |

The ereloonsupplement comes on top, and the €100 trade-in limit doesn't count here. A wrong diagnosis pays nothing, gets a one-star review, and
**1 in 4** gets so angry that they attack (60 health in a Praktijk to 200 in a UZ, drops 1 to 3 klevertjes, gives up after 3 minutes;
never in Peaceful). A Praktijk gets 3 patients per in-game day, then 4, 5, 6 and 7 for a UZ. Only cases that your working rooms can solve come in.

**Emergency Department:** about half of the patients who need a test are urgent. They lie down on a free bed within 8 blocks of its room block
(2, 3 or 4 patients at level I, II, III) and lose 1 patience every 45 seconds. Right-click them or the bed. No bed free? Then they wait on a seat like everybody else.

**Ward:** half of the rare patients stay the night after the right treatment, if a bed near the Nurses' Station is free. You get your normal
pay at once. The next in-game day you can do a round: read what they say and give them a Baxter, a Dafalgan, a coffee or five minutes of your time.
Right pays **€30 and 20 XP** (plus supplement). One try. Without a round they go home a day later, and nothing bad happens. A bed near two room blocks belongs
to the closest one.

**Your own patients:** put `.json` files in `config/hospimc_patients/` on the server (or on your computer in singleplayer). `_example.json` in that folder explains the format.
Files whose name starts with `_` are ignored. `/reload` reads them again; a file with a mistake is skipped, and the server log says what's wrong.

### Hospital settings

The **⚙ Settings** tab of the hospital menu (U). Everyone who works there can read it, only the Hoofdgeneesheer can change
it, from anywhere. When a switch changes, everyone in the hospital who is online gets a message.

| Setting | Default | What it does |
|---|---|---|
| **Hitting colleagues** | not allowed | whether hits, arrows and other normal damage hurt colleagues. Weapon abilities and thrown mod items never do. `pvpEnabled: false` in the config still wins |
| **Archiefkast** | everyone | or only managers and the Hoofdgeneesheer: an Arts can then neither open nor break it. The desk storage stays open to everyone |
| **Taking calls** | everyone | or only managers and the Hoofdgeneesheer. An Arts can still come along |
| **Intruder alert** | off | tells everyone who works there when an outsider (another hospital's player, or one without a hospital) walks in, at most once a minute per visitor. A working Radiology Dept. warns you anyway |
| **Visitor effects** | slow and weaken | whether a level II Waiting Room gives visitors Slowness, and a level III Radiology Dept. Slowness and Weakness. The Radiology glow and the warning always stay |
| **Spreekuur** | when they like | or never: no patients, and no Spreekuur tab (see Spreekuur) |
| **Staff noises** | humming | or quiet: the department NPCs and the receptionist make no villager noises any more. They still talk in text; patients, guards and monsters keep their sounds |
| **Visiting hours** | off | guards leave outsiders alone, unless they get violent |
| **Welcome message** | none | your own text (up to 50 characters) that visitors get in chat when they walk in |
| **Receptionist** | their own name | your own name (up to 32 characters) and one of seven looks: The Classic, The Patrick, Almost Retired, The Jobstudent, The Night Shift, Back from Tenerife or Christmas Party. Both stay when you move the desk |
Level III rooms and the top hospital tiers still need a high enough rank in the house.

**Name it:** rename the desk in an anvil before placing it (free). To rename later, the owner clicks **✏ Rename** in the
hospital menu at the desk: an anvil screen opens to type the new name; clicking the
result pays **€150** from their wallet. The tier is
always the prefix: "Kliniek Sint-Jan" becomes "UZ Sint-Jan" when you upgrade.

**Right-click the desk** (everyone who works there) for the hospital menu. **📦 Storage** opens its 36 slots of **shared
storage**, which every member sees and which pays the items for every upgrade. It only takes **hospital-upgrade items**
(whatever a tier, room, room level or the vaccine brew costs, plus room blocks). Deliveries such as coffee, supply crates and
call loot land there too, but you can't put other stuff back. For everything else, build an **Archiefkast**.

The 5-minute deliveries of the Pharmacy and the Cafeteria stop once the storage holds **64** Bandages, Pill Strips or Coffees
(each counted apart) or **16** Adrenaline Shots, and go on when you take some out. They never drop on the desk when the storage
is full. Room blocks, supply crates and call loot always arrive.

### Archiefkast (Centraal Archief)

Big shared storage for the hospital: **180 slots** in 4 drawers of 45 (more than three double chests).
Recipe: Iron Ingot, Chest, Iron / Chest, Patient File, Chest / Iron, Chest, Iron. Place it inside your hospital; it is
bound to that hospital and only members (and operators, per the config) can open or break it. The bottom row flips
between the drawers ("1987–1994" up to "Nog in te scannen"), and the hopper button merges and sorts everything by
type: weapons, armor and other gear, tools, medication, food, loot, study and key items, ores and metals, then blocks.
Within a type it goes from Common to Legendary.
Shift-clicking fills the other drawers once the open one is full. Breaking it packs all contents into the item,
shulker-box style, so you can move it. Archives don't go inside archives, shulker boxes or bundles.

### Hospital tiers

| Tier | Cost (euros from the kas, then the clicker + items from storage) | Needs a member of | Base size | Unlocks |
|---|---|---|---|---|
| Praktijk | — | — | 25×25 | Pharmacy, Waiting Room |
| Kliniek | €1.000, 12 ECTS, 4 Patient Files | — | 37×37 | Cafeteria, Lab, Emergency Department, Facturation department, PAAZ, Lecture Hall; level II of Praktijk rooms |
| Regionaal Ziekenhuis | €4.000, 24 ECTS, 8 Textbooks, 8 Patient Files | — | 49×49 | ICU, Operating Room, Radiology Dept., Pathology; 2 calls at the same time, 4 new ones a day |
| Ziekenhuisnetwerk | €12.000, 32 ECTS, 12 Textbooks, 16 Patient Files, 4 Circuit Boards | rank tier 7 (Diensthoofd / Kringvoorzitter) | 57×57 | Helipad, +5% study XP; 3 calls at the same time, 5 new ones a day |
| UZ | €30.000, 1 RIZIV Number, 24 Patient Files, 48 ECTS, 16 Textbooks | rank tier 8 (Professor) | 65×65 | +10% study XP for all members, 4 calls at the same time, 6 new ones a day; the top tier |

"Needs a member of" means the one who clicks, an online member or the owner. Only the tier counts, never a class.

**Hospital kas** (Kas tab of the hospital menu, or `/medbro hospital pay <euros>`): everyone who works here can pay in, from
anywhere. Tiers, rooms, room levels and guards are paid from the kas first and from the buyer's own wallet for the rest. Nobody can take
euros out. The kas belongs to the hospital: it stays when someone leaves and when the hospital changes hands. Renaming,
shops and courses are still paid from your own wallet.

**Tier rules:** you can only upgrade once **every room of your current tier is built and working** (the Ward doesn't count: it's optional). From the
Regionaal Ziekenhuis on, rooms of earlier tiers must also be at **level II** (Regionaal: the Praktijk rooms;
Ziekenhuisnetwerk: Praktijk and Kliniek rooms; UZ: everything up to Regionaal, and the Praktijk rooms at **level III**).

### Room levels

Every room goes **I → II → III**. Click a working room in the hospital menu at the Reception Desk to expand it.
The **euros** come from the hospital kas, then from the wallet of the one who clicks; the items (the room's build cost ×2 for II, ×3 for III) come from the desk storage.

* **Level I**: what the room does when you build it. Costs €150 × (room tier + 1) plus the items.
* **Level II**: the department doctor moves in, the effect gets stronger. €400 × (room tier + 1); the hospital
  must be one tier above the room's own tier.
* **Level III**: the signature feature. €1.000 × (room tier + 1); two tiers above the room (UZ at most), and it
  needs a **huisarts or specialist** (rank tier 5+) in the hospital.

| Room | II | III |
|---|---|---|
| Pharmacy | Apotheker: Regeneration II for members within 6 blocks; 4 Bandages + 2 Pill Strips every 5 min | + an Adrenaline shot |
| Waiting Room | +8 radius; intruders get Slowness I ("take a number"; the owner can turn that off in the hospital settings) | +12 radius |
| Cafeteria | 6 coffees | 8 coffees (hot ones) |
| Lab | +50% study XP, Klinisch bioloog, lab results on extraction | +70% study XP, double lab results |
| ICU | ICU respawn buffs last twice as long | Regeneration III, Absorption IV, Resistance II and full health |
| Emergency Department | Spoedarts: calls with modifiers, and Oranje; Regeneration I for your member with wachtdienst | Rood and Code Zwart calls |
| Operating Room | Regeneration II + Resistance in the base | Regeneration III |
| Facturation department | Boekhouder behind the counter; 12 purchases per day | 16 purchases per day |
| Radiology Dept. | Radiologisch technoloog: mini-boss reveal, call mobs glow | intruders also get Slowness and Weakness (the owner can turn that off in the hospital settings) |
| Lecture Hall | Bijscholing: enchant mod gear (damage, Protection and more), up to level II | every Bijscholing at full level, plus Mending and Looting |
| Helipad | 2 Supply Crates a day (each 10% Rare) | + an Adrenaline shot for whoever clocks in, and a free helicopter ride to a call once a day |
| Pathology | Anatoom-patholoog: autopsy recovers half | the autopsy recovers everything |
| PAAZ | Psychiater: a €50 session gives a random diagnosis (small buff, 10 min) | Second opinion: choose your diagnosis |
| Ward | 3 beds for Spreekuur patients who stay | 4 beds |

A raider who kills the owner in their base knocks one room down a level (a level I room is lost).

### Upgrades and room blocks

Buying an upgrade puts its **room block** in the desk storage. Place it inside your base: the upgrade
only works while the blocks it needs are within 8 blocks of it. Right-click a room block to see what's
missing ("✔ 1× brewing stand (1 found)"); it re-checks every 5 seconds and tells members when a room
starts or stops working. Lost the room block? Click the upgrade in the desk for a new one.

| Upgrade | After | Tier | Item cost (+ euros) | Room block | Needs nearby | Level I perk |
|---|---|---|---|---|---|---|
| Pharmacy | — | Praktijk | 8 Bandages, 8 Pill Strips | Medicine Cabinet | 1 Medicine Fridge | every 5 min: 2 Bandages + 1 Pill Strip into the storage |
| Waiting Room | — | Praktijk | 8 Blood Samples, 2 ECTS | Ticket Machine | 4 stairs or Waiting Room Benches (seats), 1 flower pot | +4 blocks of base radius |
| Cafeteria | Pharmacy | Kliniek | 16 Cocoa Beans, 4 ECTS | Coffee Machine | 1 smoker, 2 stairs | every 5 min: 2 Coffees into the storage |
| Lab | Pharmacy | Kliniek | 12 Blood Samples, 4 Textbooks | Lab Bench | 1 brewing stand, 1 cauldron | +25% study XP; vaccine brewing |
| ICU | Pharmacy | Regionaal | 4 Adrenaline, 10 Blood Samples, 2 Patient Files, 1 Circuit Board | ICU Monitor | 2 beds, 1 IV drip | respawn at a bed in your base with Regeneration II, Absorption II and Resistance |
| Emergency Department | Pharmacy | Kliniek | 6 Bandages, 4 Adrenaline, 2 Patient Files | ER Trauma Bay | 1 bed, 1 IV drip, 1 Spoedbord | when a member has wachtdienst: +50% XP per kill (15) (Spoedarts at level II) |
| Operating Room | Lab | Regionaal | 10 ECTS, 4 Adrenaline, 2 Surgical Kits | Operating Table | 1 IV drip, 2 lamps (TL Lamps, Surgical Lamps that are on, lanterns or sea lanterns) | regeneration II instead of I in your base |
| Facturation department | Pharmacy | Kliniek | 6 ECTS, 2 Patient Files, 4 Gold Ingots | Billing Counter | 1 Archiefkast, 1 cartography table | billing counter: hand in klevertjes and ores for euros, buy XP items, iron, gold and diamonds with euros (see Shops) |
| Radiology Dept. | Lab | Regionaal | 2 Circuit Boards, 6 Textbooks, 3 Patient Files | MRI Scanner | 3 iron blocks, 1 redstone lamp | intruders in your base glow and every member gets a warning |
| Lecture Hall | Waiting Room | Kliniek | 4 Textbooks, 6 ECTS, 2 Patient Files | Lecture Podium | 8 stairs, 1 Blackboard | +10% study XP; enchanting from level II |
| Helipad | Emergency Department | Ziekenhuisnetwerk | 8 Adrenaline, 8 Sterile Steel, 2 Circuit Boards, 6 Patient Files | Helipad Beacon | 8 smooth stone slabs | once per in-game day, when the first member clocks in, a Supply Crate lands in the desk storage |
| Pathology (Morgue) | Lab | Regionaal | 4 Patient Files, 4 Textbooks, 4 Bone Blocks | Autopsy Table | 2 bone blocks, 1 soul lantern | an intern does the autopsy: recovers a quarter of the call loot of members who die on a call |
| PAAZ | Waiting Room | Kliniek | 8 Pill Strips, 2 Patient Files, 16 Paper | Therapy Couch | 2 bookshelves, 1 stairs, 1 flower pot | lie down on the couch for 5 seconds to clear your burnout |
| Ward (optional) | Pharmacy | Regionaal | 8 Bandages, 2 Patient Files, 4 Coffees | Nurses' Station | 2 beds, 1 IV drip | some rare Spreekuur patients stay the night (2 beds), and your round the next day pays extra |

Room blocks, the Reception Desk, the Study Desk and the Archiefkast have a front: it faces you when you place them. Wherever a
room needs stairs, a craftable **Waiting Room Bench** counts too. The **Ticket Machine** opens the room's menu for staff and gives
visitors a number; staff take one from the menu or with sneak + right-click (empty hand). The **Operating Table**, **ER Trauma Bay**, **Autopsy Table**
and **Therapy Couch** are two blocks long, like a bed: the foot end is on your side.

The **MRI Scanner** is 2 blocks wide, 3 deep and 2 high, the **Lab Bench** and the **ICU Monitor** are 2 wide and 2 high. The block you click becomes
the front left corner (or the front right one, if there is no room to the right). Machines placed before 2.2.0 are one block each: they stay that size and
keep working. Break one and place it again for the full size, once there is room for it.

**The PAAZ** (Psychiatrische Afdeling van een Algemeen Ziekenhuis) treats doctors. Right-click the couch or the
Psychiater for its menu. The diagnoses, one at a time: *Werkverslaving* (Haste I), *Vluchtgedrag* (Speed I),
*Chronisch slaaptekort* (Night Vision), *Olifantenhuid* (Absorption I: 2 extra hearts until they're gone) and
*Hoogmoedswaanzin* (Jump Boost I).

**Bijscholing** (Lecture Hall II and III). Right-click the Lecture Podium, click a piece of mod gear (worn, held or in your
inventory), then a course. Each click adds one enchantment level, paid with euros and Minecraft XP levels (the green bar, not your career XP).

| Course | For | Lecture Hall II / III | Price per level (× the new level) |
|---|---|---|---|
| Evidence-Based Damage: +10% damage per level (hits, beams, throws) | weapons | II / V | €200 + 5 levels |
| Sweeping Rounds: a fully charged hit also gives enemies next to your target 10% of it per level | melee weapons | II / III | €300 + 5 levels |
| Protection: 4% less damage per level, per piece | armor | II / III | €200 + 5 levels |
| Unbreaking | gear that can break | II / III | €150 + 5 levels |
| Mending | gear that can break | — / I | €1.500 + 30 levels |
| Respiration | helmets | II / III | €150 + 5 levels |
| Aqua Affinity | helmets | I / I | €200 + 5 levels |
| Feather Falling | boots | II / IV | €150 + 5 levels |
| Depth Strider | boots | II / III | €150 + 5 levels |
| Looting | weapons | — / III | €400 + 10 levels |

This is the only way to enchant mod gear: enchanting tables, books on an anvil and `/enchant` refuse it. Sharpness
(a fixed bonus, which favours fast weapons), Protection IV, Fire Aspect, Knockback and Thorns don't exist here, to keep the classes balanced. Legendary gear never breaks,
so it has no use for Unbreaking or Mending.

**Sweeping Rounds** is Sweeping Edge at less than half strength: 10/20/30% instead of vanilla's 50/67/75%, because these weapons hit much
harder than a sword. It works like a sword's sweep: a fully charged hit while standing or walking, no sprint hit or jump crit, and only
enemies within 3 blocks of you and 1 block of your target. They take damage only, no bleeding, sedation or other
effects, and it leaves villagers, staff, pets and farm animals alone. Radioloog weapons can't learn it (their beams already go through
everyone), nor can the spear. Vanilla gear enchants as usual.

### Euros, klevertjes and the ereloonsupplement

XP is progress only: you bank it at the Study Desk and it is never spent. **Euros (€)** are what you spend. Your
wallet is a bank account: it is kept on death and shown in the HUD and in `/medbro`.

You earn euros like a hunter brings loot back to the guild: by carrying it home and handing it in at your
hospital. **Klevertjes** go to the **receptionist**, in every hospital from the first Praktijk on: right-click them with
klevertjes in your hand and they take all the ones you carry (with anything else in your hand you get the hospital menu).
Ores, old weapons, armor and the rest go to the **Facturation department**, which takes klevertjes too, for the same price. Zombies (escaped patients) drop **Mutualiteit klevertjes** (50% chance, 1–2,
when a player kills them). Like everything you carry, klevertjes are lost when you die, so they are only worth
something once you get them back to base.

**Ereloonsupplement**: huisartsen get **+15%** and specialists **+25%** on top of every
trade-in. Everyone else is "geconventioneerd" and gets the official tariff.

Admins: `/medbro admin addeuros <player> <amount>`.

### Medication (no more potions)

The mod replaces vanilla potions with **medication**. It works exactly like potions (same effects), but every
item is a pill box, infusion or puffer with a joke on the label. With `disableVanillaPotions` on (the default, in
`config/hospimc.json`):

- **Brewing stands are closed** ("Brewing without a pharmacist's licence? The FAGG says no."). Buy medication at the Pharmacy.
- **Potions in loot** (chests, mob drops, fishing) come out as medication.
- **Any potion you get another way** (creative, villagers) is relabelled as medication when you try to use it.
- **Monsters sometimes drop healing medication**: any hostile mob killed by a player has a 4% chance of a Dafalgan Forte and a 2% chance of a Baxter NaCl 0,9% (a bandage is 12%).
- **Witches throw medication** (Xanax, Statines, Lavement, Vervallen Dafalgan) instead of splash potions.
- Water bottles stay water bottles.

| Medication | Effect | How |
|---|---|---|
| Dafalgan Forte | Regeneration I, 45 s | swallow |
| Baxter NaCl 0,9% | Instant Health II | drink |
| Rilatine | Speed II, 3 min | swallow |
| Testosterongel | Strength I, 3 min | swallow |
| Imodium | Fire Resistance, 3 min | swallow |
| Ventolin-puffer | Water Breathing, 3 min | puff |
| Oogdruppels | Night Vision, 3 min | drip |
| Placebo | Invisibility, 3 min ("Werkt niet. Maar je ziet het ook niet.") | swallow |
| Cafeïnetabletten | Jump Boost II, 3 min | swallow |
| Valium | Slow Falling, 90 s | swallow |
| Xanax | Slowness II, 30 s | throw |
| Statines | Weakness, 60 s | throw |
| Lavement | Instant Damage | throw |
| Vervallen Dafalgan | Poison, 30 s (witches only, never sold) | throw |
| Grootmoeders Huismiddeltje / Volle Bedpan | whatever the potion was | converted potions with no match |

Operators can allow potions again in the admin menu: Settings, World, **Potions** (off by default). It works right away, for everyone on the
server. In the file that is `disableVanillaPotions: false`. Medication keeps working either way.

### Shops

Right-click the room block and click an offer. Purchases are paid from your euro wallet.

**Pharmacy (Medicine Cabinet)**: consumables and medication, no limit. They have no XP value.

| You get | Price |
|---|---|
| 2 Hospital Coffee | €3 |
| 8 Hospital Badges | €6 |
| 4 Surgical Scissors | €16 |
| 2 Dafalgan Forte | €8 |
| 1 Baxter NaCl 0,9% | €12 |
| 1 Rilatine | €10 |
| 1 Testosterongel | €14 |
| 1 Imodium | €10 |
| 1 Ventolin-puffer | €8 |
| 1 Oogdruppels | €6 |
| 1 Placebo | €15 |
| 1 Cafeïnetabletten | €8 |
| 1 Valium | €8 |
| 2 Xanax | €12 |
| 2 Statines | €12 |
| 1 Lavement | €15 |

**Facturation department (Billing Counter)**, second row: **Terugbetaling** (trade-in). Click hands in
one batch, shift-click hands in everything you carry. The ereloonsupplement is added on top. Klevertjes have no limit
(and your receptionist takes them too, without this room); ores,
emeralds, rotten flesh, old weapons, armor, trinkets and medication together pay at most **€100 per player per in-game day** (before the supplement), so farms and
villagers can't out-earn calls.

| You hand in | You get |
|---|---|
| 1 Mutualiteit Klevertje | €3 |
| 16 Rotten Flesh | €2 |
| 1 Iron Ingot | €3 |
| 1 Gold Ingot | €10 |
| 1 Emerald | €15 |
| 1 Diamond | €30 |
| 1 Boron & Boulpaep (used) | €1 |
| 1 Common weapon, armor piece, trinket or backpack (Eastpak) | €1 |
| 1 Uncommon weapon, armor piece or trinket | €5 (€2: Surgical pieces, Name Badge, Festival Wellies) |
| 1 Rare weapon, armor piece, trinket or backpack (Orgaankoelbox) | €20 (€12: Halskraag, Loopgips) |
| 1 Epic weapon, armor piece, trinket or backpack (MUG-rugzak) | €50 (€25: Slaapmasker, Pyjamabroek, Antislipsokken) |
| 1 Baxter NaCl 0,9%, Testosterongel, Placebo or Lavement | €3 |
| 1 Rilatine, Imodium, Ventolin-puffer, Cafeïnetabletten or Valium | €2 |
| 1 of any other medication | €1 |

**Second-hand goods** (last button of that row): click an old weapon, a piece of the mod's own armor, a trinket, a backpack or medication in your inventory to choose
it, then click the button to sell it. Of a stack of medication a click sells one, and a shift-click the whole stack. A damaged
weapon or armor piece pays less, down to half. Armor you are wearing can't be clicked, so take it off first, and a backpack must be empty. Legendary
gear can't be sold, and neither can vanilla armor. Apart from the Common ones, a weapon pays less than its materials cost, so
crafting to sell makes no profit; armor made of little more than wool, leather, some iron or a single diamond pays about half for the same reason. Medication pays about a quarter of its Pharmacy
price, so buying to sell only makes the pharmacist happy.

**Facturation department**, third row: XP items and loot-only items, **8 purchases per in-game day per hospital**.
Prices follow the trade-in rate (1 gold = €10, 1 diamond = €30), so with the limit a hospital can buy at most a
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

**Facturation department**, bottom row: **metals**, for when you don't feel like mining. Click buys one, shift-click buys
as many as your wallet and today's limit allow. The limit is per player per in-game day, at every room level, and these don't
use up the hospital's purchases. They cost at least twice what a trade-in pays, so buying to sell back loses money, even with
the ereloonsupplement.

| Metal | Price each | Per player per day |
|---|---|---|
| Iron Ingot | €6 | 16 |
| Gold Ingot | €20 | 8 |
| Diamond | €100 | 2 |

**IV drip:** a two-block-tall drip stand (it needs a free block above it; break either half to pick it up). Everyone within 3 blocks of it gets Regeneration I, friend
or foe. Recipe: Iron – Glass Bottle – Iron / Iron Bars in the middle / Iron – Pill Strip – Iron.

**Doors:** place two leaves side by side for a double door; both halves work together.

| Door | Recipe (makes 2) | How it opens |
|---|---|---|
| **Hospital Entrance Door** | Iron–Redstone–Iron / 3 Glass Panes / 3 Glass Panes | glass doors that slide into the wall when you walk up, and close behind you |
| **SPOED Door** | 2 Hospital Doors + Red Dye | right-click, or step on a pressure plate next to it (staff only; levers and buttons do nothing); closes by itself after 3 seconds |
| **Hospital Door** | 2 Glass Panes / 2 Iron / 2 Iron | right-click, or step on a pressure plate next to it (staff only; levers and buttons do nothing); closes by itself after 3 seconds |

A door never closes on a player, villager or animal, but monsters in the doorway are pushed back outside (away from the
reception desk) and the door shuts. One right on your heels can still slip in with you.

Inside a hospital's border they only open for its staff (every role); outsiders get a message. Outside any hospital
everyone can use them. Redstone, wind charges and mobs never open them, and zombies can't break them. A visitor who is
already inside (under a roof, on the reception desk's side) can always leave through the entrance door.

### Floors

Cheap linoleum for the hospital itself. It does nothing special, except look sterile.

| Block | Recipe |
|---|---|
| **Linoleum** (White, Mint Green, Light Blue, Gray) | 8 Stone around White, Green, Light Blue or Gray Dye, makes 8. Dye it again the same way. Also as stairs and slabs |

### Furniture

| Block | Recipe | What it does |
|---|---|---|
| **Kleedkast** (locker) | Iron–Medical Fabric–Iron / Iron–Chest–Iron / Iron–Medical Fabric–Iron | right-click swaps your armor and both trinkets with the outfit inside |
| **Hospital Bed** | 3 Wool / 3 Iron Ingots / Iron Nugget, empty, Iron Nugget | sleep and respawn in it like any bed; counts as a bed for the ICU and the Emergency Department |
| **TL Lamp** | 3 Iron Ingots / Glass Pane, Redstone Torch, Glass Pane (makes 4) | hangs under a ceiling, light level 15, so no monsters spawn around it; lamps in a row form one long strip; counts as a lantern for the Operating Room |
| **RMA-vat** (trash bin) | Yellow Dye / Iron Ingot, Chest, Iron Ingot / Iron Ingot | 27 slots for things you don't want any more; emptied at the next sunrise |
| **Iron Lung** | 3 Iron Ingots / Glass Pane, Hospital Bed, Piston / 3 Iron Ingots | two blocks long; right-click for one breath |
| **Ticket Machine** | Red Dye, Paper, Red Dye / Iron Ingot / Iron Ingot | the room block of the Waiting Room; right-click: take a number (staff of a hospital with a Waiting Room: sneak + right-click) |
| **Waiting Room Bench** | Wool / 3 Wool / Iron Ingot, empty, Iron Ingot (makes 4) | right-click: sit down; put a few side by side for a row. Counts as a seat for the Waiting Room, Cafeteria, Lecture Hall and PAAZ |
| **Number Display** | Iron Nugget, Glass Pane, Iron Nugget / 3 Redstone / Iron Nugget, Iron Ingot, Iron Nugget | hangs on a wall; right-click calls the next number, sneak + right-click starts over. A Ticket Machine within 16 blocks tells you whether it's your turn |
| **Hand Gel** | Iron Nugget / Iron Nugget, Glass Bottle, Iron Nugget / Iron Ingot | right-click: clean hands |
| **Bristol Stool Chart** | 8 Paper around Cocoa Beans | hangs on a wall; right-click for the next type, 1 to 7 |
| **Blackboard** | 5 planks and Bone Meal around 3 Green Terracotta (planks on top, planks and Bone Meal below) | hangs on a wall; right-click for the next drawing: 4 of them, and an empty board. Boards next to or above each other, facing the same way, join into one big board; the Lecture Hall needs one |
| **Course Notes** | 2 Books + 2 Paper, crosswise | right-click: study, briefly |
| **Morgue Drawer**, **Waiting Patient** | no recipe: take them home from the Jessa Ziekenhuis bouwwerf | the drawer stores 9 stacks (sneak + right-click leaves it open or shuts it), the patient waits |
| **Doorbells** | 8 Stone Buttons around a Copper Ingot | eight buttons; everybody of the hospital sees which one was rung |
| **Bak Bier** | 3 Glass Bottles / Planks, Red Dye, Planks / 3 Planks | empty, like the student |
| **Pizza Boxes** | 3 Paper / Wheat, Beetroot, Wheat / 3 Paper | one slice left. Nobody dares |
| **Armchair** | Red Wool / 3 Red Wool / Stick, empty, Stick | sit in it |
| **Rollator** | Iron Nugget, empty, Iron Nugget / Iron Nugget, Leather, Iron Nugget / Iron Ingot, empty, Iron Ingot | zero to walking pace in twelve seconds |
| **Wheelchair** | Iron Ingot / Iron Ingot, Blue Wool, Iron Ingot / Iron Nugget, empty, Iron Nugget | sit in it; the brakes are on |
| **Bingo Drum** | 3 Iron Bars / Iron Bars, Paper, Iron Bars / Stick, empty, Stick | right-click draws a number for everybody within 24 blocks, sneak + right-click starts a new game |
| **Vending Machine** | Iron, Glass Pane, Iron / Iron, Glass Pane, Redstone / Iron, Glass Pane, Iron | takes €1. Now and then you get a coffee for it |
| **Magazine Table** | 3 Paper / 3 Planks / Stick, empty, Stick | right-click: a headline from 2009 |
| **Privacy Curtain** | 3 Iron Nuggets / 3 Wool / 3 Wool (makes 3) | two blocks tall; curtains side by side open and close together. Everybody can walk through, and hears everything |
| **Lightbox** | Iron Nugget, Glass Pane, Iron Nugget / Iron Nugget, TL Lamp, Iron Nugget / Iron Nugget, Glass Pane, Iron Nugget | hangs on a wall; right-click hangs up another X-ray and it glows, sneak + right-click turns it off. Some patients swallow keys |
| **Microscope** | Glass Pane, Iron Nugget / Iron Ingot in the middle / 3 Iron Ingots | right-click: a finding |
| **Medicine Fridge** | Iron Ingot, Copper Ingot, Iron Ingot / Glass Pane, Chest, Glass Pane / 3 Iron Ingots | the Pharmacy needs one. 54 slots, only for medication, bandages, pill strips and adrenaline; sneak + right-click leaves the door open or shuts it |
| **Microwave** | 3 Iron Ingots / Glass Pane, Furnace, Redstone / 3 Iron Ingots | right-click with food: heats or cooks one in 10 seconds, no fuel. Everybody nearby smells the fish |
| **Skeleton on a Stand** | Bone Block / 3 Bones / Bone, Iron Ingot, Bone | two blocks tall; right-click with a hat or helmet and he wears it. Rattles when you walk by, unless you sneak |
| **Organ Scale** | Iron Ingot / Iron Nugget, Redstone, Iron Nugget / Iron Ingot, Bowl, Iron Ingot | right-click with anything: its weight in grams of liver |
| **Inkblot Painting** | Stick, Paper, Stick / Paper, Ink Sac, Paper / Stick, Paper, Stick | hangs on a wall; right-click: what you really see, sneak + right-click: the next one of 4 |
| **Hospital Clock** | Clock with 4 Iron Nuggets around it | hangs on a wall and shows the real time in the game; right-click reads it to you |
| **TV** | 3 Iron Ingots / 3 Glass Panes / Iron Nugget, Redstone, Iron Nugget | 2 wide, hangs on a wall; right-click for the next of 5 channels, sneak + right-click turns it off |
| **CT Scanner** | 3 Iron Ingots / Redstone, Hospital Bed, Redstone / 3 Iron Ingots | 2 wide, 3 deep, 2 high; right-click: hold your breath for 3 seconds and get a finding |
| **Computer** | Iron Nugget, Glass Pane, Iron Nugget / Iron Nugget, Redstone, Iron Nugget / Iron Ingot | fits on the Office Desk; right-click turns it on or off. It is updating |
| **Office Desk** | 3 planks / Iron Nugget, empty, planks / Iron Nugget, empty, planks | 2 wide; other things can stand on it |
| **Rolling Chair** | Wool / 3 Wool / Iron Nugget, Iron Ingot, Iron Nugget | right-click: sit down; sneak + right-click: give it a push. It rolls up to 5 blocks, until something is in the way, and never out of the hospital |
| **Ventilator** | Iron Ingot, Glass Pane, Iron Ingot / Redstone, Leather, Redstone / Iron Ingot, Piston, Iron Ingot | 2 high; breathes along on its screen; right-click turns it on or off |
| **Surgical Lamp** | Iron Ingot / Iron Nugget, Redstone, Iron Nugget / Glass Pane, TL Lamp, Glass Pane | hangs under a ceiling, light level 15; right-click turns it on or off. While it is on, it counts as a lamp for the Operating Room |
| **Crash Trolley** | Iron Nugget, Redstone, Iron Nugget / Red Dye, Chest, Red Dye / Iron Nugget, empty, Iron Nugget | 18 slots for anything; opening it shouts "CLEAR!" to everybody within 8 blocks. Not the Crash Cart, which is a weapon |
| **Lead Apron Rack** | 3 Iron Ingots / 3 Wool / Iron Nugget, empty, Iron Nugget | 2 high; ten kilos per apron |
| **Centrifuge** | Iron Nugget, Glass Pane, Iron Nugget / Iron Ingot, Redstone, Iron Ingot / Iron Ingot, Minecart, Iron Ingot | right-click: spins for 5 seconds. One time in four nobody balanced the tubes |
| **Pill Cart** | 3 Iron Nuggets / Green Dye, Chest, Green Dye / Iron Nugget, empty, Iron Nugget | 27 slots, for the same things as the Medicine Fridge; the cups on top show whether there is anything in it |
| **Tray Rack** | Iron Nugget, Bowl, Iron Nugget / Iron Nugget, planks, Iron Nugget / Iron Nugget, Bowl, Iron Nugget | 2 high; right-click: today's menu, another one every day. It is fish |
| **Printer** | Iron Ingot, Paper, Iron Ingot / Iron Ingot, Redstone, Iron Ingot / 3 Paper | right-click: a paper jam |
| **Aquarium** | 3 Glass Panes / Glass Pane, Tropical Fish, Glass Pane / 3 planks | 2 wide, 2 high; one fish, light level 9 |
| **Sink** | Iron Nugget / Iron Ingot, Bucket, Iron Ingot / Iron Ingot | right-click: wash your hands |
| **Plastic Plant** | 3 Green Dye / Stick / Flower Pot | 2 high; right-click: water it anyway |

A Kleedkast is yours while your clothes are in it (the little sign turns red); nobody else can open it. Take everything out and
it's free for anyone. Your backpack, off hand and pockets stay with you, and a piece with Curse of Binding stays on. Breaking the locker drops the
clothes on the floor. Villagers don't claim Hospital Beds.

Whatever you put in an RMA-vat (risicohoudend medisch afval) is gone for good at the next sunrise, also when nobody is near. Until then
you can take it back out, and the clock in its screen says how long you have. A glove hangs over the edge while there is something
inside. It refuses Legendary items, the packed Reception Desk, and backpacks, shulker boxes and bundles that aren't empty.
Breaking the bin drops the waste on the floor.

### Hospital Signs

One sign for all 14 special rooms (Pharmacy, Waiting Room, Emergency Department and so on). Recipe: Paper – Blue Dye –
Paper / 3 Iron, makes 4. Hang it from the ceiling (two blocks wide, printed on both sides; one block where there is no space) or on a wall
(one block). Pick the room and an arrow to the left or right in the menu that opens; right-click the sign to change it. A new sign
starts with the closest room block within 8 blocks. The signs glow a little, so you can read them in the dark.

### Raids

If an enemy kills you inside your own base, they wreck one random upgrade (plus anything built
on top of it) and half its materials drop for them.

## Armor

The armor follows the career. The five class sets are locked, each to its own class, and the Overuren set needs tier 4; if someone else puts a
piece on, it pops back into their inventory.

| Career stage | Pieces | Level | Recipe | Set bonus |
|---|---|---|---|---|
| Aspirant | Hoodie (chest), Jeans (legs) | leather | Gray Wool chestplate shape; Blue Wool leggings shape | — |
| Aspirant | Student Pass (carry it) | — | Paper + String + ECTS | Speed I while you carry it |
| Student | Scrub Cap, Top, Pants, Shoes | chainmail | Light Blue Wool in the usual armor shapes | XP items within 6 blocks fly to you |
| Stagiair / Co-assistent | Name Badge (head), White Coat (chest), Hospital Clogs (feet) | iron | Badge: String over Paper–Iron–Paper. Coat: see below. Clogs: White Wool over Iron Ingots | +10% study XP with all three |
| ASO / HAIO / ANIOS | Reinforced Coat (chest) | between iron and diamond | Iron–White Coat–Iron / Fabric–ECTS–Fabric / Fabric–Textbook–Fabric (Medical Fabric) | DECT clip: instruments recharge 25% faster |
| Tier 4 and up | Slaapmasker, Dienstfleece, Pyjamabroek, Antislipsokken (**Overuren set**, Epic) | just under diamond | Medical Fabric + Diamonds, Sterile Steel or a Patient File | +2 hearts, instruments recharge 25% faster (not on top of the Reinforced Coat) |
| Chirurg | Surgical Loupes, Surgeon's Gown, Trousers, OR Shoes | diamond | Diamonds + Surgical Kit | +6 hearts, Strength I + Haste II, 40% less knockback (80% with Orthopedie), every melee hit makes the target bleed. Cell saver: a charged hit on a monster that already bleeds gives you 1.5 hearts, at most once every 0.8 s. It never works on players |
| Internist | Consultant's Glasses, Suit & Short-Sleeved White Coat, Suit Trousers, Oxfords | diamond | Diamonds + Medical Fabric | +3 hearts, Resistance I; immune to poison, bleeding and infection; hard to knock back |
| Huisarts | Flat Cap, Cardigan, Corduroys, Walking Boots | diamond | Diamonds + Medical Textbooks | +8 hearts, Resistance I, Strength I, Speed II, Jump Boost, no fall damage, +3 damage from behind |
| Anesthesist | Anesthesia Bouffant Cap, Scrub Top, Scrub Trousers, Comfy Crocs | diamond | Diamonds + Pill Strips | +4 hearts, Resistance I; immune to slowness and weakness |
| Radioloog | Lead Glasses, Lead Apron, Lead Skirt, Darkroom Slippers | diamond | Diamonds + Iron Blocks | +6 hearts, Resistance I, Night Vision, Speed I, X-ray beams +1 damage |
| Anyone | Surgical Cap, Gown, Drapes, Clogs | about iron | Cyan Wool (+ Bandage / Pill Strip / Leather) | — |

**Armor tiers:** Hoodie, Jeans, Scrubs and Patient Gown are Common; the White Coat set and the Surgical pieces Uncommon; the Reinforced Coat
Rare; the Overuren set Epic; and the five specialist and huisarts sets **Legendary**, so they never break.

### Odd pieces (no set, anyone can wear them)

One small bonus each. A full class set is still better, but these fill the gaps until you have one.

| Piece | Tier | Slot | Armor | Bonus | How to get it |
|---|---|---|---|---|---|
| Neusmasker | ★ Common | head | 1 | none, it is worn under the nose | String–Paper–String |
| Festival First-Aid Wellies | ★★ Uncommon | feet | 2 | walk faster through water | Leather–Bandage–Leather / Mud–_–Mud |
| Steunkousen | ★★ Uncommon | legs | 4 | +5% movement speed | White Wool–String–White Wool / Bandage–_–Bandage twice |
| Halskraag | ★★★ Rare | head | 2 (+1 toughness) | 30% less knockback | 3 Medical Fabric / Iron–Sterile Steel–Iron |
| Wachtbroek | ★★★ Rare | legs | 5 (+1 toughness) | sneak twice as fast | 3 Medical Fabric / Iron–Sterile Steel–Iron / Medical Fabric–_–Medical Fabric |
| Loopgips | ★★★ Rare | feet | 2 (+1 toughness) | step up full blocks without jumping | Bandage–_–Bandage / Medical Fabric–Sterile Steel–Medical Fabric |
| Heupbeschermer | ★★★★ Epic | legs | 6 (+2 toughness) | half fall damage | loot only |
| Leftover Covid Suit | ★★★★ Epic | chest | 7 (+2 toughness) | immune to infection | loot only |

Call mini-bosses can drop any of them (25% on Groen up to 50% from Rood, better tiers on harder calls), and some supply crates hold one (8% of Common, 15% of Rare, 35% of Legendary ones).

* Each specialist set has its own look: the surgeon in a teal gown with loupes, head lamp, mask, blue gloves and a few blood stains; the internist in a navy pinstripe suit with a red tie, glasses and a stethoscope; the Huisarts in a tweed flat cap, mustard cardigan with elbow patches, corduroys and hiking boots with red laces.
* Each class wears only its own set: Chirurg the surgeon set, Internist the medicine consultant set, Huisarts the Huisarts set, Anesthesist the anesthesia set (ceil-blue scrubs, a loud purple bouffant cap, a mask and lime crocs) and Radioloog the lead apron set (with a radiation sign, lead glasses and fluffy darkroom slippers).
* Specialist recipes use the diamond armor shapes with the set's item in the middle (helmet `DXD/D D`,
  chest `D D/DXD/DDD`, legs `DDD/DXD/D D`, boots `D D/X X`).
* White Coat: 6 White Wool + 1 Medical Textbook (middle) + 1 ECTS Credit (bottom middle), chestplate shape.
  It is the key item for Co-assistent.

## Boron & Boulpaep 4th edition

A throwable copy of the infamous 1,300-page physiology textbook, and the rarest weapon you can find. It is
**Legendary** and **cannot be crafted or bought**: it only drops, always one at a time, from:

* call bosses that throw it (Professor Boulpaep and every Exam Week boss): 10% on Rood and Code Zwart,
  5% on Oranje, never on Groen or Geel;
* the best structure chests (1%), Legendary supply crates (2%) and Rare ones (0.5%);
* hostile mobs killed by a player (1 in 2000).

You need to own one to become Professor, but the promotion doesn't use it up. Right-click to throw it: 18 damage to
the enemy you hit, 9 to every other enemy within 3 blocks of them, and "information overload" (nausea 5s, Slowness II 2s,
Weakness 3s) for all of them, 8s cooldown. The book always does its full damage, also right after
another hit, and doesn't take anything off your next weapon hit. Nothing happens to colleagues, your and their tamed animals (horses too) and
your own hired staff, and the splash leaves villagers and walk-in patients alone. One big moment in a fight, but less damage over time than any Legendary class weapon, because any class
can throw it next to their own. The copies that call bosses throw do 8 damage and only hit their target. The book stays in your inventory when you throw it, so there is nothing to pick up
afterwards. A used copy sells for €1 at the billing counter.

## Weapon tiers

Every weapon and armor piece shows its tier at the top of its tooltip (armor tiers are under [Armor](#armor)):

| Tier | Weapons |
|---|---|
| ★ Common | Exam Pencil, Tongue Depressor, Reflex Hammer, Hospital Badge |
| ★★ Uncommon | Stethoscope, Syringe |
| ★★★ Rare | Suture Needle, Blood Pressure Cuff, DECT, Surgical Scissors, and one weapon per final class |
| ★★★★ Epic | Overdrachtslijst, Wondhaak and Fietspomp (tier 4), and three weapons per final class (see the tier 5 arsenal above) |
| ★★★★★ Legendary | the ultimates: Prescription Pen (Huisarts), Amputation Saw (Chirurg), Propofol Pump (Anesthesist), Transfusion Bag (Internist), MRI Magnet (Radioloog), Praktijk-PC (Huisarts), Da Vinci Arm (Chirurg), Crash Cart (Anesthesist), Fecal Transplant (Internist), Gamma Knife (Radioloog); and the Boron & Boulpaep, for everyone |

Legendary weapons and armor have a gold name.

**Descriptions** of weapons, throwables and armor all read the same, top to bottom: the tier, what it does (gold, one line per
effect), who it is *for* (gray), one joke in quotes, and the durability with its repair item. Damage is a plain number, healing is
in hearts, and the seconds behind a button are its cooldown: `Right-click (15s): ...`. A **charged hit** is a hit with a full
attack bar. For developers: `GearText` holds the rules.

**Drop lock**: the drop key (**Q**) needs two presses within 2 seconds for anything Legendary and for the Boron &
Boulpaep, in your hand or with the mouse over it in an inventory. The first press only warns you; holding the key doesn't
count as a second press. Dragging an item out of the inventory still drops it right away. Turn it off in Het Dossier
(**Y**) > **Settings** > **Gear**.

## Durability and repair

The rarer the gear, the longer it lasts. Only **Legendary** weapons and armor and the **Boron & Boulpaep** never break.

| Tier | Weapon | Armor (helmet / chest / legs / boots) |
|---|---|---|
| ★ Common | 250 | 165 / 240 / 225 / 195 |
| ★★ Uncommon | 500 | 275 / 400 / 375 / 325 |
| ★★★ Rare | 1000 | 440 / 640 / 600 / 520 |
| ★★★★ Epic | 2000 | 660 / 960 / 900 / 780 |
| ★★★★★ Legendary | never breaks | never breaks |

A weapon loses one point per hit and one per right-click ability. Everything that can break is repaired on an **anvil** for Minecraft
XP levels, a quarter per item, and its tooltip shows the durability and what to repair it with:

| Gear | Repair with |
|---|---|
| Common and Uncommon weapons | Iron Ingot |
| Rare and Epic weapons | Sterile Steel |
| Hoodie, Jeans, Patient Gown | White, Gray or Blue Wool |
| Scrubs | Light Blue Wool |
| Name Badge, White Coat, Hospital Clogs | White Wool |
| Surgical Cap, Gown, Drapes, Clogs | Cyan Wool |
| Reinforced Coat, Overuren set, Halskraag, Wachtbroek, Loopgips, Heupbeschermer, Leftover Covid Suit | Medical Fabric |
| Neusmasker, Festival First-Aid Wellies, Steunkousen | Bandage |

## Advancements

The mod has its own tab in the vanilla advancements screen (**L**). They give no rewards, only bragging rights: the
server is told in chat, except about the ones a whole hospital gets at the same moment (hospital tiers and room levels).
Hidden ones only show up once you have them. Rank, hospital and wallet are checked every two seconds, so joining a
hospital that is already a UZ counts. For a call you must have been in the zone; a mini-boss counts for every colleague
in the zone when it goes down. `/medbro admin reset` clears them.

Texts, icons and the tree are in `tools/advancements.py`; `world/Advancements.java` hands them out.

- **Med-bro Simulator**: Welcome to med school. Your social life has been discharged.

**Career**

- **Survived the Toelatingsexamen**: Become a Geneeskunde student
- **Stand There, Touch Nothing**: Become a Stagiair
- **The Coat Is the Salary**: Become a Co-assistent
- **48 Hours a Week (on Paper)**: Become an ASO, HAIO or ANIOS
- **Mama, I Made It**: Become a specialist or huisarts. She has already told the whole village *(goal)*
- **With My Experience...**: Become a Staflid or Praktijkhouder *(goal)*
- **This Meeting Could Have Been a Consult**: Become a Diensthoofd or Kringvoorzitter *(goal)*
- **Next Slide, Please**: Become a Professor *(challenge)*
- **Not My Department**: Pick a sub-specialty
- **Still Not Done Studying**: Start a Fellowship (a second sub-specialty)
- **Identity Crisis**: Retrain to another class. Your parents are "fine" with it
- **It's Only a Few Papers**: Start a PhD
- **Major Revisions**: Defeat Reviewer 2
- **Trust Me, I'm a Doctor**: Defend your PhD. The free sandwiches were the real reward *(goal)*
- **Tweede Zit**: Fail an exam. There goes your summer *(hidden)*

**Gear and habits**

- **Breakfast of Champions**: Drink a Hospital Coffee
- **Coffee Is Not a Personality**: Drink three coffees within 5 minutes and get the shakes *(hidden)*
- **1,300 Pages, 0 Read**: Own a Boron & Boulpaep *(goal)*
- **Applied Physiology**: Hit someone with the Boron & Boulpaep
- **Have You Tried Dafalgan?**: Cure a sick villager
- **Compensating for Something**: Own a Legendary class weapon *(goal)*
- **Dressed to Heal**: Wear the full Legendary armor set of your class *(goal)*
- **Ereloonsupplement Included**: Have €10.000 in your own wallet *(goal)*
- **Is There a Doctor in the House?**: Stumble upon an abandoned pharmacy, frituur, bath house or something worse
- **Lonely Planet: Belgian Healthcare**: Visit all ten small places. Zero stars, would not get sick here again *(challenge)*
- **Professional Disagreement**: Take down another doctor

**Hospital**

- **Your Badge Doesn't Work Yet**: Join a hospital, or open your own
- **We're Not Taking New Patients**: Open your own praktijk
- **For the Greater Good**: Put euros in the hospital kas. You will never see them again
- **Now With a Second Toilet**: Work in a Kliniek
- **Parking: €4 per Hour**: Work in a Regionaal Ziekenhuis
- **Nobody Knows Who's in Charge**: Work in a Ziekenhuisnetwerk *(goal)*
- **UZ or It Didn't Happen**: Work in a UZ *(challenge)*
- **Somebody Actually Works Here**: Work in a hospital with a level II room
- **Where the Budget Went**: Work in a hospital with a level III room *(goal)*
- **Only Came for the Sandwiches**: Follow a Bijscholing at the Lecture Podium
- **Never a Dull Day**: Bring all six kinds of surprise events to a good end *(challenge)*
- **Sleep Is for the Patients**: Survive a wachtdienst *(goal)*
- **The Doctor Will See You Now**: Find out what a patient of the Spreekuur really has
- **And How Are We Today?**: Do your round on the Ward and send somebody home happy
- **Please Take a Number**: Defend your hospital in a Rampenplan and get your budget signed *(goal)*

**Calls**

- **Wee-Woo**: Finish a call and get home alive
- **I Could Have Walked**: Ride along with the MUG or the helicopter
- **Delegating Is a Skill**: Take a hired helper on a call
- **HR Would Like a Word**: Lose a hired helper on the job *(hidden)*
- **See One, Do One, Faint One**: Help a fainted Stagiair back on their feet
- **Multidisciplinary Meeting**: Finish a call that at least three colleagues showed up for
- **Auscultating a Tree**: Reach Burnout III *(hidden)*
- **And How Does That Make You Feel?**: Clear your burnout on the PAAZ couch
- **This Is Fine**: Finish an Oranje call and get home alive
- **Not Covered by Insurance**: Finish a Rood call and get home alive *(goal)*
- **Code Zwart, Code Brown**: Finish a Code Zwart call and get home alive *(goal)*
- **Thank You for Your Patience**: Help number 743 in the Jessa Ziekenhuis bouwwerf and get home alive *(goal)*
- **Compliments to the Chef**: Close the kitchen of the MS Norovirus and get home alive *(goal)*
- **Form 36B, in Triplicate**: Get served at Loket 4 of De Mutualiteit and get home alive *(goal)*
- **Dude, Where's My Car?**: Leave the hospital car park without a valid ticket and get home alive *(goal)*
- **Guess Correction**: Pass the exam at the UHasselt and get home alive *(goal)*
- **The Grand Rounds**: Finish all five Code Zwart calls *(challenge)*

**Mini-bosses**

- **Discharged Against Medical Advice**: Help take down a mini-boss
- **I Am the Manager**: Help take down the Patient's Angry Mother
- **Chapter 37, Page 1,104**: Help take down Professor Boulpaep *(goal)*
- **Exit Interview**: Help take down all fifteen mini-bosses of the normal calls *(challenge)*
- **Ho Ho Hold Still**: Help take down De Kerstman over Christmas. He still won't take his statins *(hidden)*
- **Deposit Returned**: Take the deposits back from the Landlord of a Studentenkot
- **Full House**: Beat the Bingo Caller of Rusthuis Avondrood at their own game *(goal)*
- **Next, Please**: Get to the front of the queue in the Wachtzaal, in the End *(challenge)*

## Rank HUD

A bar at the top of your screen shows your class, XP, progress to the next exam, and "(ready!)"
once you have the XP. You also get a chat message the moment you have enough XP for the next tier, with what you
still need for the exam. `/medbro hud` turns the bar on or off.

## Buffs list and call tracker

Two more panels on your screen (they need the mod on your client):

- **Active buffs list**: your full armor set bonus and sub-specialties first, then every effect with its icon and the time
  left. Effects that a set, room or sub-specialty keeps topping up have no timer. It replaces vanilla's effect icons.
- **Call tracker** (only while your hospital is on a call): what to do now, an arrow and the distance to where you have to be, the time
  left, the loot you haven't brought home yet and the bonus waiting there. It replaces the call's bar at the top; the
  mini-boss keeps its health bar. Not on the call yourself? Then it shows your colleagues' call (the nearest one): how far they are, who is on
  it and the way to the zone, which you join by walking in. It disappears once the mini-boss is down.

Each can be turned off, moved (top, middle or bottom, left or right) and resized (50% to 200%): open Het Dossier (**Y**),
click **Settings** at the top right and pick the **Buffs** or **Call** tab. A panel moves aside when something else is already in its
spot. Turn one off and the vanilla icons or the call's bar come back. Saved in `config/hospimc-hud.properties`.

## Map and minimap

The mod has its own map, so nobody has to install a separate map mod. It needs the mod on your client too
(it already needs to be there for the items and blocks).

- **Minimap** in an upper corner: north is up, you're the arrow in the middle. **N** cycles the zoom
  (1, 2 or 4 blocks per pixel) and then turns it off. Your X, Y (height) and Z are in the corner above it, how far
  your call is below it. It moves down by itself when boss bars or effect icons need the space.
- **Minimap settings**: click **Settings** in Het Dossier (**Y**) or **HUD settings** on the big map (**M**). Zoom, size
  (48 to 160), corner (top left or top right), shape (square or round) and player heads. You see each change right away;
  they are saved in `config/hospimc-client.properties`.
- **Player heads** (on by default): everyone near you shows with their own head, cyan edge for colleagues, red for
  the rest. People outside your hospital disappear from the map while they sneak or are invisible. With heads off you
  only see colleagues, as dots.
- **Big map** with **M**: drag to look around, scroll to zoom, right-click to jump back to yourself. The list on the
  right shows everything you've discovered in this dimension; click an entry to look at it.
- **Explored land**: both maps remember everything that has been within your render distance, also after you quit. Land you
  haven't seen stays dark. It is kept per world and per dimension: a singleplayer world has it in its own folder
  (`hospimc-map`), a server's is in `hospimc-map` in your game folder. Delete that folder to start with an empty map.
  In the Nether you see the level you were last at.
- Markers show at any distance; on the minimap, anything off the edge is pinned to the edge so you can see which way to go.
- **Borders**: a square outline is a hospital's grounds (green yours, red someone else's), a filled circle is a call zone.

What shows up, and when:

| Marker | When you see it |
|---|---|
| White tile with a red cross, green edge | Your own hospital: always |
| White tile with a red cross, red edge | Another hospital, once you've walked within 48 blocks of its claim. Remembered forever (also after death). |
| Blinking diamond in the triage color, with its zone | Your hospital's running call, as soon as dispatch gives the address |
| Diamond with a black dot | Another hospital's call, once you come within 64 blocks of its zone. Gone when that call ends. Their loot drops just as well as yours. |
| Head with a cyan edge (or a cyan dot) | A colleague of your hospital, online in the same dimension |

Keys can be changed under Options → Controls → "Med-bro Simulator: map".

## PvP

PvP is on, but colleagues can't hurt each other unless their hospital allows it (see Hospital settings). Killing a player drops their Patient Files (XP when studied) and, for tier 4+ victims,
a 25% chance of a Training Position. Kills are announced in chat.

## Pandemic finale (admin only)

`/medbro admin pandemic start` begins the finale. One random player is patient zero. Infected players
lose a heart every 4 seconds for 20 minutes, cough on anyone within 3 blocks (30% chance every 2s), and
hostile mobs can infect on hit. Outside your own base you can also catch it out of nowhere.

Race to the cure: right-click a working **Lab Bench** and click the vaccine button. It
takes 3 Blood Samples, 2 Textbooks, 1 Adrenaline Shot and 4 ECTS from the shared storage and puts
3 Vaccines in it. The first player to do it is announced and gets +300 XP.
A Vaccine cures you and makes you immune for 20 minutes. `/medbro admin pandemic stop` ends it and
cures everyone.

## Commands

Gameplay happens in the desk menus, so chat commands are information only:

* `/medbro`: your class, XP and next exam; your burnout; your hospital, its upgrades and members online
* `/medbro guide`: a new copy of the Med-bro Survival Guide
* `/medbro hud`: show or hide the rank bar
* `/medbro border`: show the edge of the base you're in (or your own) with particles for 30 seconds
* `/medbro messages`: turn the "Entering / Leaving <hospital>" messages on or off (just for you; saved)
* `/medbro instrument`: show the recipes of your class's instruments
* `/medbro top`: leaderboard
* `/medbro menu`: open Het Dossier (same as the Y key)
* `/medbro hospital`: open the hospital menu (same as the U key); `invite`, `accept`, `decline`, `kick`, `role`, `handover`, `leave`, `info`, `pay`: see Your hospital
* Operators: `/medbro admin`: the admin menu, see below. Or type the commands:
* Operators: `/medbro admin setrank <player> <class>` (skips the exam), `/medbro admin addxp <player> <xp>`, `/medbro admin addeuros <player> <amount>`,
  `/medbro admin burnout <player> <0-100>`,
  `/medbro admin drop` (scatter supply crates), `/medbro admin pandemic start|stop`, `/medbro admin nightshift start|end`,
  `/medbro admin nightshift respectlight on|off` (patients only appear in the dark, see Night shift),
  `/medbro admin event <name>|stop|on|off|days <n>` (see Surprise events),
  `/medbro admin wachtdienst start|end`, `/medbro admin resetsubspecialty <player>` (forget their sub-specialties),
  `/medbro admin handover <owner> <new owner>` (give a hospital to someone else)
* Operators, for a fresh start (both ask "are you sure?" first, because they can't be undone; on the server console, add `confirm`):
  * `/medbro admin reset <player>`: rank, Career XP, euros, kills, deaths, PhD, sub-specialties, burnout and advancements back to zero.
    They keep their items and their hospital. The player has to be online.
  * `/medbro admin resethospital <player>`: removes the hospital they own (tier, name, rooms, members), also while they're offline.
    Blocks and stored items stay, but the area is no longer protected. The desk can be opened as a new praktijk.
* `/call`, `/call abandon`, operators `/call admin here|boss|reroll|rampenplan`: see Calls and Rampenplan

## Admin menu

Operators get an **Admin** button in Het Dossier (`Y`), or type `/medbro admin`. In singleplayer you need a world with cheats on. It has three tabs:

* **Players**: everyone online. Change their rank, Career XP, euros or burnout, or reset their sub-specialties, their career or the hospital they own.
* **Events**: start or stop the night shift, a wachtdienst, the pandemic and a Rampenplan (per hospital; if nobody is home it goes on their Spoedbord),
  put new calls on every Spoedbord, drop supply crates, or start one of the six surprise events (at your own hospital if it can happen there,
  else at another with somebody home).
* **Settings**: almost everything in `config/hospimc.json`, changed right away and saved in the file. Only the sizes of hospitals and annexes are not in
  the menu, because changing them can cut off annexes.

The server checks operator rights for every page and every click, and again after an "are you sure?" or a typed number. So whoever loses
their rights can't do anything with a menu that is still open. Every change goes into the server log with the name of the operator (`[Admin menu]`).

The code is `ui/AdminMenu`. A new setting needs a field in `Config` and one line in `AdminMenu.Setting`.

## Config

Operators can change these in the admin menu; edits in the file itself need a restart. `config/hospimc.json` on the server is created on first start: how often structures hold a supply crate
(`structureCrateMultiplier`, default 1, 0 turns them off), admin supply-drop count/radius,
claim size, base protection, PvP on/off, night shift on/off and whether it respects light, wachtdienst, Rampenplan, the Spreekuur (`spreekuurEnabled`), surprise events, burnout, phantoms, vanilla potions, the Kerstwacht (`kerstwacht`: `"auto"`, `"on"` or `"off"`), how often
villagers fall ill, day and night length, the stat bonus per tier and up to which tier it counts, whether creative players skip instrument qualifications
(`creativeIgnoresQualification`, default false) and whether operators may break any reception desk
(`operatorsCanBreakDesks`, default true).

`config/hospimc_patients/` holds your own patients for the Spreekuur, see there.

## Building

```
./gradlew build      # needs JDK 25; jar ends up in build/libs/
```
