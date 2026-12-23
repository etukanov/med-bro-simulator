import os
# Generates nl/hospimc/world/Guide.java from the page list below.
pages = [
("Basics", "You are a doctor in training. Go out, loot medical stuff and **bring it home alive**.\n\nWhatever you carry is **lost when you die**. It only counts once you are back."),
("How to play", "1. Loot: kill monsters, open chests, cure sick villagers.\n2. Get home alive.\n3. **Study** the loot at a **Study Desk** (Book over 5 Planks) for career XP.\n4. Enough XP? Take your **exam**.\n5. Join a **hospital** and take **calls** for euros."),
("Three points", "**Career XP**: your rank. Never spent.\n**Euros**: your hospital (upgrades, rooms, shops).\n**Minecraft XP** (green bar): your gear (anvil repairs, enchanting).\n\nEuros are a bank account: you keep them when you die."),
("Keys", "**Y**: Het Dossier (class tree, sub-specialties, **Settings** button)\n**U**: hospital menu (upgrades, members, kas, settings)\n**M**: big map\n**N**: minimap zoom\n**B**: open your backpack"),
("Career ladder", "**0 Aspirant**: start\n**1 Student**: 100 XP\n**2 Stagiair**: 350 XP\n**3 Co-assistent**: 900 XP + a White Coat\n**4 ASO / HAIO**: 2000 XP + Training Position\n**4 ANIOS**: 1500 XP"),
("Career ladder 2", "**5** (4500 XP + RIZIV Number):\nfrom ASO: **Chirurg**, **Anesthesist**, **Internist** or **Radioloog**\nfrom HAIO: **Huisarts**\n\nTraining Positions and RIZIV Numbers are rare loot, used up when you pass."),
("Endgame ranks", "**6** (9000 XP): **Staflid** / **Praktijkhouder**: **Fellowship**.\n**7** (16000): **Diensthoofd** / **Kringvoorzitter**.\n**8** (30000 + a Boron & Boulpaep + PhD): **Professor** of your branch.\n\nRanks give no buffs: your gear does."),
("Exams", "Right-click your **Study Desk** and click the exam in the class tree.\n\nAn **examiner** spawns: beat them within **5 minutes**. Each has a special attack: when they warn you, move. Lose and you keep your key items. Promoting never spends XP."),
("Switching class", "Tier 4 and 5 can retrain within their tier at the Study Desk, **no exam**.\n**Tier 4**: 6 Patient Files.\n**Tier 5**: 1 Training Position + 6 Patient Files.\nYou need the XP of the new class."),
("PhD", "Optional, from tier 4: the **PhD** button on the Study Desk. Write **3 papers** (beware **Reviewer 2**), then defend before a jury of 3.\nWhile enrolled you earn less.\nReward: **Dr.**, +2 hearts. Professor needs it."),
("Sub-specialties", "At tier 5, pick **one** perk from your class's list (Y, 🩺 tab, at your Study Desk). From tier 6 you can start a **Fellowship**: a 2nd perk.\n\nE.g. **Pijnkliniek**: 10% less damage. **Cardiologie**: +2 hearts. **Stagemeester**: +20% study XP, +10% euros."),
("Chirurg", "**Melee damage.**\nPrecision cuts: a jump crit, or 25% of hits, deal bonus damage. Bleeding stacks.\n**Surgeon set**: +6 hearts, Strength, Haste, every hit bleeds.\nUltimate: **Amputation Saw**."),
("Anesthesist", "**Tank, crowd control.**\nFully charged swings slow and weaken.\n**Anesthesia set**: +2 hearts, Resistance, immune to slowness and weakness.\nUltimate: **Propofol Pump**."),
("Internist", "**Sustain.**\nLife-steal on every hit, team heals.\n**Medicine consultant set**: +3 hearts, Resistance, immune to poison, bleeding and infection.\nUltimate: **Transfusion Bag**."),
("Radioloog", "**Ranged damage.**\nX-ray beams pierce every enemy in a line. Sneak + right-click: enemies glow through walls. Your weapons share one recharge.\n**Lead apron set**: +6 hearts, Resistance, Night Vision, Speed, stronger beams.\nUltimate: **MRI Magnet**."),
("Huisarts", "**All-rounder.**\nSneak + right-click switches your weapon between melee and ranged. Throws share one recharge.\n**Huisarts set**: +8 hearts, Resistance, Strength, Speed II, no fall damage, +3 from behind.\nUltimate: **Prescription Pen**."),
("Instruments", "Class weapons. You **craft** them (recipes: **/medbro instrument**), but they only work for their class.\n**Left-click**: hit. **Right-click**: ability.\nRarity: Common, Uncommon, Rare, Epic, **Legendary**. Each tier 5 class: 1 Rare, 3 Epic, 1 Legendary."),
("Early weapons", "Each has a trick:\n**Pencil**: every 4th hit is multiple choice\n**Tongue Depressor**: fast jabs add up, right-click gags\n**Reflex Hammer**: launches\n**Stethoscope**: crits glowing enemies\n**Syringe**: 5th hit bursts\n**Suture Needle**: ties two enemies\n**Cuff**: 4th hit squeezes\n**DECT**: rings at groups"),
("Ultimates", "The **Legendary** class weapons, one per tier 5 class: 2 Netherite, 2 RIZIV Numbers, a Training Position, 2 Patient Files and two items of their own. Code Zwart bosses can drop them.\nDropping Legendary gear with **Q** takes two presses."),
("Boron & Boulpaep", "The infamous physiology book. **Legendary**, very rare loot, never crafted. The best throwable: 12 damage + information overload for every enemy within 3 blocks, every 8 s. It stays in your hand.\nBest odds: bosses who throw it, on Oranje calls and up (5-10%).\nA Professor needs one, and keeps it."),
("Armor", "**Aspirant**: Hoodie, Jeans\n**Student**: Scrubs\n**Stagiair+**: White Coat set\n**Tier 4**: Reinforced Coat\n**Tier 5**: your class's Legendary set (only your class can wear it).\nOdd pieces (Halskraag, Steunkousen...) fit anywhere."),
("Durability", "Rarer gear lasts longer. **Legendary** gear and the Boron never break.\nRepair the rest on an **anvil** for Minecraft XP levels. The tooltip says with what."),
("Trinkets", "Next to your character: two **trinket slots** and a **backpack slot**.\nTrinkets give a small bonus; call patients and bosses drop them.\nBackpacks open with **B**: Eastpak (Pharmacy), Orgaankoelbox and MUG-rugzak (call bosses).\nThey drop when you die."),
("Components", "**Sterile Steel** x2: 2 Iron + Pill Strip + Coal\n**Medical Fabric** x2: 2 White Wool + Bandage + String\n**Surgical Kit**: 2 Sterile Steel + 2 Bandages + Leather\n**Circuit Board**: 2 Redstone + Gold + Sterile Steel"),
("Loot", "**Bandage** 2 XP, **Pill Strip** 3, **Blood Sample** 5, **ECTS** 10, **Textbook** 15, **Adrenaline** 20, **Patient File** 25.\nBest chests: ancient cities, end cities, bastions, mansions, trial chambers, strongholds."),
("Patients", "Sick villagers glow. A **Stagiair+** diagnoses them with the Stethoscope; anyone cures them with the right item for **2 Patient Files**."),
("Your hospital", "Any rank can join one after an invite: **/medbro hospital accept**.\n**Tier 5** can open one: craft a **Reception Desk** (3 White Wool / Planks-Bandage-Planks / 3 Planks), place it, right-click, **Yes**.\nOutsiders can't build inside; members get regeneration."),
("Hospital roles", "**Hoofdgeneesheer** (owner): everything; hands out roles, can hand the hospital over.\n**Ziekenhuismanager**: buys upgrades, invites.\n**Arts**: builds, takes calls, uses rooms, shops and storage. Everyone starts here."),
("Hospital settings", "**U**, **Settings** tab, owner only: hitting colleagues, who may use the **Archiefkast** and take **calls**, intruder alert, slowing visitors, welcome message."),
("Colleagues", "**/medbro hospital invite <player>**\n**/medbro hospital accept** / **decline**\n**/medbro hospital kick <player>**\n**/medbro hospital handover <player>**\n**/medbro hospital leave**\n**/medbro hospital info**"),
("Hospital tiers", "Paid in **euros** + items from the desk storage.\n**Praktijk**: start\n**Kliniek**: €1.000\n**Regionaal**: €4.000\n**Netwerk**: €12.000, a tier 7 member\n**UZ**: €30.000, a Professor\nEvery room of your tier must work first."),
("Hospital kas", "**U**, **Kas** tab: everyone who works here can pay euros in. It pays for tiers and rooms, before the buyer's own wallet. Nobody can take euros out."),
("Rooms", "Buy a room in the hospital menu: you get its **room block**. Place it in your base next to the blocks it needs (right-click it to see what's missing): an **Archiefkast** for the Pharmacy and Facturation, a **Spoedbord** for Emergency...\nRooms level **I → II → III** for euros. II: a department doctor. III: the best feature."),
("Room list", "**Pharmacy**: free bandages, shop, healing\n**Waiting Room**: bigger base\n**Cafeteria**: free coffee\n**Lab**: more study XP\n**Emergency**: real calls\n**Facturation**: euros\n**Lecture Hall**: enchanting\n**PAAZ**: burnout cure"),
("Room list 2", "From Regionaal:\n**ICU**: respawn buffed\n**Operating Room**: better regen\n**Radiology Dept.**: intruders glow\n**Pathology**: saves loot of members who die on calls\nNetwerk: **Helipad**: a supply crate a day"),
("Storage", "The **desk storage** only takes upgrade materials. For everything else, build an **Archiefkast** (180 slots, members only).\nBreaking the desk packs the whole hospital: place it elsewhere to move."),
("Doors", "**Entrance**, **SPOED** and **Hospital Doors**: place two side by side. Inside a hospital they only open for its staff.\nThe entrance slides open when you walk up. Visitors who are inside can always leave through it."),
("Euros", "Zombies drop **Mutualiteit klevertjes**. Hand them, ores and call invoices in at the **Facturation department** for euros.\nHuisartsen get **+15%**, specialists **+25%** (ereloonsupplement).\nOres, emeralds and rotten flesh pay at most **€100 a day**. Klevertjes and calls: no limit."),
("Shops", "**Pharmacy**: coffee, badges, scissors, medication, the Eastpak.\n**Facturation**: buy XP items with euros (limited per day). RIZIV Numbers are never sold."),
("Bijscholing", "Lecture Hall **II+**: right-click the podium, pick your mod gear and a course. Costs euros + Minecraft XP levels. The only way to enchant mod gear."),
("Calls", "Craft a **Spoedbord**, place it in your hospital, right-click it.\n1. Pick a call; colleagues within 16 blocks come.\n2. Follow the smoke, kill patients, then the **mini-boss**: when it warns you, look at the floor and move. More colleagues, more patients.\n3. Carry the loot **home** and step inside to extract."),
("Helpers", "With 1 or 2 of you? Hire one each at the **Spoedbord**, for one call.\n**Co-assistent** €40: fights, may faint\n**Verpleegkundige** €90: heals\n**Ambulancier** €150: tank, from Regionaal\nThey die: euros gone. A third colleague joins: euros back."),
("MUG", "Took a call? Call the **MUG** at the **Spoedbord**: €25 for the whole team, **Code Zwart** €100. After 10 s it drops everyone nearby just outside the zone. Sneak to stay.\nNo Nether or End, no ride back.\n**Helipad III**: one free flight a day."),
("Call loot", "**Ereloonnota**: euros, filed when you're home.\n**Casusverslag**: study for 40 XP.\nDie and the loot stays on the ground. Ambulance chasers hunt you on the way back."),
("Triage", "**Groen**: anyone\n**Geel**: Student\n**Oranje**: Co-assistent\n**Rood**: tier 4\n**Code Zwart**: a real structure, a tier 5 online.\nOranje needs **Emergency II**, Rood and Code Zwart **III**."),
("Burnout", "Every call adds burnout. At **45 / 70 / 90** you get a bit slower and weaker.\nIt fades by itself between calls; sleep or the **PAAZ** couch clears it."),
("Going home", "**Voorschrift Liggend Vervoer** (paper + klevertje + redstone): stand still 10 s and the ambulance takes you home.\nNot on a call, not with call loot, once per 10 minutes."),
("Nights", "**Night shift**: patients march on the bases of players at home. Kill them for XP.\n**Wachtdienst**: after the first week, one player is sometimes on call: no sleeping, monsters come to them. Survive till dawn for a big reward."),
("Monsters", "Every monster has a hospital name. Rare **★** variants are bigger and drop Patient Files, sometimes a Training Position or RIZIV Number."),
("Medication", "No potions: brewing stands are closed. Buy **medication** at the Pharmacy; found potions turn into medication. Witches throw it at you."),
("Coffee", "**Hospital Coffee**: 2 Cocoa + Sugar + Bottle. Speed, Haste and faster weapon abilities.\nA third cup within 5 minutes gives you **the shakes**."),
("PvP", "PvP is on, but colleagues only if the owner allows it. A kill drops **Patient Files**.\nKill an owner in their own base: one of their rooms drops a level."),
("Commands", "**/medbro**: your status\n**/medbro guide**: this book\n**/medbro instrument**: recipes\n**/medbro border**: base edge\n**/medbro top**: leaderboard\n**/call**: your call\n\nGood luck, doctor!"),
]
import textwrap
W, H = 20, 14   # about 20 characters per line, 14 lines per page
HW = 15
CH = [("Basics","Start here"),("Three points","XP, euros, keys"),("Career ladder","Career ladder"),("Exams","Exams, PhD"),("Sub-specialties","Tier 5 classes"),
      ("Instruments","Weapons"),("Armor","Armor and gear"),("Components","Crafting, loot"),("Your hospital","Your hospital"),("Rooms","Rooms"),
      ("Storage","Storage, euros"),("Calls","Calls"),("Nights","The world"),("Commands","Commands")]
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
