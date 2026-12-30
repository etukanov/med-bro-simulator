# Med-bro Simulator wiki

A Fabric mod for Minecraft 26.4.1 (Fabric Loader 0.20.1+, Fabric API, Java 25). Everyone on the server needs the mod.
You start as a lowly *Geneeskunde-aspirant* and fight your way up to specialist, huisarts and finally Professor,
while you and your friends build a hospital that keeps getting bigger.

## Summary

It's Minecraft as a doctor RPG. You go out, fight and collect medical loot, then bring it home to your hospital. If you die on the way, you drop what you carry. Early on, you can get by on normal monsters and structures. After that, **calls** are the main thing.

**Your career (press Y)**

- You start as a Geneeskunde-aspirant. Monsters and loot give **Career XP**, but items like ECTS Credits and textbooks only count once you study them at a **Study Desk**.
- With enough XP you take an **exam** at that desk, and that's a boss fight. Win and you go up a rank. Lose and you keep your XP and can try again.
- The path is Student, Stagiair, Co-assistent, then **ASO**, **HAIO** or **ANIOS**.
- Next you pick your final class. ASO leads to Chirurg, Anesthesist, Internist or Radioloog, and HAIO leads to Huisarts. An ANIOS has to become ASO or HAIO first. Each class has its own weapons, armor and playstyle, plus a sub-specialty with a small bonus.
- Some ranks also need a rare item, like a Training Position or a RIZIV Number. The very last rank is **Professor**.

**Your hospital (press U)**

- Place a **Reception Desk** to open your own praktijk, or join a friend's. You can only be in one. Outsiders can't build or open anything inside your border.
- You grow it with **euros** and items: Praktijk, Kliniek, Regionaal Ziekenhuis, Ziekenhuisnetwerk, UZ. Each step makes your area bigger, and most unlock new rooms.
- Every room does something. The Pharmacy makes supplies, the Lab gives more study XP, and the Emergency Department unlocks harder calls. Rooms go from level I to III.
- You need all rooms of your current step working before the next one, and later steps want some of them at a higher level. The last two steps also need a high-ranked doctor on the team.

**Calls, where it comes together**

Take a call at the **Spoedbord** in your hospital, alone or with colleagues. Go to the spot, beat the patients and the mini-boss, grab the loot and get home. Calls go from Groen (easy) to Rood (very hard) and Code Zwart (the worst), and harder ones pay more. Rival players can come and steal your loot.

**Don't mix these up:** Career XP is for your rank, euros are for your hospital, and Minecraft XP is for enchanting and repairing your gear.

## Download

{{download}}

## Start here

1. **Go out and loot.** Kill monsters, open chests, cure sick villagers. Medical loot (bandages, blood samples, ECTS, patient files…) is worth career XP. Look for glowing **supply crates** (Common, Rare or Legendary) hidden in structures: the harder the structure, the better the crate. Ten small abandoned places (a pharmacy, a frituur, a crashed helicopter…) are scattered over the land, each in its own biome.
2. **Bring it home alive.** Whatever you carry is lost when you die, so it only counts once you get back.
3. **Study it** at a **Study Desk** (1 Book over 5 Planks, table shape). Right-click it, click **📚 Study**, put the items in and close the menu: they turn into career XP.
4. **Pass your exam.** With enough XP, a boss fight at the Study Desk promotes you to the next class.
5. **Join or open a hospital.** Your hospital is your base: protection, healing, shops, and the **Spoedbord** where you take **calls** (raids) for euros.

Press **Y** for your career menu, **U** for the hospital menu, **M** for the map. Everyone gets the **Med-bro Survival Guide** on their first join (`/medbro guide` for a new one): open it any time and page 1 tells you what to do next.

## Three kinds of points

| What | What it's for | How you get it |
|---|---|---|
| **Career XP** | your rank: unlocks exams and classes. Never spent | study loot at a Study Desk, calls, wachtdienst, night shifts |
| **Euros (€)** | your hospital: tiers, rooms, room levels, shops, renaming | give klevertjes to your receptionist; hand in other loot at the Facturation department; call invoices and extraction bonuses |
| **Minecraft XP** (the green bar) | your gear: repairing it on an anvil and enchanting it in the Lecture Hall | as in vanilla |

Your euros are a bank account: they stay when you die. Huisartsen get a +15% and specialists a +25% **ereloonsupplement** on every hand-in.

## Career

Study XP, then beat the examiner. Exams are **boss fights**: right-click your Study Desk and click the exam in the Class tree. Every examiner has a special attack: when they warn you, look at the floor and move. Win within 5 minutes to be promoted (the last ranks get 6 to 10); lose and you keep your key items. Only you can hurt your examiner: friends and pets can't do it for you. Promoting never spends your XP.

| Tier | Class | XP | Also needs |
|---|---|---|---|
| 0 | Geneeskunde-aspirant | — | — |
| 1 | Geneeskunde student | 100 | — |
| 2 | Stagiair | 350 | — |
| 3 | Co-assistent | 900 | own a White Coat |
| 4 | ASO, HAIO, or ANIOS (cheap: 1500 XP, no Training Position) | 2000 | Training Position |
| 5 | Chirurg, Anesthesist, Internist, Radioloog (from ASO) or Huisarts (from HAIO) | 4500 | RIZIV Number |
| 6 | Staflid (specialists) / Praktijkhouder (huisarts) | 9000 | — |
| 7 | Diensthoofd / Kringvoorzitter | 16000 | — |
| 8 | Professor of your branch | 30000 | a Boron & Boulpaep and a PhD |

Training Positions and RIZIV Numbers are rare loot (good structures, rare ★ mobs, calls) and are used up when you pass.

### The five tier 5 classes

| Class | Plays as | Special trick | Full set bonus |
|---|---|---|---|
| **Chirurg** | melee damage | precision cuts (crits) and stacking bleeding | +6 hearts, Strength, Haste, less knockback, every hit bleeds, hitting a bleeding monster heals you |
| **Anesthesist** | tank, crowd control | heavy swings slow and weaken | +4 hearts, Resistance, immune to slowness and weakness |
| **Internist** | sustain | life-steal on every hit, team heals | +3 hearts, Resistance, immune to poison, bleeding, infection |
| **Radioloog** | ranged damage | piercing X-ray beams; sneak + right-click to see enemies through walls | +6 hearts, Resistance, Night Vision, Speed, stronger beams |
| **Huisarts** | all-rounder | sneak + right-click switches melee/ranged stance | +8 hearts, Resistance, Strength, Speed II, no fall damage, +3 from behind |

{{fig:sets}}

**Sub-specialties.** At tier 5 you pick one perk from your class's list at the Study Desk (**Y** → Sub-specialty), for example Algemene heelkunde (+10% melee damage) or Cardiologie (+2 hearts). From tier 6 you can start a **Fellowship**: a second perk from the same list. More work, same pay. A Professor (tier 8) gets a **Leerstoel**: a third perk. Changed your mind? Switch one at the Study Desk for €500.

**Switching class.** At tier 4 and 5 you can retrain within the same tier from the Study Desk without an exam (costs Patient Files, plus a Training Position at tier 5).

**PhD** (optional, from tier 4): write three papers, survive Reviewer 2 and defend in front of a jury boss. You get "Dr." before your name and +2 hearts, but earn less while enrolled. Professor needs it.

Ranks above tier 1 give no stat buffs: you get stronger through weapons, armor sets and sub-specialties.

## Weapons and armor

**Instruments** are the class weapons. You craft them yourself (`/medbro instrument` shows your recipes), but they only work once you have the right class: anyone else does no damage and can't use the ability. Weapons up to tier 4 keep working in every higher tier; tier 5 weapons belong to one class. Left click hits, **right click** uses the ability.

- Every weapon has a **rarity**: ★ Common to ★★★★★ Legendary. Each tier 5 class has one Rare, three Epic and two Legendary weapons. The Legendary ones are the ultimates (netherite + RIZIV Numbers), or drop from Code Zwart bosses.
- **Armor follows your career**: hoodie and jeans, scrubs, the White Coat set, the Reinforced Coat, the Epic Overuren set, then a Legendary set per tier 5 class that only that class can wear. A full set gives the set bonus. A few **odd pieces** (Halskraag, Steunkousen, Leftover Covid Suit…) fit in anywhere.
- **Durability.** Rarer gear lasts longer. Legendary gear and the Boron & Boulpaep never break. Repair the rest on an **anvil** with its repair item (iron, Sterile Steel, wool, Medical Fabric or bandages: the tooltip says which).
- **Drop lock.** Legendary gear and the Boron & Boulpaep need **Q twice** to drop (can be turned off in the settings: **Y**, then **Settings**).
- **Trinkets and backpack.** Your inventory has two trinket slots and a backpack slot (open the backpack with **B**). They count as carried: you lose them when you die.
- **Boron & Boulpaep 4th edition**: the infamous physiology book. Legendary, very rare loot, the best throwable in the game (18 damage, 9 to every enemy around the target, and information overload for all of them), and it stays in your hand when thrown. Best odds: the bosses who throw it, on Oranje calls and up (5 to 10%). A Professor needs one, and keeps it.

Most specialised gear is made from four crafted **components**: Sterile Steel (iron + Pill Strip + coal), Medical Fabric (white wool + Bandage + string), Surgical Kit and Medical Circuit Board. Every recipe is under *Items and recipes*.

## Your hospital

You need a hospital for most of the game: it protects your stuff, heals you, sells things and gives you calls.

- **Join one:** any rank can work in a hospital after an invite (`/medbro hospital accept`).
- **Open one:** any rank can. Craft a **Reception Desk** (3 White Wool / Planks–Bandage–Planks / 3 Planks), place it and right-click it. It claims the area around it: outsiders can't build or open anything inside, creepers, TNT and fire can't destroy it, and members get regeneration.
- **Roles:** the owner is the **Hoofdgeneesheer**. **Ziekenhuismanagers** may spend on upgrades and invite. **Artsen** (everyone else) build, take calls and use rooms, shops and storage.
- **Settings** (U, Settings tab, owner only): whether colleagues can hit each other (off by default), who may use the Archiefkast and take calls, an intruder alert, whether your rooms may slow and weaken visitors, whether your staff makes villager noises, a welcome message for visitors, and the name and look of your receptionist.
- **Kas** (U, Kas tab): everyone can put euros in the hospital's own pot. It pays for tiers, rooms and guards, before the buyer's own wallet. Nobody can take euros out.
- **Guards** (U, Guards button, at the desk): a **Bewakingsagent** (€500, once) fights monsters inside your border. Outsiders get 10 seconds to leave. Dead guards are back the next day. A second from Regionaal, a third at UZ. Friends coming over? The owner turns on **Visiting hours** in Settings.
- **Handing over:** the owner can pass the hospital to a colleague (U, Members tab, click them, **Hand over**).
- **Annexes** (UZ only): out of space? Buy a **Bouwvergunning** at the desk (from €5.000, 8 at most) and place it at your border. The 65×65 blocks around it join your hospital, as long as they border it. Annexes can border each other, so you can grow in any direction.
- **Moving:** breaking the desk packs the whole hospital into the item; place it elsewhere to reopen.
- **Storage:** the desk holds only upgrade materials. Free bandages, pills and coffee stop coming at 64 each, until you take some out. Build an **Archiefkast** (180 slots) for everything else.
- **Doors:** **Entrance**, **SPOED** and **Hospital Doors** only open for your hospital's staff. Place two side by side; the entrance slides open when you walk up, the other two also work with a pressure plate. They all close by themselves and push monsters out of the doorway.
- **Floors:** **Linoleum** (white, mint green, light blue, gray) is cheap to craft and looks properly sterile.
- **Furniture:** a **Kleedkast** swaps your whole outfit with one right-click, a **Hospital Bed** works like any bed (also for the ICU), and **TL Lamps** under the ceiling keep monsters from spawning. An **RMA-vat** is a trash bin: what you put in is gone at the next sunrise. A **Ticket Machine** and a **Number Display** make your patients wait properly. Every room also has its own optional decoration, from a TV for the Waiting Room and a CT scanner to a skeleton that wears your hat: see *Items and recipes*.
- **Signs:** hang a **Hospital Sign** from the ceiling or on a wall, then pick one of the special rooms and an arrow. For whoever still gets lost.

**Hospital tiers.** Upgrading costs euros and items, needs every room of the current tier built and working (except the Ward), and the top tiers need a high-rank member.

| Tier | Cost | Needs a member of rank | New rooms |
|---|---|---|---|
| Praktijk | — | — | Pharmacy, Waiting Room |
| Kliniek | €1.000 + items | — | Cafeteria, Lab, Emergency Department, Facturation department, Lecture Hall, PAAZ |
| Regionaal Ziekenhuis | €4.000 + items | — | ICU, Operating Room, Radiology Dept., Pathology, Ward (optional), and 2 calls at the same time |
| Ziekenhuisnetwerk | €12.000 + items | 7 | Helipad, and 3 calls at the same time |
| UZ | €30.000 + items | 8 (Professor) | the top: 4 calls at the same time, and annexes |

**Rooms.** Buying a room gives you its room block. Place it in your base next to the blocks it needs (right-click it to see what's missing). The MRI Scanner takes 2 × 3 blocks and is 2 high; the Lab Bench and the ICU Monitor are 2 wide and 2 high. Rooms go up to **level III** for euros; level II brings a department doctor, level III the room's best feature.

| Room | What it does |
|---|---|
| Pharmacy | needs a **Medicine Fridge** next to it; bandages and pills into storage; shop for coffee, throwables and medication; at II the Apotheker heals members nearby |
| Waiting Room | bigger base; its room block is the **Ticket Machine**, and stairs or **Waiting Room Benches** are the seats; at II intruders are slowed |
| Cafeteria | free coffee |
| Lab | more study XP; at II the Klinisch bioloog turns blood samples into case reports |
| Emergency Department | needs a Spoedbord next to it; needed for real calls: level II modifiers and Oranje, level III Rood and Code Zwart |
| Facturation department | needs an Archiefkast next to it; hand in loot for euros (ores, emeralds, rotten flesh, medication, and weapons, armor and trinkets up to Rare: at most €100 a day each player); buy XP items (limited per day), and iron (€6), gold (€20) and diamonds (€100): 16, 8 and 2 a day each player; at II a Boekhouder stands behind the counter |
| Lecture Hall | +10% study XP; from level II enchant mod gear (**Bijscholing**) for euros + Minecraft XP: up to +50% damage on a weapon, a sweep that also hits enemies next to your target, Protection on armor, and more |
| PAAZ | therapy couch clears burnout; the Psychiater sells small diagnosis buffs |
| ICU | respawn in your base with healing buffs |
| Operating Room | stronger regeneration in your base |
| Radiology Dept. | intruders glow; at II call mobs glow too |
| Pathology | recovers call loot of members who die on a call |
| Ward (optional) | only for the Spreekuur: rare patients stay the night, and your round the next day pays extra |
| Helipad | a Supply Crate each day when the first member clocks in; level III: a free helicopter ride to a call once a day |

A raider who kills the owner inside the base knocks a room down a level.

## Spreekuur (seeing patients, optional)

For days without fighting. Nobody comes until somebody opens the doors, and if you never do, you miss nothing: no rank, room or hospital tier needs it.

1. **Open the doors** at your Reception Desk (**U**, Spreekuur tab). You need rank Stagiair, a working Waiting Room and daylight. Patients let themselves in and sit down.
2. **Right-click a patient.** Ask questions, listen with a Stethoscope, or send them to your Lab, Radiology or PAAZ. Everything costs patience, the hearts under their name. They have 5, and slowly lose some while they wait.
3. **Pick a diagnosis.** You get one try, and need the treatment with you. Right pays €10 (simple), €20 (one test) or €40 (rare), plus Career XP and your ereloonsupplement. Wrong gets you a one-star review, and one in four wants to fight about it.

- **How many:** 3 patients a day in a Praktijk, up to 7 in a UZ. Only cases that your rooms can solve.
- **Emergency Department:** urgent patients lie down on a bed within 8 blocks of its room block (2 at level I, 4 at level III). They lose patience four times as fast, so see them first.
- **Ward:** some rare patients stay the night. Do your round the next day: read how they feel, give them what they need, and get €30 and 20 XP. No round? They go home by themselves.
- **Done for today?** Press **Close the doors**, any time. The owner can switch the whole thing off in Settings.
- **Your friends as patients:** put your own files in `config/hospimc_patients/` on the server. The example in that folder shows how, and `/reload` lets them in.

## Calls (raids)

The main way to earn euros. Craft a **Spoedbord**, a digital screen of 3 blocks wide and 2 high. Hang it on a wall in your hospital (or put it on the floor, on legs) and right-click it. The screen shows everyone the running calls and the ones still waiting.

1. **Pick a call.** Colleagues within 16 blocks come along. Harder triage colours need a higher rank. Everyone else in the hospital sees the call at the top right of their screen and joins by walking into the zone, until the mini-boss is down.
2. **Go to the smoke** 150–800 blocks away. Every kind of call has its own building there, from a frituur to a courthouse, and it's gone again after the call. Kill patients until the **mini-boss** shows up. Each one has its own special attack: when it warns you, look at the floor and get out of the way. On Rood and Code Zwart a hit also gives **Poison** or **Wither**, straight through your armor, and some Code Zwart bosses ignore part of your armor with every hit. Each extra colleague in the zone brings 30% more patients. Every patient you treat gives Career XP, and beating the mini-boss gives the whole team more.
3. **Grab the loot and ride home.** The mini-boss leaves a **loot chest**. Empty it, then click **[Ride home]** in the chat or type `/call home`: stand still for 10 seconds and the ambulance takes you home for free. Moving or getting hit cancels it. *Ereloonnota's* become euros, *Casusverslagen* are 40 XP each. Some rich bosses also drop gold, XP bottles, golden apples, diamonds or netherite scrap. If you die, the loot stays on the ground for anyone.
4. **Get home.** The first one inside your hospital finishes the call: everyone gets the extraction bonus. Whoever is still out keeps the free ride for 3 minutes.

**Two teams?** A Regionaal Ziekenhuis can run 2 calls at the same time, a Ziekenhuisnetwerk 3 and a UZ 4. They also get more new calls a day: 4, 5 and 6 instead of 3. Everyone is on one call at a time. To split up, take another call from the board, or click your colleagues' call in the bottom row of the Spoedbord to join it.

**Nothing you like?** Click the DECT in the top row of the Spoedbord to swap the waiting calls for new ones. Your hospital can do that twice a day. Code Zwart stays.

**Alone or with two?** Hire a helper for your next call in the third row of the Spoedbord, one each: **Co-assistent** (€40, fights, sometimes faints), **Verpleegkundige** (€90, heals you and your other helpers) or **Ambulancier** (€150, keeps patients busy, needs a Regionaal Ziekenhuis). If they die, your euros are gone. If a third colleague joins, they go home and you get your euros back. Alone on a **Code Zwart** you can bring all three.

**Too much loot?** From ASO, HAIO or ANIOS you can take a **Stagiair** along, free, next to the helpers on the Spoedbord. This student follows you on every call and carries 18 extra stacks (right-click for the bag). Sometimes they faint at the sight of blood: right-click and stay close to pick them up, or the bag stays there too.

**Too far to walk?** After taking a call, call the **MUG** in the bottom row of the Spoedbord: €25 for the whole team, €100 for a Code Zwart. 10 seconds later everyone nearby is dropped just outside the zone. Sneak to stay behind. It goes to the Nether too, but to leave before the call is cleared you need your own portal. The ride home, once the call is cleared, is free and works from everywhere.

**Rampenplan.** On some days the Spoedbord offers a siege on your own hospital: waves of patients storm the reception desk, with the Minister of Health, **Frank Vandenbroucke**, as the boss. It only starts when you click the goat horn twice. Keep them away from reception and beat the minister until he signs your budget: the kas gets a big subsidy (€400 for a Praktijk, €5.000 for a UZ). Losing costs nothing.

| Triage | Needs | Danger |
|---|---|---|
| Groen | any rank | easy |
| Geel | Student | medium |
| Oranje | Co-assistent + Emergency II | hard |
| Rood | tier 4 + Emergency III | very hard |
| Code Zwart | tier 5 online + Emergency III | one of our own buildings (the Jessa Ziekenhuis bouwwerf, the ferry MS Norovirus, De Mutualiteit in the Nether, the hospital car park, the UHasselt), can drop Legendaries |

**Special calls.** Many Oranje and Rood calls have their own patients, boss and twist. **Anatomy Night**: some skeletons get up again. **Diving Club Party**: you jump high and fall slowly. **Pharma Congress**: free samples with random side effects. **Private Clinic**: insured patients with extra hearts. **Burns Unit Overflow**: hits set you on fire. **Closed Ward Open Day**: don't sprint, they hear you. **House Call in a Krot**: a haunted house where the lights keep going out. And one for beginners, on Groen and Geel: **Fall on the Springkasteel**, a bouncy castle full of toddlers.

**Code Zwart is for a team** of three, or one doctor with three helpers. Your hospital gets **one a day**. Every pair of hands you're short at the start makes everybody there hit harder and walk faster. A helper who dies on the call still counts. Alone, without Bijscholing courses on your gear? Bring a stretcher. Patients you leave behind in another room come after you. The **boss room locks** behind you until the boss is down. When the boss jumps to a corner and the floor turns red, run to a **green circle**: it hits the whole room.

**Code Zwart buildings** are locked until you have a Code Zwart there. Clear it and your whole hospital can walk in for good. Until then nobody can break or place blocks in it. Each has its own steps: read the line at the top right of your screen. For every new Code Zwart the building repairs itself, loot included, so don't store anything there.

**Burnout.** Each call adds burnout; at 45, 70 and 90 you get a bit slower and weaker. It fades by itself between calls; sleep or the PAAZ couch clears it.

**Voorschrift Liggend Vervoer** (paper + klevertje + redstone) takes you home in 10 seconds at any other time, but not in the middle of a call.

## The world

**Places to explore.** Three bigger buildings with something to beat, no call needed and never locked. The boss and the loot are there once per building.

| Place | Where | What to do |
|---|---|---|
| **Studentenkot** (easy) | plains, forest, savanna | Ring one of the eight doorbells and one student comes down. Leave the dishes alone. The **Landlord** lives in the cellar: every hit he lands makes the next one harder. |
| **Rusthuis Avondrood** (medium) | taiga, birch forest, meadow | Turn the drum on the stage and the hall locks for bingo night with the **Bingo Caller**. Squares that light up explode two seconds later, and five in a row wakes everybody. |
| **Wachtzaal** | outer End, on its own island | The same hall over and over. Is something different from the first time? Turn around. All fine? Walk on. Five right in a row opens the door at counter 3. |

- **Sick villagers** glow now and then. Diagnose them with a Stethoscope, cure them with the right item, get 2 Patient Files.
- **Monsters** have hospital names. Rare ★ variants are bigger and drop Patient Files, sometimes key items. A red **★★** name is much tougher and hits twice as hard, but drops far better loot: run, or come prepared. Zombies drop **Mutualiteit klevertjes**: right-click your hospital's receptionist with them for €3 each.
- **Wachtdienst:** from the second week on, some nights one player is on call. No sleeping, monsters come to you, good XP if you survive.
- **Night shift:** every night patients walk to the bases of players at home. Defend for XP.
- **Surprise events:** every few days something odd happens at a hospital where somebody is home, like an inspection, a strike of your own staff or a lost minister. The chat says what to do. Ignore it and it passes, nothing breaks.
- **Kerstwacht (24 December to 6 January):** on some days the Spoedbord has a **Man Stuck in a Chimney** call (+50% loot). Get him out and he turns out to be **De Kerstman**.
- **Clocking in:** the first visit to your hospital each day.
- **Days are longer** (15 minutes of daylight); nights are normal.
- **Medication replaces potions.** Brewing stands are closed; buy pills at the Pharmacy.
- **Coffee** (2 cocoa beans + sugar + glass bottle): Speed, Haste and faster weapon abilities. A third cup within 5 minutes gives you the shakes.
- **PvP** is on, except between colleagues (unless the owner allows it). Killing a player drops their Patient Files.

## Keys and commands

| Key | Does |
|---|---|
| Y | Het Dossier: class tree, sub-specialties and the **Settings** button (minimap, buffs, call tracker) |
| U | hospital menu: upgrades, members, kas and settings |
| M | big map |
| N | minimap zoom / off |
| B | open your backpack |
| L | advancements: the mod has its own tab (just for fun, no rewards) |

* `/medbro`: your rank, XP, euros, burnout and hospital
* `/medbro guide`: a new guide book
* `/medbro instrument`: recipes of your class's instruments
* `/medbro hospital invite|accept|decline|handover|leave|info`: hospital membership
* `/medbro border`: show your base's edge
* `/call`, `/call home`, `/call abandon`: your current call, the free ride home after it, or give up
* `/medbro top`: leaderboard
* Operators: `/medbro admin`, or the Admin button in the `Y` menu, opens the admin menu: change players, start events and change the settings without a restart.
* Operators can also type it: `/medbro admin reset <player>` (career back to zero), `/medbro admin resethospital <player>` (wipe their hospital) and `/medbro admin handover <owner> <new owner>`. The resets can't be undone, so they ask first. `/medbro admin nightshift respectlight on|off` decides whether night shift patients only appear in the dark (off by default). They still walk through light to reach you.

## Items and recipes

{{items}}
