"""Build the three static ToolVisuals and WPF faces from the pinned OFL source."""
import hashlib
import io
import json
from pathlib import Path
import sys
import fontTools
from fontTools.ttLib import TTFont
from fontTools.varLib.instancer import instantiateVariableFont

ROOT = Path(__file__).resolve().parents[1]
OUT = ROOT / 'src/main/resources/assets/toolvisuals/font'
LAUNCHER = ROOT / 'launcher/Assets/Fonts'
SOURCE = 'https://raw.githubusercontent.com/googlefonts/unbounded/f3ec43228a864a72487e41552e2140efab9884ea/'
def sha(data):
    return hashlib.sha256(data).hexdigest()

def generate(source, license_path):
    data = source.read_bytes()
    license_data = license_path.read_bytes()
    if (sha(data) != '323b511be380c8d474ef030686b71aedde501f8d9cd46da558b7c40454372c3f'
            or sha(license_data) != '31e5d4e83955e7103c34570dd49b0570ef490800bd65b42923c0dd02445263b3'
            or fontTools.__version__ != '4.67.0'):
        raise ValueError('Expected Unbounded 1.701, matching OFL and fontTools 4.67.0')
    files = []
    for weight, face in [(400,'Regular'), (500,'Medium'), (600,'SemiBold')]:
        font = TTFont(io.BytesIO(data), recalcTimestamp=False)
        instantiateVariableFont(font, {'wght':weight}, inplace=True, updateFontNames=True)
        for key, name in {1:'Unbounded' if weight==400 else 'Unbounded '+face, 2:'Regular',
                          4:'Unbounded '+face, 6:'Unbounded-'+face, 16:'Unbounded', 17:face}.items():
            for platform, encoding, lang in [(3,1,0x409),(1,0,0)]:
                font['name'].setName(name,key,platform,encoding,lang)
        assert font['OS/2'].usWeightClass == weight
        assert all(ord(ch) in font.getBestCmap() for ch in 'Съешь ещё этих мягких французских булок Ё')
        buf = io.BytesIO()
        font.save(buf)
        name = 'unbounded-'+face.lower()+'.ttf'
        for folder in (OUT, LAUNCHER):
            (folder/name).write_bytes(buf.getvalue())
        files.append(dict(file=name, weight=weight, sha256=sha(buf.getvalue())))
    details = dict(source=SOURCE+'fonts/variable/Unbounded%5Bwght%5D.ttf', sha256=sha(data),
                   license=SOURCE+'OFL.txt',license_sha256=sha(license_data), version='1.701',
                   fontTools=fontTools.__version__, generator='build-tools/unbounded_faces.py', files=files)
    for folder in (OUT, LAUNCHER):
        (folder/'unbounded-ofl.txt').write_bytes(license_data)
        (folder/'unbounded-provenance.json').write_text(json.dumps(details,indent=2)+'\n',encoding='utf-8')

if __name__ == '__main__':
    generate(Path(sys.argv[1]),Path(sys.argv[2]))
