#!/usr/bin/env python3
"""Put a new version on the download page (the download/ folder on GitHub).

Usage: python3 -I tools/download_page.py path/to/med-bro-simulator-<version>.jar
First add the version on top of CHANGELOG.md. This copies the jar into download/, removes the older one and rewrites
download/README.md. Commit and merge that before publishing the wiki: its Download button points to the jar on main.
"""
import glob, os, re, shutil, sys, zipfile, json

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..')
OUT = os.path.join(ROOT, 'download')
log = re.sub(r'<!--.*?-->', '', open(os.path.join(ROOT, 'CHANGELOG.md'), encoding='utf-8').read(), flags=re.S)
version, date, changes = re.search(r'^## (\S+) \((.+?)\)$(.*?)(?=^## |\Z)', log, re.M | re.S).groups()
props = open(os.path.join(ROOT, 'gradle.properties'), encoding='utf-8').read()
mc = re.search(r'^minecraft_version=(.+)$', props, re.M).group(1).strip()

jar = sys.argv[1]
name = f'med-bro-simulator-{version}.jar'
inside = json.loads(zipfile.ZipFile(jar).read('fabric.mod.json'))['version']
if inside != version: sys.exit(f'The jar is version {inside}, but CHANGELOG.md starts with {version}.')
os.makedirs(OUT, exist_ok=True)
data = open(jar, 'rb').read()
for old in glob.glob(os.path.join(OUT, '*.jar')): os.remove(old)
open(os.path.join(OUT, name), 'wb').write(data)
open(os.path.join(OUT, 'README.md'), 'w', encoding='utf-8').write(f'''# Download the Med-bro Simulator

## [⬇ Download {version}](https://github.com/etukanov/med-bro-simulator/raw/main/download/{name})

For Minecraft {mc}, {date}.

1. Install [Fabric](https://fabricmc.net/use/installer/) for Minecraft {mc}.
2. Put the Med-bro jar and [Fabric API](https://modrinth.com/mod/fabric-api) in your `mods` folder.
3. Updating? Take the old Med-bro jar out first.
4. The server and every player need the same version.

New to the mod? Read the [wiki](https://claude.ai/artifact/86eX5VsY3A2dUUrF5DJzHr).

## New in {version}

{changes.strip()}

[All older versions](../CHANGELOG.md)
''')
print('download page is now', version)
