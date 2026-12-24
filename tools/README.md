# Helper scripts

- `guide_gen.py` regenerates `src/main/java/nl/hospimc/world/GuidePages.java` (the in-game guide; its first two pages are written per player in `Guide.java`). Edit the page text in it, then run `python3 tools/guide_gen.py`.
- `specialist_armor.py`, `examiner_armor.py` painted the armor textures (need Pillow; some read vanilla textures from a local folder).
- `room_furniture.py` paints the desks, tables, machines and the therapy couch, and writes their models and blockstates (needs Pillow). `--preview FILE.png` draws them all, without the game (needs numpy). Collision boxes are in `ModBlocks.java`.
- `paaz_assets.py` paints the burnout icon (needs Pillow).
- `boss_looks.py` paints every boss (needs Pillow). Their boxes are in `assets/hospimc/boss_shapes.txt`; run it again after changing those.
- `door_assets.py` paints the SPOED, hospital and entrance doors and writes their models, recipes, loot tables and tags (needs Pillow).
- `building_blocks.py` paints the linoleum and writes its models, recipes, loot tables, names and tags (needs Pillow).
- `furniture_assets.py` paints the Kleedkast, Hospital Bed and TL Lamp and writes their models, recipes, loot tables and names (needs Pillow).
- `jessa_bouwwerf.py` builds the Jessa Ziekenhuis bouwwerf block by block, checks that a player can walk the whole raid and writes `data/hospimc/structure/jessa_bouwwerf.nbt`.
- `bouwwerf_blocks.py` paints the blocks of that building (iron lung, ticket machine, number display, drawers, fences…) and writes their models, recipes, loot and names (needs Pillow). `--preview FILE.png` draws them.
- `sign_assets.py` paints the hospital signs (one per special room) and writes their models, blockstates, recipe and loot table (needs Pillow and the font Carlito Bold).
- `spoedbord_assets.py` paints the Spoedbord and writes its models and blockstates (needs Pillow).
- `held_weapons.py` turns the syringe and exam pencil around in the hand, so the tip points forward. All weapons are held at vanilla size.
- `small_structures.py` builds the ten small overworld structures: the buildings, their loot, biomes and how often they appear. Edit it, then run it.
- `advancements.py` writes the advancements (texts, icons, tree). Edit the list in it, then run it; `--list` prints them.
- `mod_icon.py` paints the mod icon that launchers show (needs Pillow).
- The wiki page is built with `python3 wiki/build_wiki.py <folder with README.md>`.
