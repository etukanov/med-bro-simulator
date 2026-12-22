# Helper scripts

- `guide_gen.py` regenerates `src/main/java/nl/hospimc/world/Guide.java` (the in-game encyclopedia). Edit the page text in it, then run `python3 tools/guide_gen.py`.
- `specialist_armor.py`, `examiner_armor.py`, `round7_assets.py` painted the armor and block textures (need Pillow; some read vanilla textures from a local folder).
- `mod_icon.py` paints the mod icon that launchers show (needs Pillow).
- The wiki page is built with `python3 wiki/build_wiki.py <folder with README.md>`.
