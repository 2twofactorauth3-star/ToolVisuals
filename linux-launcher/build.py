from pathlib import Path
import hashlib
import json
import os
import re
import subprocess
import sys
import tempfile
import zipfile

src = Path(__file__).resolve().parent
root = src.parent
libs = root / 'build/libs'
work = root / 'build/research/linux-launcher'
work.mkdir(exist_ok=True, parents=True)
launcher = root / 'launcher'
version = re.search('<Version>([.0-9]+)</Version>', (launcher / 'ToolLauncher.csproj').read_text('utf8'))[1]
client = re.search(r'^mod_version=([.0-9]+)', (root / 'gradle.properties').read_text('utf8'), re.M)[1]
targets = json.loads((root / 'versions/targets.json').read_text('utf8'))['targets']
target = libs / f'ToolLauncher-{version}-linux.jar'
env = dict(os.environ, JAVA_TOOL_OPTIONS='-Xmx512m -XX:ActiveProcessorCount=2 -XX:TieredStopAtLevel=1')


def compile_into(location, tests):
    sources = sorted((src / ('test' if tests else 'src')).glob('*.java'))
    for path in sources:
        text = path.read_text('utf8')
        if len(text.splitlines()) > 200 or '//' in text or '/*' in text:
            raise ValueError(path.name)
    subprocess.run(['javac', '--release', '17', '-encoding', 'UTF-8', '-proc:none', '-d', location,
                    '-classpath', location, *sources], env=env, check=True)


def package(archive, classes):
    with zipfile.ZipFile(archive, 'w') as jar:
        jar.writestr('META-INF/MANIFEST.MF', f'Manifest-Version: 1.0\r\nMain-Class: toolrise.linux.Main\r\n'
                     f'SplashScreen-Image: bundle/splash.png\r\nImplementation-Version: {version}\r\n\r\n')
        for path in classes.rglob('*.class'):
            jar.write(path, path.relative_to(classes).as_posix())
        for file in ['LICENSE', 'COPYING', 'NOTICE']:
            jar.write(root / file, file)
        jar.write(launcher / 'licenses/minecraft-scene.txt', 'licenses/minecraft-scene.txt')
        jar.write(launcher / 'Assets/Fonts/unbounded-ofl.txt', 'licenses/unbounded-ofl.txt')
        for name, file in [('bold.ttf', 'Fonts/unbounded-semibold.ttf'), ('regular.ttf', 'Fonts/unbounded-regular.ttf'),
                           ('scene.jpg', 'Minecraft-frozen-ocean.jpg'), ('logo.jpg', 'ToolVisuals.jpg')]:
            jar.write(launcher / 'Assets' / file, 'bundle/' + name)
        rows = []
        for game in targets:
            mc = game['minecraft']
            data = (libs / f'ToolVisuals-{client}+fabric-{mc}.jar').read_bytes()
            import io
            with zipfile.ZipFile(io.BytesIO(data)) as mod:
                meta = json.loads(mod.read('fabric.mod.json'))
                if meta['id'] != 'toolvisuals' or meta['version'] != client or meta['depends']['minecraft'].lstrip('=~') != mc:
                    raise ValueError('Mismatched ToolVisuals binary ' + mc)
            rows.append('\t'.join([mc, str(game['java']), game['fabric_loader'], client,
                                  str(len(data)), hashlib.sha256(data).hexdigest()]))
            jar.writestr('bundle/' + mc + '.jar', data)
        jar.writestr('bundle/clients.tsv', '\n'.join(rows) + '\n')


tests = (src / 'test/Check.java').is_file()
if '--test' in sys.argv and not tests:
    raise SystemExit('Missing linux-launcher/test/Check.java. Use the development checkout to run --test.')

with tempfile.TemporaryDirectory(dir=work) as tmp:
    temp = Path(tmp)
    classes = temp / 'classes'
    classes.mkdir()
    artifact = temp / 'linux.jar'
    compile_into(classes, False)
    package(artifact, classes)
    subprocess.run(['java', '-Djava.awt.headless=true', '-cp', artifact,
                    'toolrise.linux.Splash', temp / 'splash.png'], env=env, check=True)
    with zipfile.ZipFile(artifact, 'a') as jar:
        jar.write(temp / 'splash.png', 'bundle/splash.png')
    (work / 'splash.png').write_bytes((temp / 'splash.png').read_bytes())
    subprocess.run(['java', '-Djava.awt.headless=true', '-jar', artifact, '--list'], env=env, check=True)
    if tests:
        compile_into(classes, True)
        subprocess.run(['java', '-Djava.awt.headless=true', '-cp', os.pathsep.join(map(str, [artifact, classes])),
                        'toolrise.linux.Check', temp, work], env=env, check=True)
    print('LINUX_JAR_OK', artifact.stat().st_size, hashlib.sha256(artifact.read_bytes()).hexdigest())
    if '--test' not in sys.argv:
        artifact.replace(target)
        sys.path.insert(0, str(root / 'build-tools'))
        from artifact_cleanup import clean_after_build
        clean_after_build(target)
        print(target)
