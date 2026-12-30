#!/bin/bash
# prepare.sh: once for every scratchpad. The official Fabric server launcher, started once so it downloads and remaps the
# game's server, and the class path of a client started the way a launcher does (Knot). Needs a mod of the repository
# already built on this machine (its Gradle cache has the client, its libraries and the assets).
#   SCRATCH=<scratchpad> JDK=/home/user/jdk/<jdk 25> ./prepare.sh [game version] [loader version]
set -e
S=${SCRATCH:?}; JDK=${JDK:?}; GAME=${1:-26.3}; LOADER=${2:-0.19.5}
HERE=$(dirname "$(realpath "$0")")
P=$S/prodsrv; B=$S/bench
mkdir -p $P $B/lib $B/extra $B/jars
INSTALLER=$(curl -fsS https://meta.fabricmc.net/v2/versions/installer | python3 -I -c 'import json,sys; print(next(v["version"] for v in json.load(sys.stdin) if v["stable"]))')
[ -f $P/fabric-server-launch.jar ] || curl -fsS -o $P/fabric-server-launch.jar https://meta.fabricmc.net/v2/versions/loader/$GAME/$LOADER/$INSTALLER/server/jar
if [ ! -d $P/libraries ]; then
  # without eula.txt it downloads everything, says that the EULA must be accepted, and stops
  (cd $P && timeout 600 $JDK/bin/java -jar fabric-server-launch.jar nogui || true)
fi
cp -r $HERE/lib $HERE/setup.sh $HERE/run.sh $B/
[ -d $B/ctest ] || cp -r $HERE/../ctest $B/ctest
python3 - $P $B $GAME <<'PY'
import hashlib, json, os, glob, sys, urllib.request
P, B, GAME = sys.argv[1:]
d = json.load(open(f'/root/.gradle/caches/fabric-loom/{GAME}/mojang_minecraft_info.json'))
cache = '/root/.gradle/caches/modules-2/files-2.1'
def ok(l):
    r = l.get('rules')
    if not r: return True
    a = False
    for x in r:
        n = x.get('os', {}).get('name')
        if n is None or n == 'linux': a = x['action'] == 'allow'
    return a
cp = []
for g in ('net/fabricmc/fabric-loader/*/*.jar', 'net/fabricmc/sponge-mixin/*/*.jar', 'org/ow2/asm/*/*/*.jar'):
    cp += sorted(glob.glob(P + '/libraries/' + g))
have = {os.path.basename(c) for c in cp}
for l in d['libraries']:
    if not ok(l): continue
    n = l['name'].split(':'); base = os.path.basename(l['downloads']['artifact']['path'])
    if base in have or n[0] == 'org.ow2.asm': continue
    found = glob.glob(f'{cache}/{n[0]}/{n[1]}/{n[2]}/*/{base}')
    if not found:
        # a new container: Gradle only fetches some libraries when it starts a client itself, so take them from where the game does
        a = l['downloads']['artifact']; f = f'{B}/libraries/{base}'
        if not os.path.exists(f):
            data = urllib.request.urlopen(a['url'], timeout=90).read()
            if hashlib.sha1(data).hexdigest() != a['sha1']: sys.exit('wrong checksum: ' + a['url'])
            os.makedirs(f'{B}/libraries', exist_ok=True); open(f, 'wb').write(data)
        found = [f]
    cp.append(found[0])
cp.append(f'/root/.gradle/caches/fabric-loom/{GAME}/minecraft-client.jar')
open(B + '/classpath.txt', 'w').write(':'.join(cp))
idx = sorted(glob.glob(f'/root/.gradle/caches/fabric-loom/assets/indexes/{GAME}-*.json'))
open(B + '/assetindex.txt', 'w').write(os.path.basename(idx[-1])[:-5])
print(len(cp), 'jars on the class path, asset index', os.path.basename(idx[-1]))
PY
echo "now put the Fabric API jar that players use (from Modrinth) in $B/jars/, and every other mod of the test"
