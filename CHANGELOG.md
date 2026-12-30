# Changelog

What changed in every version of the Med-bro Simulator, newest first. Download the newest one from the [download page](download/README.md).

<!-- The wiki's Download section is built from this file, and its button points to the jar of the first version below:
     download/med-bro-simulator-<version>.jar on main.
     So for a new version: add it on top here, run tools/download_page.py with the final jar, merge, then publish the wiki.
     Use "## <version> (<date>)", then one line per bullet. -->

## 2.3.0 (30 December 2026)

- **Every call has its own building:** 18 new ones, from frituur 't Infarctje and a daycare to a courthouse, a pool and a private clinic with two floors. Most patients and the mini-boss are inside. Like the springkasteel, they go up when you get close and disappear after the call. Without enough flat ground nearby, the call goes on without a building.
- **Man Stuck in a Chimney:** there is a whole house under the chimney now, and De Kerstman comes out of the fireplace.
- **No more Santa hats:** patients don't wear them and the Kerstmuts is gone. One you kept turns into a cookie. De Kerstman keeps his.

## 2.2.1 (30 December 2026)

- **New call: Fall on the Springkasteel** (Groen and Geel, +25% pay). You fight on a real bouncy castle, mostly against toddlers. The mini-boss is Het Feestvarken, who belly flops on you. No Spoedarts needed, so new hospitals get it too.
- **New call: House Call in a Krot** (Oranje, +45% pay). A haunted house where the lights go out every 20 seconds and an extra patient turns up. The mini-boss is Bomma Germaine, dead since 1987, and she wants a kiss.
- **Code Zwart bosses hit the whole room:** every few attacks they jump to a corner, the floor turns red, and 5.5 seconds later everybody in the room gets hit. Only the green circles are safe.
- **The boss room locks:** nobody leaves until the boss is down. Late colleagues can still walk in.
- **Harder Code Zwart:** Number 743, the Barrier and De Giscorrectie ignore 30% of your armor. Patients hit 25% harder in the building site, the car park and on the campus.
- **Patients follow you on Code Zwart:** whoever you leave behind turns up in the room you're in, just as wounded as before.
- **Verpleegkundige** also heals your other helpers.
- **Code Zwart buildings:** nobody can break or place blocks there until your hospital has cleared the building.
- **Praktijk-PC:** the ranged stance throws one floppy disk of 16 damage instead of three of 8.
- **Fire weapons cook the meat:** animals killed with the Diathermy Pen or thrown coffee now drop cooked meat.
- **Fixed on the MS Norovirus:** monsters now come out of the cabins, and the Ship's Cook climbs back on board when he falls off.
- **Fixed in De Mutualiteit:** the stairs to the second floor are no longer half blocked, and a stamp comes after 25 seconds instead of getting stuck at 2.

## 2.2.0 (29 December 2026)

- **Full-size machines:** the MRI Scanner is now 2 wide, 3 deep and 2 high, the Lab Bench and the ICU Monitor are 2 wide and 2 high. Machines that already stand stay small and keep working: break one and place it again for the full size.
- **The Pharmacy needs a Medicine Fridge** instead of an Archiefkast. After updating, put a fridge within 8 blocks of the Medicine Cabinet, or the Pharmacy stops until you do. Its level stays.
- **Medicine Fridge:** 54 slots instead of 18, and a Copper Ingot instead of a Snowball in the recipe.
- **Sixteen new pieces of furniture:** TV, CT Scanner, Computer, Office Desk, Rolling Chair, Ventilator, Surgical Lamp, Crash Trolley, Lead Apron Rack, Centrifuge, Pill Cart, Tray Rack, Printer, Aquarium, Sink and Plastic Plant. All craftable, and no upgrade needs them.
- **Refresh the calls:** the DECT on the Spoedbord swaps the waiting calls for new ones, twice a day per hospital. Code Zwart stays.
- **Rides to the Nether:** the MUG and the helicopter also go to calls in the Nether, for the normal price. To leave before the call is cleared you still need your own portal.
- **Stronger helpers on Code Zwart:** 4 times their normal health and damage (was 3 times), better armor, and the Verpleegkundige heals 3 hearts at a time instead of 2.
- **Understaffed** now goes by who you bring: a helper or colleague who dies or leaves during a Code Zwart no longer makes the patients stronger.
- **Softer axes on Code Zwart:** vindicators and piglin brutes hit about 25 to 30% less hard. The bosses stay the same.
- **Fixed:** clicking a call that a colleague had just taken could take the next one in the row.

## 2.1.4 (29 December 2026)

- **Ten pieces of furniture:** Magazine Table, Privacy Curtain, Lightbox, Microscope, Medicine Fridge, Microwave, Skeleton on a Stand, Organ Scale, Inkblot Painting and Hospital Clock. All craftable, and no upgrade needs them.
- **Morgue Drawer:** now stores 9 stacks.
- **Seven new trinkets:** Kersenpitkussen, Oordopjes, Antigif ampoule, Parkeerkaart Personeel, Vergeten Wattenstaafje, Tweede Paar Handschoenen and the Legendary Trouwring uit de Buik. They drop on calls like the others.
- **Tougher Oranje and Rood mini-bosses for tier 5 and up:** +50% health, +25% damage, and 60% more health per extra colleague instead of 25%. Teams below tier 5 get the same mini-bosses as before.
- **The Medical Director and the CEO of the Private Clinic** no longer run away: they stay and fight.
- **Code Zwart is harder:** Number 743 and the Barrier hit 50% harder, the Ship's Cook and De Giscorrectie 30%, the Clerk of Loket 4 a little. Patients in the building site, the car park and on the campus hit 25% harder. Below half health the bosses use their special attack twice as often. Being short of hands now adds 5% damage per person instead of 30%.
- **The Barrier** lets in Traffic Wardens, Wheel Clampers and Double-Parked Visitors every 15 seconds, one for every player there.
- **Poison and Wither:** the special attack of every Rood and Code Zwart boss now also gives Poison II (6 seconds) or Wither II (5 seconds).
- **One Code Zwart a day** for every hospital. A UZ no longer gets a second one.
- **Facturation:** also buys Epic gear (€50, or €25 for the cheaper pieces) and backpacks (€1 to €50, only when empty).
- **Surgeon set:** the full set now gives 40% less knockback.
- **Fixed:** mini-bosses and hostile mobs no longer hurt each other. A stray arrow used to make a boss turn round and fight its own patients.
- **Fixed:** menu icons no longer show the item's own rarity, abilities and stats.

## 2.1.3 (29 December 2026)

- **Red ★★ Therapy-Resistant monsters:** very rare (1 in 400), at night or underground. They have 5x the health, deal double damage and drop better loot.
- **More calls a day for bigger hospitals:** 4 for a Regionaal Ziekenhuis, 5 for a Ziekenhuisnetwerk and 6 for a UZ. It was 3 for everyone.
- **Fixed:** patients sit in their chair instead of floating above it.
- **Fixed:** only the big rare ★ slime gives the ★ loot and XP, not every small slime it splits into.

## 2.1.2 (29 December 2026)

- **A second Legendary for every class:** Da Vinci Arm (Chirurg), Crash Cart (Anesthesist), Fecal Transplant (Internist), Gamma Knife (Radioloog) and Praktijk-PC (Huisarts). Craft them, or get them from Code Zwart bosses.
- **Leerstoel:** Professors get a third sub-specialty, free to claim at the Study Desk.
- **Professor exam:** after his third sample he divides by zero, stands still for 5 seconds and takes double damage. You now have 10 minutes.
- **Calls:** Pharma Reps and ambulance chasers leave once the mini-boss is down, and no new ones come. With "Lawyers on Site", the chasers join the mini-boss fight instead.
- **Rare ★ monsters:** their names show through walls again.
- **Potions switch** for operators, in the admin menu under Settings, World. Off by default.
- **Fixed:** on a Burns Unit Overflow call, the small magma cubes from a split big one keep the call's extra health, damage and armor.

## 2.1.1 (28 December 2026)

- **Several calls at once:** a Regionaal Ziekenhuis can run 2 calls, a Ziekenhuisnetwerk 3 and a UZ 4. Each player is on one call at a time, and can join or switch at the Spoedbord.
- **Boss message:** only players in the call zone see it on their screen. Teammates elsewhere read the new objectives in the chat.
- **Amputation Saw spin:** right-click deals 5 damage and bleeding to every enemy within 4 blocks.

## 2.1.0 (28 December 2026)

- **RMA-vat:** a trash bin with 27 slots that empties at sunrise. It refuses Legendary items and bags that aren't empty.
- **Selling armor:** Facturation buys the mod's own armor up to Rare, for €1 to €20. It counts towards the €100 a day.
- **Staff noises:** the hospital owner can set the staff to Quiet (press U, then Settings).
- **Desk storage:** free deliveries stop at 64 bandages, pill strips and coffees, and 16 adrenaline shots. Bandages, pill strips and coffee now stack to 64.
- **Fixed:** Huisarts weapons can switch between melee and ranged while they recharge.
- **Fixed:** the Boron & Boulpaep always does full damage, no longer hurts your own horse, and its splash leaves villagers alone.

## 2.0.0 (28 December 2026)

- **Spreekuur:** see patients in your own hospital, without fighting. Ask, listen, test, and pick a diagnosis. Completely optional.
- **Surprise events:** six odd things that can happen at your hospital now and then, like an inspection or a strike.
- **Admin menu** for operators, with `/medbro admin` or the Admin button in the Y menu.
- **Buy iron, gold and diamonds** at Facturation, with a limit per day.
- **Boekhouder:** a new face behind the Billing Counter at level II. All department NPCs now look at you instead of the wall.
- **Waiting Room:** the Ticket Machine is its new room block, and the benches are craftable seats.
- **Blackboards** next to each other join into one big board. The Lecture Hall now needs one instead of a lectern.
- **Calls** are spread out over the map instead of coming up in the same spot.
- **Fixed:** rare ★ monsters no longer suffocate in low caves.

## 1.9.0 (27 December 2026)

- **Four new Code Zwart buildings**, each with its own steps and boss: the ferry MS Norovirus, De Mutualiteit in the Nether, the hospital car park and the UHasselt.
- **Code Zwart only happens in our own five buildings.** They stay locked until you have a call there. Clear one and your whole hospital can walk in for good.
- **Code Zwart is now for a team of three**, or one doctor with three helpers. Helpers are much stronger there.
- **Six special calls:** Anatomy Night, Diving Club Party, Pharma Congress, Private Clinic, Burns Unit Overflow and Closed Ward Open Day.
- **Three places to explore without a call:** Studentenkot, Rusthuis Avondrood and the Wachtzaal in the outer End.
- **Furniture:** a blackboard, hand gel, vending machine, wheelchair, doorbells, Bak Bier, pizza boxes and more.
- **Chirurg:** in the full Surgeon set, a charged hit on a bleeding monster heals you.
- **Room blocks** find the blocks they need up to 8 blocks away, instead of 5.
- **Pressure plates** open the SPOED and Hospital Doors for staff.
- **New advancements** for the buildings and places.

## 1.8.3 (27 December 2026)

- **Loot chest:** a call's mini-boss leaves its loot in a chest. Six rich bosses also drop vanilla loot, like diamonds or golden apples.
- **Career XP for calls:** for every patient, and for the whole team when the mini-boss is down.
- **Finishing a call:** the first one home finishes it for everyone. Moving now cancels the free ride home.
- **Running calls** show at the top right for every colleague in the hospital.
- **Switch your sub-specialty** at the Study Desk for €500.
- **Hospital protection:** fire, Withers and endermen can't destroy or take blocks in your hospital, and creepers can't either when you play with Lithium.
- **Sell medication and trinkets** at Facturation, up to Rare.
- **Tier 4 weapons** keep working at every higher tier.
- **Sweeping Rounds:** a Lecture Hall course that makes melee weapons hit several enemies.
- **Boron & Boulpaep:** 9 splash damage to enemies within 3 blocks.
- **Calmer night shifts**, and an operator setting to keep patients from appearing in the light.
- **Archiefkast** sorts by item type, and the minimap shows your height.
- **Fixed:** the ride to a call on the Spoedbord works again.

## 1.8.2 (26 December 2026)

- **All class weapons hit much harder**, and bosses are tougher to match.
- **Healing medicine:** hostile monsters sometimes drop Dafalgan or Baxter.
- **Orgaankoelbox** is craftable.
- **Boron & Boulpaep:** 18 damage instead of 12.
- **Fixed:** the floor under desks is no longer see-through with some modpacks.

## 1.8.1 (26 December 2026)

- **Bouwvergunning:** a UZ can buy this block to add annexes and grow its border.
- **Everyone can open a praktijk**, whatever their rank.
- **Kind & Gezin** is the new name for Tropische geneeskunde, and gives an extra heart instead of fire resistance.
- **Helipad:** no longer needs a lightning rod.
- **Fixed:** the repeating "stopped working" message about rooms.

## 1.8.0 (24 December 2026)

- **Kerstwacht:** the Christmas event, from 24 December to 6 January.
- **Stagiair:** a student who follows you on calls and carries your loot.
- **Rampenplan:** a siege on your own hospital, with Frank Vandenbroucke as the boss.
- **Jessa Ziekenhuis bouwwerf:** a new building with its own Code Zwart call.
- **Ten small places** to find in the overworld.
- **Free ride home** after a cleared call.
- **Fixed:** department staff stay in their room instead of on the roof.

## 1.7.1 (23 December 2026)

- **Fixed:** the Exam Pencil and the Tongue Depressor no longer share a recipe with torches and wooden shovels.

## 1.7.0 (23 December 2026)

- **Real models** for all desks and room blocks. You can sit on the waiting bench.
- **Spoedbord** is a big screen that shows live calls.
- **Security guards** fight monsters and warn outsiders.
- **Explosions** no longer break blocks inside your hospital.
- **Doors** close by themselves and push monsters out.
- **Building:** linoleum floors, Kleedkast, Hospital Bed, TL Lamps and hospital signs.
- **Maps** remember the land you've explored.

## 1.6.0 (23 December 2026)

- **Two new Lecture Hall courses:** Evidence-Based Damage for weapons, up to V, and Protection for armor, up to III.
- **Exams:** only you can hurt your examiner. Friends and pets can't do it for you.
- **Internist and Anesthesist** got stronger.
- **Survival Guide** and wiki rewritten.

## 1.5.0 (23 December 2026)

- **Med-bro Survival Guide:** the in-game book now tells you what to do next.
- **Advancements:** the mod has its own tab, with 51 of them.
- **Supply crates** in three rarities, hidden in structures. You can't craft them anymore.
- **Receptionist:** stands behind the desk, with a name and look you pick, and buys klevertjes in every hospital.
- **New gear:** Epic weapons and armor for ASO, HAIO and ANIOS, the Dialysis Filter, Wachtbroek and Loopgips. Rare tier 5 weapons are stronger.
- **Sell old weapons** at Facturation.
- **Wachtdienst** comes half as often, never in the first 7 nights, and is a lighter fight.
- **Clearer descriptions** on all weapons and armor.

## 1.4.0 (23 December 2026)

- **MUG ride** to a call, and a free helicopter once a day with a level III Helipad.
- **Bosses:** all of them have their own look, and a special attack that you can see coming and dodge.

## 1.3.0 (22 December 2026)

- **Helpers:** hire a Co-assistent, Verpleegkundige or Ambulancier for a call when you're with one or two.
- **Hospital kas:** a shared pot of euros for tiers and rooms.
- **Doors:** SPOED, Hospital and Entrance Doors that only open for your staff.
- **Apotheker** in the Pharmacy, and a look of their own for all department staff.
- **Prices and call unlocks** of the hospital tiers rebalanced.

## 1.2.0 (22 December 2026)

- **Boron & Boulpaep** is Legendary, very rare and stronger, and confuses everyone around the target.
- **Anesthesist** hits harder, and the Huisarts is retuned.
- **Hospital settings** in the U menu, such as who can take calls and an intruder alert.
- **Fixed:** thrown weapons and darts now hurt other players.

## 1.1.1 (22 December 2026)

- **Huisarts and Radioloog** balanced for duels.

## 1.1.0 (22 December 2026)

- **Calls grow with your team:** more colleagues means more patients.
- **Hand over your hospital** to a colleague.
- **Settings button** in the Y menu.
- **Reset commands** for operators.

## 1.0.1 (22 December 2026)

- **Sub-specialties** rebalanced, so each one is a useful first pick.
- **Fellowship:** a second sub-specialty from tier 6.

## 1.0.0 (22 December 2026)

- **The first full version:** careers with boss fight exams, hospitals with rooms, calls, class weapons and armor, trinkets, backpacks and a map.
- **Rarity and durability** for all gear, with repairs on an anvil.
- **PAAZ and burnout**, hospital roles, and Lecture Hall enchanting.
