import os
# Generates nl/hospimc/world/Guide.java from the page list below.
pages = [
("Basics", "You are a doctor in training. Go out, gather medical resources and bring them home.\n\nWhatever you carry is **lost when you die** (extraction!). Only resources you study at a **Study Desk** count."),
("First steps", "1. Craft a **Study Desk**: Book over 5 Planks.\n2. Loot, study, take exams.\n3. Join a hospital: any tier can, after a **/medbro hospital invite**."),
("Own praktijk", "Only **tier 5** (specialist or huisarts) can open their own praktijk. Craft a **Reception Desk** (3 White Wool / Planks-Bandage-Planks / 3 Planks), place it, **right-click** and say **Yes**."),
("Career ladder", "**Tier 0 Aspirant**: start\n**Tier 1 Student**: 100 XP\n**Tier 2 Stagiair**: 350 XP\n**Tier 3 Co-assistent**: 900 XP + own a White Coat\n**Tier 4 ASO / HAIO**: 2000 XP + Training Position\n**Tier 4 ANIOS**: 1500 XP"),
("Career ladder 2", "**Tier 5** (4500 XP + RIZIV Number):\n- From ASO: **Chirurg**, **Anesthesist**, **Internist** or **Radioloog**\n- From HAIO: **Huisarts**\n\nANIOS can still become ASO or HAIO later."),
("Endgame ranks", "**Tier 6** (9000 XP): **Staflid** (specialists) or **Praktijkhouder** (huisarts): 2nd sub-specialty slot.\n**Tier 7** (16000 XP): **Diensthoofd** or **Kringvoorzitter**: your hospital can become a **Ziekenhuisnetwerk**.\n**Tier 8** (30000 XP + own a De Boron + PhD): **Professor** of your own class: a **UZ**."),
("PhD", "From **ASO / HAIO / ANIOS**: the **PhD** button on a Study Desk.\n1. Write **3 papers** (6 Blood Samples + 2 Patient Files each). Often **Reviewer 2** shows up: beat them.\n2. **Defense**: beat a jury of 3 at once.\nWhile enrolled: PhD salary, **-30%** euros."),
("PhD 2", "Reward: **Dr.** before your name, **+2 hearts**, **+5% study XP**.\n\n**Professor needs a PhD.**"),
("Professor", "The final exam: **The Author of the Boron & Boulpaep**. 450 HP, pop quizzes, multiple choice questions, and a second edition at 25%.\n\nPass: your hospital can become a UZ, a free Lecture Podium, and eternal glory.\nYou keep your class's instruments and armor."),
("Het Dossier", "Press **Y** (or `/medbro menu`) for **Het Dossier**: class tree and sub-specialties.\nPress **U** (or `/medbro hospital`) for the **hospital menu**: upgrades and members.\n\nLook anywhere, but **unlock** at a desk: exams and perks at your **Study Desk**, hospital upgrades at your **Reception Desk**."),
("Sub-specialties", "As a **specialist** or **Huisarts**, claim **one** sub-specialty in the Dossier's 🩺 tab (at your Study Desk). Staflid/Praktijkhouder get a **2nd slot**.\n\nE.g. **NKO**: monsters glow. **Cardiologie**: +2 hearts. **Stagemeester**: +20% study XP."),
("Exams", "Open a Study Desk and click an exam button in the bottom row.\n\nAn **examiner** spawns: beat them within **5 minutes** (6 to 8 for the endgame exams). Die, leave or run out of time and you fail, but you keep your key items."),
("Examiners", "**Proctor** (Student): 35 HP.\n**Professor of Anatomy** (Stagiair): a fast skeleton, 55 HP.\n**Clinical Skills Examiner** (Co-assistent): 70 HP.\n**Head of Department** (tier 4): 110 HP, calls junior residents on the DECT.\n**RIZIV Board Examiner** (tier 5): 170 HP, wither, speeds up at half health."),
("XP", "XP is lifetime: promoting never spends it.\n\nStudy bonuses: **+25/40/60%** Lab I/II/III, **+10%** Lab Technician, **+5%** Ziekenhuisnetwerk, **+10%** UZ, **+10%** White Coat set.\n\nTier 1 gives **+1 heart** and **+0.5** melee damage; after that your strength is your gear."),
("Switching class", "Tier 4 and 5 can retrain to another class of their own tier at the Study Desk (bottom right), **no exam**.\n\n**Tier 4**: 6 Patient Files.\n**Tier 5**: 1 Training Position + 6 Patient Files.\nYou need the XP of the new class."),
("Classes: tier 1-3", "**Student**: Reflex Hammer (knockback) or Tongue Depressor (fast).\n**Stagiair**: Stethoscope, players and monsters within 20 blocks glow for 10s.\n**Co-assistent**: Syringe, poison and heals."),
("Classes: tier 4", "**ASO**: Suture Needle, best duelist, self-heal.\n**HAIO**: Blood Pressure Cuff, heavy slowness, cures.\n**ANIOS**: DECT, 15s burst of Speed, Strength and Haste, then burnout."),
("Surgeon", "**Specialist Heelkunde = DAMAGE.**\n**Scalpel**: throw it, it comes back.\n**Bone Saw**: breaks shields.\n**Surgical Scissors**: throw a fan of 3 blades (Shears + Sterile Steel + Bandage = 4).\n**Set**: +6 hearts, Strength I, Haste II, every hit makes the target bleed."),
("Internist", "**Specialist Interne = TANK.**\n**Defibrillator**: shock everyone around you, heals your team.\n**Endoscope**: pulls an enemy to you and drains them.\n**Set**: +3 hearts, Resistance I, immune to poison, bleeding and infection, hard to knock back."),
("Huisarts", "**Huisarts = THIEF.**\n**Doctor's Bag**: invisible speed dash.\n**Prescription Pad**: enemies get Weakness and Slowness.\n**Set**: +8 hearts, Resistance I, Speed II, Jump Boost, no fall damage, +3 damage from behind."),
("Instruments", "You **craft** every instrument (only the Exam Pencil is in the starter kit). Each has a tier: Common, Uncommon, Rare, Epic or Legendary (the ultimates). They only work for their class.\n\n**Left-click**: hit (some have an on-hit effect).\n**Right-click**: ability with a cooldown.\nThe tooltip tells you everything.\n\nRecipes: **/medbro instrument**"),
("Recipes 1", "All shapeless.\n**Exam Pencil**: Stick, Coal\n**Tongue Depressor**: 2 Sticks, Planks\n**Reflex Hammer**: Iron Ingot, Slime Ball, Stick\n**Stethoscope**: 2 Iron, 2 String, Copper Ingot\n**Syringe**: Sterile Steel, Glass Bottle, Pill Strip, Blood Sample"),
("Recipes 2", "**Suture Needle**: 2 Sterile Steel, Diamond, String, Bandage\n**BP Cuff**: 2 Medical Fabric, Diamond, Sterile Steel\n**DECT**: Circuit Board, Diamond, 2 Iron"),
("Recipes 3", "Tier 5: each needs **2 Diamonds + a Patient File** plus:\n**Defibrillator**: 2 Circuit Boards, 2 Copper\n**Oxygen Tank**: 2 Iron Blocks, 2 Sterile Steel\n**Scalpel**: Surgical Kit, 2 Sterile Steel\n**Bone Saw**: same + Bone Block"),
("Recipes 4", "**Doctor's Bag**: 3 Leather, Medical Fabric, Surgical Kit\n**Prescription Pad**: 3 Paper, Book, Ink Sac\n**Scissors** (x4): Shears, Sterile Steel, Bandage"),
("Throwables", "Everyone can throw:\n\n**Hospital Badge**: shuriken, 3 dmg. Iron Ingot + Paper + String = 8.\n\n**Boron & Boulpaep 4th edition** (Epic, very rare): 8 dmg + nausea, slowness, weakness. Stays in your inventory, 5s cooldown. Not craftable: only drops from mobs (1 in 400), good chests and supply crates."),
("Shields", "**Clipboard**: cheap shield for everyone (Planks, Iron Nugget, Paper). Blocks melee fully, projectiles by half.\n**Lead X-ray Shield**: Sterile Steel, Iron Block, Medical Fabric. Blocks everything, and projectiles from almost any side."),
("Shields 2", "**Bedpan Buckler** (Rare): 5 Iron + Bandage. Instant block, loud CLANG.\n**Spoed Swing Door** (Epic): 4 Iron Doors, 4 Sterile Steel, Circuit Board. Blocks from the front and sides.\n**Full Coverage insurance** (Legendary): 4 Klevertjes, 4 Patient Files, Netherite Ingot. Blocks from every side, never breaks."),
("Ultimates", "Five **Legendary** ultimate weapons, **one per final class**. Very expensive:\n2 Netherite Ingots, 2 RIZIV Numbers, 1 Training Position, 2 Patient Files, plus the weapon's own items.\nYou **drop them when you die**! Dropping one with **Q** takes two presses."),
("Ultimates 2", "**Huisarts: Prescription Pen** (+Sterile Steel, Ink Sac): fast, +3 from behind, heals you with every hit (lifesteal).\n**Surgeon: Amputation Saw** (+Surgical Kit, Bone Block): huge hits, Bleeding II, breaks shields.\n**Radioloog: MRI Magnet** (+Circuit Board, Lodestone): a piercing pulse that yanks enemies to you."),
("Class mechanics", "**Huisarts**: sneak + right-click flips Doctor's Bag / Pen between melee and ranged; ranged right-click throws.\n**Chirurg**: precision cuts (jump crit or 25%) deal bonus damage; bleeding stacks.\n**Anesthesist**: fully charged hits slow and weaken."),
("Class mechanics 2", "**Internist**: life-steal on every hit, team buffs.\n**Radioloog**: X-ray beams pierce every enemy in a line. Sneak + right-click: fluoroscopy, enemies glow through walls for 10s.\n\nNew: **Laryngoscope** (Anesthesist), **Portable X-ray Gun** (Radioloog)."),
("Ultimates 3", "Also Legendary:\n**Anesthesist: Propofol Pump** (+Circuit Board, Milk Bucket): heavy hits put people under; induction slows everyone around you.\n**Internist: Transfusion Bag** (+Blood Sample, Medical Fabric): drains HP from everyone near you."),
("New sets", "**Anesthesia set** (Anesthesist, Diamonds + Pill Strips): +2 hearts, Resistance I, immune to slowness and weakness.\n**Lead apron set** (Radioloog, Diamonds + Iron Blocks): +6 hearts, Resistance I, Night Vision, Speed I, beams +3 damage."),
("Trinkets", "Two **trinket slots** and a **backpack slot** sit right next to your character in the inventory.\n\nTrinkets give a small bonus (Common to Legendary). Patients on calls sometimes drop one; bosses almost always do. Legendary only on Code Zwart."),
("Backpacks", "Wear a backpack, open it with **B** or **/rugzak**.\n**Eastpak** (9 slots): Pharmacy €40 or craft it.\n**Orgaankoelbox** (18) and **MUG-rugzak** (27): call bosses.\nYou die, the full bag drops. Invoices inside still get filed at home."),
("Resources", "**Bandage**: 2 XP\n**Pill Strip**: 3\n**Blood Sample**: 5 (mobs)\n**ECTS**: 10\n**Textbook**: 15\n**Adrenaline**: 20\n**Patient File**: 25 (patients, player kills, rare mobs)\n\nKey items: **Training Position**, **RIZIV Number**, **White Coat**."),
("Where to loot", "Chests in structures (temples, ancient cities, end cities, bastions, trial chambers...), hostile mobs, patients and supply crates.\n\n**Supply Crate**: Chest + 2 Bandages + Pill Strip + ECTS. Place and open it."),
("Patients", "Sick villagers glow. A **Stagiair+** diagnoses them with the Stethoscope; anyone cures them with the right item for **2 Patient Files**."),
("Burnout", "Every call adds **25** burnout. It fades by **4 per minute** while you're not on a call or wachtdienst.\nFrom **45 / 70 / 90** you get Burnout I / II / III: slower, softer hits.\n\nCure: rest, sleep, or the PAAZ couch."),
("Coffee", "**Hospital Coffee**: 2 Cocoa + Sugar + Bottle. Speed + Haste, and weapon abilities recharge 20% faster.\nA third cup within 5 minutes gives you **the shakes**."),
("Your hospital", "Right-click a new Reception Desk to open your praktijk: it is **bound to you** and claims an area. Only you and your members can build there; members get regeneration inside.\n\n**Right-click the desk**: the hospital menu."),
("Colleagues", "**/medbro hospital invite <player>**: invite (owner, manager).\n**/medbro hospital accept** / **decline**\n**/medbro hospital kick <player>**\n**/medbro hospital leave**\n**/medbro hospital info**: who works here."),
("Hospital roles", "**Hoofdgeneesheer** (owner): everything. Only they hand out roles, fire managers, rename the hospital or move the desk.\n**Ziekenhuismanager**: buys upgrades, hires staff, invites people, fires Artsen.\n**Arts**: builds, takes calls, uses rooms, shops and storage. Everyone starts here.\n\nThe owner picks roles in the **Members** tab."),
("Base border", "Click **Show base border** in the desk menu (or type **/medbro border**) to see your base edge as particles for 30 seconds.\nWalking in or out of a base shows a short message; **/medbro messages** turns that off."),
("Hospital money", "Everything in the hospital is paid in **euros** from the wallet of whoever clicks, plus items from the desk storage. No hospital XP: the board only cares about money."),
("Hospital name", "Rename the desk in an anvil before placing it (free), or click **Rename** in the hospital menu (€150). The tier is the prefix: Kliniek X, UZ X."),
("Hospital tiers", "**Praktijk**: start\n**Kliniek**: €1.000\n**Regionaal**: €4.000\n**Ziekenhuisnetwerk**: €9.000, a tier-7 member\n**UZ**: €20.000, RIZIV, a Professor\nPlus items from the storage."),
("Tier rule", "To upgrade, **every room of your current tier** must be built and working, and older rooms at **level II** (Regionaal and up).\n\nHigher tier: bigger base, more staff, more rooms."),
("Room levels", "Rooms go **I → II → III**: click a working room at the desk. You pay euros, the storage pays items.\n**II**: the department doctor moves in, stronger effect.\n**III**: signature feature; needs a huisarts or specialist."),
("Storage", "The **desk storage** (📦 in the hospital menu) only takes **hospital-upgrade items**: what tiers, rooms, staff and vaccines cost, and room blocks.\n\nEverything else: an **Archiefkast** (4 Iron, 4 Chests, Patient File): 180 shared slots in 4 drawers, members only."),
("Archiefkast", "Place it **inside your hospital**. Flip drawers with the arrows, **sort** with the hopper, shift-click fills the other drawers.\n\nBreak it to move it: everything stays packed inside the item."),
("Moving", "Only the **owner** can break the desk: you get a **Packed Reception Desk** with the storage inside. Place it anywhere: the same hospital reopens, everything kept."),
("Rooms", "Buy a room in the desk: you get its **room block**. Place it in your base. It only works with the blocks it needs **within 5 blocks**. Right-click it to see what is missing."),
("Praktijk rooms", "**Pharmacy**: 2 chests. Free bandages.\n**Waiting Room**: 4 stairs, flower pot. Bigger base."),
("Kliniek rooms", "**Cafeteria**: smoker, 2 stairs. Free coffee.\n**Lab**: brewing stand, cauldron. +25% XP, vaccines.\n**Emergency**: bed, IV drip, bell. More XP on wachtdienst. II: Spoedarts, III: Oranje/Rood/Code Zwart.\n**Facturation department**: barrel, cartography table. Billing counter (see Shops).\n**Lecture Hall**: 8 stairs, lectern. +10% study XP. II and III: Bijscholing."),
("PAAZ", "Psychiatry, for doctors. After the Waiting Room, from Kliniek. Needs 2 bookshelves, stairs, flower pot.\n**I**: lie on the couch, burnout gone.\n**II**: the Psychiater: €50 for a random diagnosis (small buff, 10 min).\n**III**: choose your diagnosis."),
("Regionaal rooms", "**ICU**: 2 beds, IV drip. Respawn in your base buffed.\n**Operating Room**: IV drip, 2 lanterns. Regeneration II at home.\n**Radiology**: 3 iron blocks, redstone lamp. Intruders glow, you get warned."),
("Netwerk rooms", "**Helipad**: 8 smooth stone slabs, lightning rod. A Supply Crate once a day, when the first member clocks in (walks into the hospital)."),
("Bijscholing", "Lecture Hall **II**: right-click the podium, pick your mod gear, pick a course. It costs euros and Minecraft XP levels.\n**III**: higher levels, Mending and Looting.\n\nNo other way to enchant mod gear."),
("Euros", "XP is progress, never spent. Euros are what you spend.\nZombies drop **Mutualiteit klevertjes**. Carried loot is lost when you die, so bring it home and cash it in at the Facturation department. The wallet itself is safe."),
("Ereloonsupplement", "Huisartsen get **+15%** and specialists **+25%** on every trade-in. Everyone else is geconventioneerd: official tariff only."),
("Medication", "No potions here: brewing stands are closed. Buy medication at the Pharmacy. Found potions turn into medication."),
("Taken medication", "Dafalgan: regen\nBaxter: heal\nRilatine: speed\nTestosterongel: strength\nImodium: fire res.\nVentolin: water breathing\nOogdruppels: night vision\nPlacebo: invisible\nCafeïne: jump\nValium: slow fall"),
("Thrown medication", "Throw these at someone.\nXanax: slowness\nStatines: weakness\nLavement: damage\nVervallen Dafalgan: poison (witches only)"),
("Shops", "Click an offer in the room block. Paid from your wallet.\n**Pharmacy** (any time):\n2 Coffee: €3\n8 Badges: €6\n4 Scissors: €16"),
("Terugbetaling", "Click: 1 batch. Shift: all.\n1 Klevertje: €3\n16 Rotten Flesh: €2\n1 Iron: €3\n1 Gold: €10\n1 Emerald: €15\n1 Diamond: €30\n1 Boron: €1 (used)"),
("Facturation prices", "8 purchases per in-game day per hospital (12 / 16 at level II / III).\n4 Bandages: €10\n3 Pill Strips: €10\n2 Blood Samples: €10\n1 ECTS: €20\n1 Adrenaline: €30\n2 Textbooks: €30\n1 Patient File: €60\n1 Training Position: €240 + 4 Patient Files\nRIZIV Numbers are never sold."),
("Staff", "**Nurse** (Pharmacy): Regeneration II.\n**Barista** (Cafeteria): +2 coffee.\n**Lab Technician** (Lab): +10% XP.\n**Paramedic** (Emergency): regen on wachtdienst.\n**Security** (desk): a golem that fights intruders."),
("IV drip", "Two-block-tall drip stand (needs free space above). Everyone within 3 blocks gets **Regeneration I**, friend or foe. Several rooms need one."),
("Armor ladder", "**Aspirant**: Hoodie, Jeans, Student Pass (Speed I).\n**Student**: Scrubs (XP items fly to you).\n**Stagiair+**: Name Badge, White Coat, Clogs (+10% XP).\n**Tier 4**: Reinforced Coat (faster cooldowns)."),
("Odd armor", "No set, no class lock, one small bonus each:\n**Neusmasker**: none\n**Wellies**: faster in water\n**Steunkousen**: +5% speed\n**Halskraag**: less knockback\n**Heupbeschermer**: half fall damage\n**Covid Suit**: no infection\n\nThe last two only drop from call bosses and supply crates."),
("Durability", "Rarer gear lasts longer. **Legendary** gear and the **Boron** never break.\n\nRepair the rest on an **anvil** for Minecraft XP levels. The tooltip tells you with what."),
("Specialist sets", "Each set is locked to its own class:\n**Surgeon set**: Heelkunde.\n**Medicine consultant set**: Interne.\n**Huisarts set**: Huisarts.\n\nRecipes: diamond armor shapes with a **Surgical Kit**, **Medical Fabric** or **Textbook** in the middle."),
("Class strengths", "Your class's real strength is its **full armor set**:\n**Surgeon**: damage + bleed.\n**Internist**: tank.\n**Huisarts**: speed thief.\n**Anesthesist**: bruiser.\n**Radioloog**: ranged.\nEach class also has its own instruments and its own ultimate."),
("Crafting tree", "**Sterile Steel** x2: 2 Iron + Pill Strip + Coal\n**Medical Fabric** x2: 2 White Wool + Bandage + String\n**Surgical Kit**: 2 Sterile Steel + 2 Bandages + Leather\n**Circuit Board**: 2 Redstone + Gold + Sterile Steel"),
("Crafting tree 2", "**Surgical Kit**: surgeon set, Operating Room, Amputation Saw\n**Medical Fabric**: Reinforced Coat, medicine consultant set, Lead Shield\n**Circuit Board**: ICU, Radiology, Helipad, MRI Magnet\n**Sterile Steel**: scissors, Lead Shield, Helipad, Prescription Pen"),
("Loot only", "XP resources and key items (**Training Position**, **RIZIV Number**) can't be crafted, so nobody can farm XP at a crafting table."),
("Night shift", "Every night, delirious patients march on the bases of players who are home, in waves.\n\nAt dawn: **10 XP** per patient you killed (max 80), **+30** if you didn't die."),
("Wachtdienst", "Some nights one player has **wachtdienst**: no sleeping, so the night can't be skipped. Extra monsters come for them in waves. A red bar and a ringing DECT remind them.\n\n**+10 XP** per kill, **+75 XP**, 2 coffees and a Patient File for surviving until dawn. Friends can help!"),
("Hostile mobs", "Every monster has a hospital name: Delirious Patient, Code Red, Quack Doctor...\n\n**Rare variants** (gold star, bigger) drop Patient Files and sometimes a Training Position or RIZIV Number."),
("Pandemic", "An admin can start the **pandemic** finale. Infected players lose hearts and cough on others.\n\nCure: click the vaccine button on a working **Lab Bench**. First to do it gets +300 XP."),
("PvP", "PvP is on. A kill drops the victim's **Patient Files**; tier 4+ victims may drop a Training Position.\n\nKill an enemy in their own base and you **wreck one of their rooms**."),
("Commands", "**/medbro**: your status\n**/medbro guide**: this book\n**/medbro hud**: toggle the bar\n**/medbro border**: show the base edge\n**/medbro messages**: base enter/leave messages on/off\n**/medbro instrument**: instrument recipes\n**/medbro top**: leaderboard\n\nGood luck, doctor!"),
]
import textwrap
W, H = 20, 14   # about 20 characters per line, 14 lines per page
HW = 15
CH = [("Basics","Basics"),("Het Dossier","Het Dossier (menu)"),("Career ladder","Career ladder"),("Exams","Exams and XP"),("Switching class","Switching class"),
      ("Classes: tier 1-3","Classes"),("Instruments","Instruments"),("Ultimates","Ultimate weapons"),("Trinkets","Trinkets, backpacks"),("Resources","Resources & loot"),
      ("Patients","Patients, coffee"),("Your hospital","Your hospital"),("Rooms","Rooms and staff"),("Armor ladder","Armor"),("Crafting tree","Crafting"),
      ("Night shift","Nights & wacht"),("Hostile mobs","Hostile mobs"),("Pandemic","Pandemic"),("PvP","PvP and commands")]
def est(paras): return sum(max(1, len(textwrap.wrap(p.replace('**', ''), W))) for p in paras)
def room(head): return H - len(textwrap.wrap(head, HW)) - 1 - 2   # header, blank, body, blank, back button
flowed = []
for h, b in pages:
    first = True
    def hd(): return h if first else h + " (cont.)"
    cur = []
    for p in b.split("\n"):
        if est(cur + [p]) <= room(hd()):
            cur.append(p); continue
        while cur and cur[-1] == "": cur.pop()
        if cur:
            flowed.append((hd(), "\n".join(cur))); first = False; cur = []
        if p == "": continue
        words = p.split(" "); line = ""
        while words and est([(line + " " + words[0]).strip()]) <= room(hd()):
            line = (line + " " + words.pop(0)).strip()
        if words:
            flowed.append((hd(), line)); first = False
            cur = [" ".join(words)]
        else:
            cur = [line]
    while cur and cur[-1] == "": cur.pop()
    if cur: flowed.append((hd(), "\n".join(cur)))
PER_TOC = H - 3   # title, blank, entries, last line hint
toc_pages = -(-len(CH) // PER_TOC)
toc = []
for key, label in CH:
    idx = next(i for i, (hh, _) in enumerate(flowed) if hh == key)
    toc.append((label, idx + 1 + toc_pages))
for label, pg in toc:
    if len(label) + 4 > W + 3: print("TOC LONG", label)
def esc(t): return t.replace("\\","\\\\").replace('"','\\"').replace("\n","\\n")
lines=",\n".join(f'            new String[]{{"{esc(h)}", "{esc(b)}"}}' for h,b in flowed)
tocl=",\n".join(f'            new Object[]{{"{esc(l)}", {p}}}' for l,p in toc)
java=f'''package nl.hospimc.world;

import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.Filterable;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.WrittenBookContent;
import nl.hospimc.career.Career;

import java.util.ArrayList;
import java.util.List;

/**
 * The in-game encyclopedia: a written book everyone gets on first join and with /medbro guide.
 * Clickable table of contents up front; every page has a button back to it. Generated by tools/guide_gen.py.
 */
public final class Guide {{
    private Guide() {{}}

    private static final int TOC_PER_PAGE = {PER_TOC};

    private static final Object[][] TOC = {{
{tocl}
    }};

    private static final String[][] PAGES = {{
{lines}
    }};

    public static ItemStack book() {{
        List<Filterable<Component>> pages = new ArrayList<>();
        for (int start = 0; start < TOC.length; start += TOC_PER_PAGE) {{
            MutableComponent page = Component.literal(start == 0 ? "Med-bro Simulator Encyclopedia\\n" : "Contents (cont.)\\n")
                    .withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD);
            for (int i = start; i < Math.min(TOC.length, start + TOC_PER_PAGE); i++) {{
                String label = (String) TOC[i][0];
                int target = (Integer) TOC[i][1];
                page.append(Component.literal("\\n▶ " + label).withStyle(s -> s.withBold(false).withColor(ChatFormatting.DARK_BLUE)
                        .withClickEvent(new ClickEvent.ChangePage(target))
                        .withHoverEvent(new HoverEvent.ShowText(Component.literal("Go to page " + target)))));
            }}
            if (start + TOC_PER_PAGE >= TOC.length)
                page.append(Component.literal("\\n\\nClick a chapter. Lost the book? /medbro guide").withStyle(s -> s.withBold(false).withColor(ChatFormatting.DARK_GRAY)));
            pages.add(Filterable.passThrough(page));
        }}
        for (String[] p : PAGES) {{
            MutableComponent page = Component.literal(p[0] + "\\n\\n").withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD);
            String[] parts = p[1].split("\\\\*\\\\*", -1);
            for (int i = 0; i < parts.length; i++) {{
                boolean bold = i % 2 == 1;
                page.append(Component.literal(parts[i]).withStyle(s -> s.withBold(bold).withColor(ChatFormatting.BLACK)));
            }}
            page.append(Component.literal("\\n\\n◀ Contents").withStyle(s -> s.withBold(false).withColor(ChatFormatting.DARK_BLUE)
                    .withClickEvent(new ClickEvent.ChangePage(1))
                    .withHoverEvent(new HoverEvent.ShowText(Component.literal("Back to the table of contents")))));
            pages.add(Filterable.passThrough(page));
        }}
        ItemStack book = new ItemStack(Items.WRITTEN_BOOK);
        book.set(DataComponents.WRITTEN_BOOK_CONTENT,
                new WrittenBookContent(Filterable.passThrough("Med-bro Simulator Encyclopedia"), "Faculty of Medicine", 0, pages, true));
        return book;
    }}

    public static void give(ServerPlayer p) {{
        Career.give(p, book());
    }}
}}
'''
open(os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'src/main/java/nl/hospimc/world/Guide.java'),"w").write(java)
print(len(flowed) + toc_pages, "pages,", toc_pages, "contents pages")
for l,p in toc: print(p, l)
