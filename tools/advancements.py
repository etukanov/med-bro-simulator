"""Writes the mod's advancements (data/hospimc/advancement/*.json) from the list below.

Most are granted by the game code (world/Advancements.java) under the same id, so they use the "impossible" trigger;
the few about owning an item or being somewhere use the vanilla triggers. `python3 tools/advancements.py --list` prints the list.
"""
import json, os, sys

OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'src/main/resources/data/hospimc/advancement')
BACKGROUND = "minecraft:block/white_concrete"

BOSSES = ["hypochondriac", "drunk_student", "chief_resident", "angry_mother", "godelieve", "pharma_rep", "medical_director", "boulpaep", "boron",
          "anatomy_skeleton", "decompression_chamber", "pharma_ceo", "clinic_ceo", "burns_unit", "closed_ward", "feestvarken", "bomma_germaine"]
DUNGEONS = ["longziekten", "infectieziekten", "verzekeringsgeneeskunde", "geriatrie", "studentengeneeskunde"]
# the small structures of tools/small_structures.py
PLACES = ["wachtapotheek", "frituur_de_bypass", "mug_crash", "quarantainekamp", "pesthuis", "bloedmobiel", "boomhut", "strandpost", "gipskamer", "thermen"]
# RandomEvents.Kind
EVENTS = ["accreditatie", "it_storing", "corpus_alienum", "farma_rep", "staking", "lost_minister"]
ULTIMATES = ["amputation_saw", "mri_magnet", "prescription_pen", "propofol_pump", "transfusion_bag",
             "da_vinci_arm", "crash_cart", "fecal_transplant", "gamma_knife", "praktijk_pc"]

# id, parent, icon, title, description, options:
#   frame: task (default) / goal / challenge; hidden: a surprise, not shown until you have it; quiet: no chat message
#   (a whole hospital gets it at the same moment); items: own one of these; parts: all of these are needed;
#   places: be in any or in all of the small structures
A = [
 ("root", None, "stethoscope", "Med-bro Simulator", "Welcome to med school. Your social life has been discharged.", dict(quiet=True, toast=False)),

 # ── career ──
 ("student", "root", "exam_pencil", "Survived the Toelatingsexamen", "Become a Geneeskunde student", {}),
 ("stagiair", "student", "tongue_depressor", "Stand There, Touch Nothing", "Become a Stagiair", {}),
 ("co_assistent", "stagiair", "white_coat", "The Coat Is the Salary", "Become a Co-assistent", {}),
 ("tier_4", "co_assistent", "training_position", "48 Hours a Week (on Paper)", "Become an ASO, HAIO or ANIOS", {}),
 ("tier_5", "tier_4", "riziv_number", "Mama, I Made It", "Become a specialist or huisarts. She has already told the whole village", dict(frame="goal")),
 ("tier_6", "tier_5", "patient_file", "With My Experience...", "Become a Staflid or Praktijkhouder", dict(frame="goal")),
 ("tier_7", "tier_6", "klikpen", "This Meeting Could Have Been a Consult", "Become a Diensthoofd or Kringvoorzitter", dict(frame="goal")),
 ("professor", "tier_7", "lecture_podium", "Next Slide, Please", "Become a Professor", dict(frame="challenge")),
 ("sub_specialty", "tier_5", "pocket_harrison", "Not My Department", "Pick a sub-specialty", {}),
 ("fellowship", "sub_specialty", "textbook", "Still Not Done Studying", "Start a Fellowship (a second sub-specialty)", {}),
 ("retrained", "tier_4", "student_pass", "Identity Crisis", "Retrain to another class. Your parents are \"fine\" with it", {}),
 ("phd_started", "tier_4", "blood_sample", "It's Only a Few Papers", "Start a PhD", {}),
 ("reviewer_2", "phd_started", "minecraft:writable_book", "Major Revisions", "Defeat Reviewer 2", {}),
 ("phd_done", "phd_started", "scrub_cap", "Trust Me, I'm a Doctor", "Defend your PhD. The free sandwiches were the real reward", dict(frame="goal")),
 ("tweede_zit", "student", "minecraft:sunflower", "Tweede Zit", "Fail an exam. There goes your summer", dict(hidden=True)),

 # ── gear and habits ──
 ("coffee", "root", "coffee", "Breakfast of Champions", "Drink a Hospital Coffee", {}),
 ("shakes", "coffee", "cafeine", "Coffee Is Not a Personality", "Drink three coffees within 5 minutes and get the shakes", dict(hidden=True)),
 ("boron", "root", "de_boron", "1,300 Pages, 0 Read", "Own a Boron & Boulpaep", dict(frame="goal", items=["de_boron"])),
 ("boron_hit", "boron", "de_boron", "Applied Physiology", "Hit someone with the Boron & Boulpaep", {}),
 ("patient_cured", "root", "bandage", "Have You Tried Dafalgan?", "Cure a sick villager", {}),
 ("ultimate", "tier_5", "amputation_saw", "Compensating for Something", "Own a Legendary class weapon", dict(frame="goal", items=ULTIMATES)),
 ("class_set", "tier_5", "surgeon_gown", "Dressed to Heal", "Wear the full Legendary armor set of your class", dict(frame="goal")),
 ("rich", "tier_5", "ereloonnota", "Ereloonsupplement Included", "Have €10.000 in your own wallet", dict(frame="goal")),
 ("small_place", "root", "minecraft:oak_sign", "Is There a Doctor in the House?", "Stumble upon an abandoned pharmacy, frituur, bath house or something worse", dict(places="any")),
 ("all_places", "small_place", "minecraft:spyglass", "Lonely Planet: Belgian Healthcare", "Visit all ten small places. Zero stars, would not get sick here again", dict(frame="challenge", places="all")),
 ("rival_down", "root", "surgical_scissors", "Professional Disagreement", "Take down another doctor", {}),

 # ── hospital ──
 ("hired", "root", "name_badge", "Your Badge Doesn't Work Yet", "Join a hospital, or open your own", {}),
 ("own_praktijk", "hired", "reception_desk", "We're Not Taking New Patients", "Open your own praktijk", {}),
 ("kas", "hired", "klevertje", "For the Greater Good", "Put euros in the hospital kas. You will never see them again", {}),
 ("kliniek", "hired", "medicine_cabinet", "Now With a Second Toilet", "Work in a Kliniek", dict(quiet=True)),
 ("regionaal", "kliniek", "waiting_bench", "Parking: €4 per Hour", "Work in a Regionaal Ziekenhuis", dict(quiet=True)),
 ("netwerk", "regionaal", "billing_counter", "Nobody Knows Who's in Charge", "Work in a Ziekenhuisnetwerk", dict(quiet=True, frame="goal")),
 ("uz", "netwerk", "helipad_beacon", "UZ or It Didn't Happen", "Work in a UZ", dict(quiet=True, frame="challenge")),
 ("room_2", "hired", "lab_bench", "Somebody Actually Works Here", "Work in a hospital with a level II room", dict(quiet=True)),
 ("room_3", "room_2", "mri_scanner", "Where the Budget Went", "Work in a hospital with a level III room", dict(quiet=True, frame="goal")),
 ("bijscholing", "room_2", "ects", "Only Came for the Sandwiches", "Follow a Bijscholing at the Lecture Podium", {}),
 ("spreekuur", "hired", "stethoscope", "The Doctor Will See You Now", "Find out what a patient of the Spreekuur really has", {}),
 ("ward_round", "spreekuur", "nurses_station", "And How Are We Today?", "Do your round on the Ward and send somebody home happy", {}),
 ("rampenplan", "hired", "minecraft:goat_horn", "Please Take a Number", "Defend your hospital in a Rampenplan and get your budget signed", dict(frame="goal")),
 ("surprise_events", "hired", "minecraft:clock", "Never a Dull Day", "Bring all six kinds of surprise events to a good end", dict(frame="challenge", parts=EVENTS)),
 ("wachtdienst", "hired", "pager", "Sleep Is for the Patients", "Survive a wachtdienst", dict(frame="goal")),

 # ── calls ──
 ("first_call", "hired", "spoedbord", "Wee-Woo", "Finish a call and get home alive", {}),
 ("mug_ride", "first_call", "mug_rugzak", "I Could Have Walked", "Ride along with the MUG or the helicopter", {}),
 ("helper", "first_call", "minecraft:gold_nugget", "Delegating Is a Skill", "Take a hired helper on a call", {}),
 ("helper_lost", "helper", "minecraft:bone", "HR Would Like a Word", "Lose a hired helper on the job", dict(hidden=True)),
 ("student_fainted", "first_call", "minecraft:bundle", "See One, Do One, Faint One", "Help a fainted Stagiair back on their feet", {}),
 ("team_call", "first_call", "scrub_top", "Multidisciplinary Meeting", "Finish a call that at least three colleagues showed up for", {}),
 ("burnout", "first_call", "paaz_couch", "Auscultating a Tree", "Reach Burnout III", dict(hidden=True)),
 ("couch", "first_call", "xanax", "And How Does That Make You Feel?", "Clear your burnout on the PAAZ couch", {}),
 ("oranje", "first_call", "adrenaline", "This Is Fine", "Finish an Oranje call and get home alive", {}),
 ("rood", "oranje", "defibrillator", "Not Covered by Insurance", "Finish a Rood call and get home alive", dict(frame="goal")),
 ("zwart", "rood", "minecraft:wither_skeleton_skull", "Code Zwart, Code Brown", "Finish a Code Zwart call and get home alive", dict(frame="goal")),
 ("bouwwerf", "zwart", "ticket_machine", "Thank You for Your Patience", "Help number 743 in the Jessa Ziekenhuis bouwwerf and get home alive", dict(frame="goal")),
 ("ferry", "zwart", "hand_gel", "Compliments to the Chef", "Close the kitchen of the MS Norovirus and get home alive", dict(frame="goal")),
 ("mutualiteit", "zwart", "minecraft:paper", "Form 36B, in Triplicate", "Get served at Loket 4 of De Mutualiteit and get home alive", dict(frame="goal")),
 ("parking", "zwart", "minecraft:minecart", "Dude, Where's My Car?", "Leave the hospital car park without a valid ticket and get home alive", dict(frame="goal")),
 ("uhasselt", "zwart", "syllabus", "Guess Correction", "Pass the exam at the UHasselt and get home alive", dict(frame="goal")),
 ("all_dungeons", "zwart", "minecraft:filled_map", "The Grand Rounds", "Finish all five Code Zwart calls", dict(frame="challenge", parts=DUNGEONS)),

 # ── bosses ──
 ("first_boss", "first_call", "minecraft:iron_sword", "Discharged Against Medical Advice", "Help take down a mini-boss", {}),
 ("angry_mother", "first_boss", "minecraft:shield", "I Am the Manager", "Help take down the Patient's Angry Mother", {}),
 ("boulpaep", "first_boss", "de_boron", "Chapter 37, Page 1,104", "Help take down Professor Boulpaep", dict(frame="goal")),
 ("all_bosses", "first_boss", "minecraft:totem_of_undying", "Exit Interview", "Help take down all fifteen mini-bosses of the normal calls", dict(frame="challenge", parts=BOSSES)),
 ("kerstman", "first_boss", "kerstcadeau", "Ho Ho Hold Still", "Help take down De Kerstman over Christmas. He still won't take his statins", dict(hidden=True)),
 ("deposit_returned", "first_boss", "kot_bells", "Deposit Returned", "Take the deposits back from the Landlord of a Studentenkot", {}),
 ("full_house", "first_boss", "bingo_drum", "Full House", "Beat the Bingo Caller of Rusthuis Avondrood at their own game", dict(frame="goal")),
 ("next_please", "root", "vending_machine", "Next, Please", "Get to the front of the queue in the Wachtzaal, in the End", dict(frame="challenge")),
]


def main():
    ids = [a[0] for a in A]
    assert len(ids) == len(set(ids))
    for i, (id, parent, *_) in enumerate(A):
        assert parent is None or parent in ids[:i], id
    if "--list" in sys.argv:
        for id, _, _, title, text, o in A:
            print(f"- **{title}**: {text}" + (" *(hidden)*" if o.get("hidden") else "") + (f" *({o['frame']})*" if "frame" in o else ""))
        return
    os.makedirs(OUT, exist_ok=True)
    for f in os.listdir(OUT):
        if f.endswith(".json"): os.remove(os.path.join(OUT, f))
    for id, parent, icon, title, text, o in A:
        display = {"icon": {"id": icon if ":" in icon else "hospimc:" + icon}, "title": title, "description": text}
        if parent is None: display["background"] = BACKGROUND
        if "frame" in o: display["frame"] = o["frame"]
        if o.get("hidden"): display["hidden"] = True
        if o.get("quiet"): display["announce_to_chat"] = False
        if o.get("toast") is False: display["show_toast"] = False
        if "items" in o:
            crit = {"done": {"trigger": "minecraft:inventory_changed", "conditions": {"items": [{"items": ["hospimc:" + i for i in o["items"]]}]}}}
        elif "places" in o:
            crit = {p: {"trigger": "minecraft:location", "conditions": {"player": {"type": "minecraft:entity_properties", "entity": "this",
                    "predicate": {"minecraft:location": {"structures": "hospimc:" + p}}}}} for p in PLACES}
        else:
            crit = {c: {"trigger": "minecraft:impossible"} for c in o.get("parts", ["done"])}
        adv = {"parent": "hospimc:" + parent} if parent else {}
        adv |= {"display": display, "criteria": crit}
        if o.get("places") == "any": adv["requirements"] = [PLACES]
        with open(os.path.join(OUT, id + ".json"), "w", encoding="utf-8") as f:
            f.write(json.dumps(adv, indent=2, ensure_ascii=False) + "\n")
    print(len(A), "advancements")


main()
