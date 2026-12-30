"""Writes src/main/java/nl/hospimc/world/GuidePages.java: the text of the in-game guide book.

The book is a walkthrough: the STEPS, in the order a new player needs them, then a short LOOK IT UP part.
The first two pages ("Your next step" and "Your hospital") are not here: Guide.java writes them for each player.

A chapter is (KEY, contents label, [(page title, text), ...]).
  **bold**           key words
  [[KEY|label]]      a link to a chapter (or to NEXT / CONTENTS), on a line of its own
Text that doesn't fit on one book page is flowed onto a "(cont.)" page and reported, so you can shorten it.
Run it from anywhere: python3 tools/guide_gen.py
"""
import os
import re

STEPS = [
("START", "What is this?", [
    ("The short version", "You are a doctor in training.\n\n1. Loot medical stuff\n2. Bring it home **alive**\n3. Study it for **XP**\n4. Beat your **examiner**\n5. Repeat, become Professor"),
    ("The one rule", "What you carry is **gone when you die**. Loot only counts once it's home.\n\nSo: full pockets? Go home. Greed is the main cause of death in this hospital."),
    ("Two menus", "**Y**: you. Class tree, sub-specialty, settings.\n**U**: your hospital.\n**M**: the big map.\n\nPage 1 of this book always knows your next step. Reopen it when you're lost."),
]),
("STUDY", "Loot and study", [
    ("1. Get loot", "Kill monsters and open every chest you see: villages, dungeons, shipwrecks.\n\nKeep the medical stuff: bandages, pills, blood samples, **ECTS**, textbooks, Patient Files.\n[[LOOT|What is it worth?]]"),
    ("1. Study it", "Craft a **Study Desk**:\n1 Book on top, 5 Planks as a table.\n\nRight-click it, click **Study**, put your loot in the top rows and close it. That's **career XP**, and it's never spent."),
]),
("EXAM", "Your first exam", [
    ("2. First exam", "At **100 XP** you can become a Student. That's 10 ECTS.\n\nRight-click the Study Desk, click the **exam**. An angry examiner appears.\n\n**Only you** can hurt them. Eat first."),
    ("2. How to pass", "You have **5 minutes**.\n\nExaminers have a special attack, but **warn you first**: look at the floor and move.\n\nFailed? Try again. But if you die you drop your stuff: empty your pockets first."),
]),
("GEAR", "Weapon and coat", [
    ("3. Get armed", "Every class has its own **instruments**.\n\nType **/medbro instrument** for your recipes. Left-click hits, **right-click** is the special ability.\n\nFor your class only. Old ones **still work**."),
    ("3. Get dressed", "Dress for your rank:\n**Aspirant**: Hoodie, Jeans\n**Student**: Scrubs\n**Stagiair**: White Coat\n**Tier 4**: Overuren set\n\nWorn out? Fix it on an **anvil**. The tooltip says with what."),
    ("3. White Coat", "You need one to become **Co-assistent**, so make it early:\n\n6 White Wool around a **Textbook**, with an **ECTS** below it.\n\nYou keep it after the exam."),
]),
("HIRED", "Get hired", [
    ("4. Get hired", "A hospital protects your stuff, heals you and gives you **calls**. Any rank can join.\n\nAsk its owner for an invite, then type\n**/medbro hospital accept**"),
    ("4. Or be the boss", "Nobody hiring? Open your own hospital. **Any rank** can, no diploma needed.\n\nThe first boss always gets the parking spot.\n[[OWN|How to open one]]"),
]),
("OWN", "Open your hospital", [
    ("5. Open it", "Any rank can. Craft a **Reception Desk**:\n3 White Wool\nPlank, Bandage, Plank\n3 Planks\n\nPlace it, right-click, **Yes**. Then invite friends: **U**, Members."),
    ("5. First week", "1. Craft a **Spoedbord** and take calls: your only euros for now.\n2. Craft an **Archiefkast** for storage.\n3. Buy the **Pharmacy** (it needs a **Medicine Fridge**) and the **Waiting Room** (U).\n[[RECIPES|Recipes]]"),
    ("5. Placing rooms", "A room is a **block** you place in your base. It needs other blocks within 8 blocks of it.\n\nNot working? **Right-click it**: it says what's missing.\n[[ROOMS|All rooms]]"),
]),
("CALL", "Your first call", [
    ("6. Take a call", "Calls are raids, and your main job for **euros**.\n\nRight-click the **Spoedbord** in your hospital and pick **Groen**. Colleagues nearby come along.\n\nAlone? Hire a **helper**."),
    ("6. Fight", "Follow the **smoke** and treat the patients (with violence).\n\nThen the **mini-boss** comes. Same trick as the exam: it warns you, you move.\n\nBoth give **career XP** right away."),
    ("6. Get out", "Empty the boss's **chest** and type **/call home**: a free ride.\n\nFirst one home? **Everyone** is paid. The ride waits 3 more minutes.\n**Casusverslag**? Study it: 40 XP."),
]),
("PATH", "Pick your path", [
    ("7. Tier 4: choose", "From **Co-assistent** you pick:\n\n**ASO**: to specialist\n**HAIO**: to huisarts\n(2000 XP + a Training Position)\n\n**ANIOS**: 1500 XP, no paper needed. You can still apply later."),
    ("7. The paper", "You need a **Training Position**. Search structures, hunt rare **★** monsters, or buy it at Facturation.\n[[TREASURE|Where to find it]]"),
]),
("CLASS", "The real deal", [
    ("8. Tier 5", "**4500 XP** and a **RIZIV Number**. Never for sale: search the hardest structures and hunt rare **★** monsters.\n[[TREASURE|Where to find it]]"),
    ("8. Which class?", "Hit hard: **Chirurg**\nSurvive: **Anesthesist**\nHeal: **Internist**\nShoot: **Radioloog**\nA bit of all: **Huisarts**\n\nRegret it? You can retrain without an exam.\n[[CLASSES|Compare them]]"),
    ("8. Then do this", "1. Craft your class's armor. The **full set** makes you strong.\n2. Craft its weapons.\n3. Pick a **sub-specialty** at your Study Desk. One small perk. Switching it later costs **€500**."),
]),
("GROW", "Grow it", [
    ("9. Kliniek", "**€1.000**, 12 ECTS and 4 Patient Files. Items go in the desk's own storage.\n\nEuros: do calls, and right-click your receptionist holding **klevertjes** (from zombies)."),
    ("9. Then", "**Emergency**: level II gives Oranje calls, III Rood.\n**Lecture Hall** II: damage and Protection for your gear.\n**PAAZ**: cures burnout.\n\nPay together: put euros in the **Kas** (U).\n[[TIERS|Next tiers]]"),
    ("9. No fighting?", "Tired of blood? Open the doors for the **Spreekuur**: patients walk in, you find out what they have.\n\nEuros and XP, and it's completely optional.\n[[SPREEKUUR|How it works]]"),
]),
("BIG", "The big calls", [
    ("10. Go harder", "**Geel**: Student\n**Oranje**: Co-assistent, Emergency II\n**Rood**: tier 4, Emergency III\n**Code Zwart**: tier 5, Emergency III\n\nFrom Rood on, bosses **poison** you."),
    ("10. Travel light", "Too far? The **MUG** (Spoedbord) drives your team there for €25. The ride home is free.\n\nBefore you leave: full food, bandages, and **nothing** you can't lose."),
    ("10. Burnout", "Every call adds burnout. From **45** you get slower and weaker.\n\nTake a break, sleep, or lie on the **PAAZ** couch.\n\nYes, resting is allowed."),
    ("10. Code Zwart", "Five buildings, each with its own steps. For a team of **3**, or you and **3 helpers**.\n\n**One a day**. **Locked** without the call. Clear one and it's open for good; until then, no digging or building."),
    ("10. The bouwwerf", "**Jessa Ziekenhuis** (taiga, dark forest). Opens soon, since 1953.\n\n1. Take a **ticket**\n2. Power: **basement**\n3. Clear the **ward**\n4. Press **NEXT**\n5. **Number 743**"),
    ("10. The ferry", "**MS Norovirus** (oceans). Don't eat anything.\n\n1. **Hand gel**, all of you\n2. Close 3 **buffets**\n3. Cabin with a **type 7**\n4. **Horn** on the bridge\n5. **The Ship's Cook**"),
    ("10. The Mutualiteit", "**De Mutualiteit** (Nether). Of course it is.\n\n1. Take a **form**\n2. 3 **stamps**: stay close\n3. **Bell** at Loket 4, top floor\n4. **The Clerk of Loket 4**"),
    ("10. The car park", "**Hospital car park** (plains, forest, desert). Look for the blue **P**.\n\n1. Take a **ticket**\n2. 3 **honking** cars\n3. **Pay** on level -5\n4. Back **up**, in the dark\n5. **The Barrier**"),
    ("10. The UHasselt", "**UHasselt** (plains, forest). No refunds.\n\n1. **Student card**: info desk\n2. Sit out the **lecture**\n3. **Exam**: 4 points, wrong is -1\n4. Hand in: **dean**, top floor\n5. **De Giscorrectie**"),
]),
("END", "Road to Professor", [
    ("11. Tier 6 and 7", "**9000 XP**: Staflid or Praktijkhouder. Start a **Fellowship**: a second sub-specialty.\n\n**16000 XP**: Diensthoofd or Kringvoorzitter. Your hospital may become a **Netwerk**."),
    ("11. The PhD", "Start it at your Study Desk, from tier 4.\n\nWrite **3 papers**, survive **Reviewer 2**, then beat a jury of three.\n\nYou earn less meanwhile. You get **Dr.** and +2 hearts."),
    ("11. Professor", "**30000 XP**, a **PhD** and your own **Boron & Boulpaep**.\n\nVery rare book: bosses throw it at you, on Oranje calls and up.\n\nReward: **Leerstoel**, a third sub-specialty."),
]),
]

LOOKUP = [
("TREASURE", "Where to find it", [
    ("Good places", "**Hard, best loot**: ancient city, end city, bastion, mansion, stronghold, trial chambers.\n\n**Medium**: temples, outpost, shipwreck, buried treasure, igloo, nether fortress, ruined portal."),
    ("Small places", "A lost pharmacy, a frituur, a crashed helicopter... Ten kinds, each in its own **biome**, only in **new land**.\n\nBest loot, worst patients: the **camp** (savanna) and **plague house** (swamp, dark forest)."),
    ("Places to explore", "Three bigger ones. No call needed, no lock.\n\n**Studentenkot** (plains, forest, savanna): ring a bell, one student comes down. Leave the dishes alone. The **Landlord** lives in the cellar."),
    ("Places to explore", "**Rusthuis Avondrood** (taiga, birch forest, meadow): turn the **drum** and it's bingo night. Lit squares blow up; five in a row wakes everybody.\n\n**Wachtzaal** (outer End): something **wrong**? Turn around. All fine? Walk on."),
    ("Supply crates", "Glowing boxes, at most one per structure.\n\n**Hard**, monument: always, Rare or **Legendary**\n**Temple, outpost, fortress**, camp, plague house: 60%\n**Others**: 25%, Common"),
    ("Training Position", "Code Zwart boss: always\nOranje, Rood boss: 35%\nHard chest: 30%\n**★** 15%, **★★** 40%\nMedium chest: 8%\n**Crates**: 8 to 40%\n\nOr **Facturation**: €240 + 4 Patient Files."),
    ("RIZIV Number", "Code Zwart boss: 40%\nRood boss: 20%\nLegendary crate: 20%\nHard chest: 12%\nRare crate: 7%\n**★** 5%, **★★** 20%\n\nNo Emergency III yet? Then it's hard structures and **★** monsters. Good luck."),
    ("Boron & Boulpaep", "Bosses who **throw** it:\nOranje 5%\nRood, Code Zwart 10%\n\nLegendary crate: 2%\nHard chest: 1%\nAny monster: 1 in 2000\n\nNever sold, never crafted."),
    ("Patient Files", "Cure a sick villager: 2\n**★** monster: 1 or 2, **★★** 3 to 5\nCall boss: 1 to 5\nAnother doctor: at least 1. We don't judge.\n\n**Facturation**: €60 each."),
    ("Gear", "**Legendary** weapon: Code Zwart boss 15%, or craft it.\n**Trinkets**: every call boss, 50% on Groen, always from Rood.\n**White Coat**: any chest, sometimes."),
    ("Trinkets", "Wear two. Harder calls drop better ones.\n\n**Antigif**: poison\n**Oordopjes**: creepers\n**Wattenstaafje**: bosses\n**Rings**: Code Zwart only"),
    ("Backpacks", "**Eastpak**: Pharmacy, €40\n**Orgaankoelbox**: craft it, or bosses from Geel up, 15%\n**MUG-rugzak**: Rood boss 10%, Code Zwart boss 30%"),
    ("Rich bosses", "Three extras each, like:\n\n**Angry Mother**: gold\n**Pharma Rep**: XP bottles\n**Director**: diamonds\n**Ship's Cook**: golden apples\n**Barrier**: diamonds\n**Loket 4**: netherite"),
    ("Special calls", "Oranje and Rood, with a twist:\n\n**Anatomy**: some get up again\n**Diving**: slow falling\n**Pharma**: side effects\n**Clinic**: extra hearts\n**Burns**: you burn\n**Closed Ward**: don't run"),
    ("More special calls", "**Springkasteel** (Groen, Geel): toddlers on a bouncy castle.\n\n**Krot** (Oranje): a haunted house call. The lights keep going out.\n\nEvery call has its own building, gone again after the call."),
    ("Everyday loot", "**Klevertjes**: zombies\n**Blood Sample**: monsters\n**Dafalgan**, **Baxter**: monsters, rarely\n**Bandage**, **Pill Strip**, **ECTS**, **Textbook**: any chest\n**Adrenaline**: medium and hard chests"),
]),
("LOOT", "Loot and XP", [
    ("Loot: study XP", "**Bandage** 2\n**Pill Strip** 3\n**Blood Sample** 5\n**ECTS** 10\n**Textbook** 15\n**Adrenaline** 20\n**Patient File** 25\n**Casusverslag** 40"),
    ("Three points", "**Career XP**: your rank.\n**Euros**: your hospital and shops. Safe when you die.\n**Minecraft XP**: your gear (anvil, enchanting)."),
    ("Sick villagers", "They glow now and then.\n\n1. A **Stagiair** or higher checks them with a **Stethoscope**.\n2. Anyone gives the right item.\n\nPay: **2 Patient Files**."),
    ("Euros", "**Klevertjes**: hand them to your receptionist.\n\n**Facturation**: ores, old gear, medication. At most **€100 a day**.\n\n**Ereloonnota's** cash themselves at home."),
    ("Tired of mining?", "**Facturation** sells, per player per day:\n\n16 **iron**, €6 each\n8 **gold**, €20 each\n2 **diamonds**, €100 each\n\nSelling back pays far less. That's healthcare."),
    ("Ereloonsupplement", "Extra euros on everything you hand in, for no reason at all:\n\n**Huisarts**: +15%\n**Specialist**: +25%"),
]),
("RANKS", "All ranks", [
    ("Ranks 0 to 4", "**Aspirant**: start\n**Student**: 100 XP\n**Stagiair**: 350\n**Co-assistent**: 900 + White Coat\n**ASO** / **HAIO**: 2000 + Training Position\n**ANIOS**: 1500"),
    ("Ranks 5 to 8", "**5** your class: 4500 + RIZIV Number\n**6** Staflid, Praktijkhouder: 9000\n**7** Diensthoofd, Kringvoorzitter: 16000\n**8** Professor: 30000 + PhD + Boron"),
    ("Switching", "In tier 4 and 5 you can retrain at the Study Desk, no exam.\n\n**Tier 4**: 6 Patient Files.\n**Tier 5**: a Training Position + 6 Patient Files."),
]),
("CLASSES", "The five classes", [
    ("Chirurg", "**Melee damage.** Jump crits and stacking bleeding.\n\n**Full set**: +6 hearts, Strength, Haste, less knockback, hits bleed, bleeding monsters heal you.\n\n**Ultimates**: Amputation Saw, Da Vinci Arm."),
    ("Anesthesist", "**Tank.** Full swings slow and weaken.\n\n**Full set**: +4 hearts, Resistance, immune to slowness and weakness.\n\n**Ultimates**: Propofol Pump, Crash Cart."),
    ("Internist", "**Sustain.** Every hit heals you. Heals the team too.\n\n**Full set**: +3 hearts, Resistance, immune to poison, bleeding, infection.\n\n**Ultimates**: Transfusion Bag, Fecal Transplant."),
    ("Radioloog", "**Ranged.** Beams pierce. Sneak + right-click: see through walls.\n\n**Full set**: +6 hearts, Resistance, Speed, Night Vision, stronger beams.\n\n**Ultimates**: MRI Magnet, Gamma Knife."),
    ("Huisarts", "**All-rounder.** Sneak + right-click: melee or ranged.\n\n**Full set**: +8 hearts, Resistance, Strength, Speed II, no fall damage.\n\n**Ultimates**: Prescription Pen, Praktijk-PC."),
]),
("ITEMS", "Gear rules", [
    ("Gear rules", "Rarer gear lasts longer. **Legendary** never breaks, and needs **Q** twice to drop.\n\nTwo **trinket** slots and a **backpack** slot sit next to your character. Open the backpack with **B**. All of it drops when you die."),
]),
("RECIPES", "Recipes", [
    ("Your base", "**Spoedbord**: 2 Paper, Red Dye between; 5 Planks as a table below. A screen, 3 wide and 2 high.\n\n**Archiefkast**: Patient File in the middle, 4 Chests around, Iron in the corners. 180 slots."),
    ("Hospital Signs", "**Hospital Sign** x4: 2 Paper, Blue Dye between; 3 Iron below.\n\nHang it from the ceiling or on a wall, then pick the room and an arrow. **Right-click** to change it."),
    ("Components", "**Sterile Steel** x2: 2 Iron, Pill Strip, Coal\n**Medical Fabric** x2: 2 White Wool, Bandage, String\n**Surgical Kit**: 2 Sterile Steel, 2 Bandages, Leather\n**Circuit Board**: 2 Redstone, Gold, Sterile Steel"),
    ("Floors", "**Linoleum** x8: 8 Stone around White, Green, Light Blue or Gray Dye. Also as stairs and slabs.\n\nVery sterile, until the first patient."),
    ("Furniture", "**Kleedkast**: Chest, 2 Medical Fabric above and below, 6 Iron. Swaps your outfit.\n\n**Hospital Bed**: 3 Wool, 3 Iron, 2 Nuggets\n\n**TL Lamp** x4: 3 Iron, Redstone Torch, 2 Glass Panes"),
    ("Old and tired", "**Armchair**: 4 Red Wool, 2 Sticks\n**Rollator**: 2 Iron, 4 Nuggets, Leather\n**Wheelchair**: 3 Iron, 2 Nuggets, Blue Wool\n**Bingo Drum**: 5 Iron Bars, Paper, 2 Sticks\n**Vending Machine**: 5 Iron, 3 Glass Panes, Redstone"),
    ("Student life", "**Doorbells**: 8 Stone Buttons around a Copper Ingot. The whole hospital hears them.\n**Bak Bier**: 3 Bottles, 5 Planks, Red Dye\n**Pizza Boxes**: 6 Paper, 2 Wheat, Beetroot"),
    ("Waiting hall", "**Waiting Room Bench** x4: 4 Wool, 2 Iron. Is a seat for rooms.\n**Ticket Machine**: 2 Red Dye, Paper, 2 Iron\n**Number Display**: 3 Redstone, 4 Nuggets, Glass Pane, Iron\n**Iron Lung**: Hospital Bed, Piston, Glass Pane, 6 Iron"),
    ("For your rooms", "**Magazine Table**: 3 Paper, 3 Planks, 2 Sticks\n**Curtain** x3: 3 Nuggets, 6 Wool\n**Lightbox**: TL Lamp, 2 Glass Panes, 6 Nuggets\n**Microscope**: 4 Iron, Glass Pane, Nugget"),
    ("Fridge and oven", "**Medicine Fridge**: Chest, Copper, 5 Iron, 2 Glass Panes. The Pharmacy needs one. Medication only, 54 slots.\n\n**Microwave**: Furnace, 6 Iron, Glass Pane, Redstone. Not for fish."),
    ("More for rooms", "**Skeleton**: Bone Block, 5 Bones, Iron\n**Organ Scale**: 3 Iron, 2 Nuggets, Redstone, Bowl\n**Inkblot**: Ink Sac, 4 Paper, 4 Sticks\n**Hospital Clock**: Clock, 4 Nuggets"),
    ("Office", "**Office Desk**: 5 Planks, 2 Nuggets\n**Computer**: 4 Nuggets, Glass Pane, Redstone, Iron\n**Rolling Chair**: 4 Wool, 2 Nuggets, Iron. Sneak + right-click: push!\n**Printer**: 4 Iron, 4 Paper, Redstone"),
    ("Waiting area", "**TV**: 3 Iron, 3 Glass Panes, 2 Nuggets, Redstone\n**Aquarium**: 5 Panes, 3 Planks, Tropical Fish\n**Sink**: 3 Iron, Bucket, Nugget\n**Plant**: 3 Green Dye, Stick, Pot"),
    ("Acute care", "**Crash Trolley**: Chest, 2 Red Dye, 4 Nuggets, Redstone\n**Ventilator**: 4 Iron, Glass Pane, 2 Redstone, Leather, Piston\n**Surgical Lamp**: TL Lamp, 2 Glass Panes, Iron, 2 Nuggets, Redstone"),
    ("Scans and spins", "**CT Scanner**: Hospital Bed, 6 Iron, 2 Redstone\n**Lead Aprons**: 3 Iron, 3 Wool, 2 Nuggets\n**Centrifuge**: Minecart, 4 Iron, 2 Nuggets, Glass Pane, Redstone"),
    ("Rounds and lunch", "**Pill Cart**: Chest, 5 Nuggets, 2 Green Dye. Medication only, 27 slots.\n\n**Tray Rack**: 2 Bowls, Planks, 6 Nuggets. Another menu every day. It's fish."),
    ("Handy", "**Coffee**: 2 Cocoa Beans, Sugar, Bottle. Fast hands. Three cups in 5 minutes: the shakes.\n\n**Liggend Vervoer**: Paper, klevertje, Redstone. Takes you home, but not mid-call."),
    ("Trash bin", "**RMA-vat**: Chest, 3 Iron, Yellow Dye.\n\n27 slots for what you don't want any more. Gone at the next **sunrise**, yours until then.\n\nNo Legendary items or full bags."),
]),
("ROOMS", "Rooms", [
    ("Rooms: start", "**Pharmacy**: free bandages, a shop for coffee and medication\n**Waiting Room**: bigger base\n\nLevel **II** brings a colleague or a better effect, **III** the best one."),
    ("Rooms: Kliniek", "**Facturation**: euros\n**Emergency**: better calls\n**Lab**: more study XP\n**Lecture Hall**: enchanting\n**Cafeteria**: free coffee\n**PAAZ**: cures burnout"),
    ("Rooms: bigger", "**ICU**: respawn buffs\n**Operating Room**: healing\n**Radiology**: intruders glow\n**Pathology**: saves call loot\n**Ward**: for the Spreekuur\n\nFrom Netwerk:\n**Helipad**: daily crate"),
]),
("SPREEKUUR", "The Spreekuur", [
    ("Spreekuur", "Real patients, no violence. **Optional**: nobody comes until you open the doors.\n\nAt the desk: **U**, Spreekuur, **Open the doors**.\n\nFrom Stagiair, by day, with a Waiting Room."),
    ("What is it?", "**Right-click** a patient. Ask, listen, or send them for tests. It all costs **patience** (the hearts), and so does waiting.\n\nThen pick a diagnosis. One try, and you need the treatment with you."),
    ("Pay", "**Simple**: €10\n**One test**: €20\n**Rare**: €40\n\nWrong? A bad review. Or a fight.\n\nIn bed at **Emergency**? Urgent, see them first."),
    ("The Ward", "From Regionaal, for the Spreekuur only. Some rare patients stay the night.\n\nNext day: do your **round**. Give them what they need: **€30** and 20 XP.\n\nNo time? They go home."),
]),
("TIERS", "Hospital tiers", [
    ("Hospital tiers", "**Kliniek**: €1.000\n**Regionaal**: €4.000\n**Netwerk**: €12.000 + a tier 7 colleague\n**UZ**: €30.000 + a Professor\n\nPlus items. All your rooms must work first."),
    ("More teams", "**Calls at once** / **new a day**:\nSmaller: 1 / 3\nRegionaal: 2 / 4\nNetwerk: 3 / 5\nUZ: 4 / 6\n\nSplit up? Take or click another call.\nDull calls? Click the **DECT**."),
    ("Who may what", "**Hoofdgeneesheer**: the owner. Everything.\n**Manager**: upgrades, invites.\n**Arts**: builds, takes calls, uses rooms.\n\nMoving? Break the desk: it packs the whole hospital."),
    ("Guards", "**Bewakingsagent**: €500, at the desk (**U**, Guards).\n\nFights monsters inside the border. Outsiders get 10 seconds to leave.\n\nFriends over? See **Settings**."),
    ("Annexes", "Only for a **UZ**: buy a **Bouwvergunning** at the desk, from €5.000.\n\nThe 65×65 blocks around it join your hospital. They must border it, or another annex."),
    ("Rampenplan", "On some days the **Spoedbord** has a goat horn. Click it twice and patients storm your hospital.\n\nKeep them off the **desk**, then convince **Frank Vandenbroucke** to sign your budget."),
]),
("HELPERS", "Helpers and rides", [
    ("Helpers", "One each, for 1 or 2 players. Alone on a **Code Zwart**: all three.\n\n**Co-assistent** €40: fights, may faint\n**Verpleegkundige** €90: heals\n**Ambulancier** €150: tank, from Regionaal"),
    ("Stagiair", "From **ASO / HAIO / ANIOS**, free, at the Spoedbord.\n\nComes on every call with **18 extra stacks**. Right-click for the bag.\n\nFainted? Right-click and stay close."),
    ("The MUG", "**€25** for the team, Code Zwart **€100**. Leaves after 10 seconds with everyone nearby. Sneak to stay behind.\n\nRide home: free.\n**Helipad III**: one free flight a day.\nBoth go to the Nether."),
]),
("WORLD", "Strange things", [
    ("At night", "**Night shift**: patients walk to your base. Kill them for XP.\n\n**Wachtdienst**: after the first week, one player is sometimes on call. No sleep, monsters come. Survive for a big reward."),
    ("Surprise events", "Now and then, by day, something odd happens at your hospital: inspectors, a strike, a lost minister...\n\nRead the chat, or ignore it. Nothing breaks and it passes by itself."),
    ("Also strange", "**★** monsters: rare, big, worth it.\n**★★** in red: run first, loot later.\nNo **potions**: the Pharmacy sells **medication**.\n**PvP** is on, but not between colleagues, unless the owner likes drama."),
]),
("COMMANDS", "Keys and commands", [
    ("Keys", "**Y** class tree, settings\n**U** hospital\n**M** map\n**N** minimap\n**B** backpack\n**L** advancements"),
    ("Commands", "**/medbro** your status\n**/medbro guide** this book\n**/medbro instrument** recipes\n**/medbro border** base edge\n**/medbro top** ranking\n**/call** your call\n**/medbro hospital** invite, accept, leave..."),
]),
]

# ── measuring: a book page is 114 pixels wide and 14 lines high ──
PAGE_W, PAGE_H = 114, 14
W = {c: 6 for c in map(chr, range(33, 127))}
for px, chars in {2: "!',.:;i|", 3: "`l", 4: " I[]t\"()*{}", 5: "<>fk", 7: "@~"}.items():
    for c in chars: W[c] = px

def width(text, bold=False):
    return sum(W.get(c, 6 if ord(c) < 0x2000 or c == "€" else 9) + bold for c in text)

def lines(text, bold=False):
    """How many lines this text takes when Minecraft wraps it at spaces (** toggles bold)."""
    n = 0
    for para in text.split("\n"):
        n += 1
        x = 0
        for word in re.findall(r"\S+\s*", re.sub(r"\[\[\w+\|(.*?)\]\]", r"▶ \1", para)):
            w, b = 0, bold
            for i, part in enumerate(word.rstrip().split("**")):
                if i: b = not b
                w += width(part, b)
            bold = b
            if x and x + w > PAGE_W: n, x = n + 1, 0
            x += w + (4 + bold if word != word.rstrip() else 0)
    return n

def room(title): return PAGE_H - lines(title, True) - 1 - 1   # title, blank line, ..., contents button

def flow(title, text):
    """The text as one page, or as several if it's too long."""
    out, cur = [], []
    for para in text.split("\n"):
        t = title if not out else title + " (cont.)"
        if cur and lines("\n".join(cur + [para])) > room(t):
            out.append((t, "\n".join(cur).strip("\n")))
            cur = []
        if cur or para: cur.append(para)
    out.append((title if not out else title + " (cont.)", "\n".join(cur).strip("\n")))
    for t, b in out:
        if lines(b) > room(t): raise SystemExit(f"Too long for one page, split the paragraph: {t}")
    if len(out) > 1: print("spills onto", len(out), "pages:", title)
    return out

LIVE = 2                  # Guide.java's own pages in front: your next step, your hospital
FIRST = LIVE + 1          # then two contents pages
number = {"NEXT": 1, "CONTENTS": FIRST}
pages, toc = [], []
for part in (STEPS, LOOKUP):
    entries = []
    for key, label, chapter in part:
        number[key] = FIRST + 2 + len(pages)
        entries.append((key, label))
        for title, text in chapter: pages += flow(title, text)
        if width("▶ " + label) > PAGE_W: print("contents label too wide:", label)
    toc.append(entries)

def esc(t): return t.replace("\\", "\\\\").replace('"', '\\"').replace("\n", "\\n")
def link(m):
    if m[1] not in number: raise SystemExit("link to unknown chapter " + m[1])
    return f"[[{number[m[1]]}|{m[2]}]]"
body = ",\n".join(f'            {{"{esc(t)}", "{esc(re.sub(r"\[\[(\w+)\|(.*?)\]\]", link, b))}"}}' for t, b in pages)
consts = "\n".join(f"    static final int {k} = {n};" for k, n in number.items())
def toc_java(entries): return ",\n".join(f'            new Entry("{esc(l)}", {k})' for k, l in entries)

java = f'''package nl.hospimc.world;

/** The text of the guide book. Generated by tools/guide_gen.py: change it there, not here. */
final class GuidePages {{
    private GuidePages() {{}}

    /** A line in the contents. */
    record Entry(String label, int page) {{}}

    // page numbers of the chapters
{consts}

    static final Entry[] STEPS = {{
{toc_java(toc[0])}
    }};

    static final Entry[] LOOK_IT_UP = {{
{toc_java(toc[1])}
    }};

    /** Title and text; **bold**, and [[page|label]] is a link. */
    static final String[][] PAGES = {{
{body}
    }};
}}
'''
if __name__ == "__main__":
    here = os.path.dirname(os.path.abspath(__file__))
    with open(os.path.join(here, "..", "src/main/java/nl/hospimc/world/GuidePages.java"), "w", encoding="utf-8") as f: f.write(java)
    print(len(pages) + FIRST + 1, "pages")
