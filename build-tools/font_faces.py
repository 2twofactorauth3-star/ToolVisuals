from pathlib import Path
import argparse,hashlib,io,json,sys,zipfile

ARCHIVE_SHA256='d338f0e74f5eabead86a85b87edf4cc50cd6561196dbe173d1db4139e95b3ca7'

def generate(archive,output):
    import fontTools
    from fontTools.ttLib import TTFont
    from fontTools.ttLib.tables import otTables
    from fontTools.varLib.instancer import instantiateVariableFont
    if fontTools.__version__!='4.67.0':raise ValueError('FontTools 4.67.0 is required for reproducible static faces')
    if hashlib.sha256(archive.read_bytes()).hexdigest()!=ARCHIVE_SHA256:raise ValueError('Expected pinned official Google Sans v14.000 archive')
    output.mkdir(parents=True,exist_ok=True);rows=[]
    with zipfile.ZipFile(archive) as source:
        for face,weight in [('Regular',400),('Medium',500),('SemiBold',600)]:
            entry='build/GoogleSans/'+('variable/GoogleSans[GRAD,opsz,wght].ttf' if face=='SemiBold' else 'static/GoogleSans-'+face+'.ttf')
            original=source.read(entry);data=original
            if face=='SemiBold':
                font=TTFont(io.BytesIO(data),recalcTimestamp=False)
                font=instantiateVariableFont(font,{'opsz':18,'wght':600,'GRAD':0},inplace=True)
                for name,value in {1:'Google Sans SemiBold',2:'Regular',4:'Google Sans SemiBold',6:'GoogleSans-SemiBold',16:'Google Sans',17:'SemiBold'}.items():
                    for platform,encoding,language in [(3,1,0x409),(1,0,0)]:font['name'].setName(value,name,platform,encoding,language)
                stat=font['STAT'].table;stat_weight=otTables.AxisValue();stat_weight.Format=1
                stat_weight.AxisIndex=next(i for i,axis in enumerate(stat.DesignAxisRecord.Axis) if axis.AxisTag=='wght')
                stat_weight.Flags=0;stat_weight.ValueNameID=font['name'].addName('SemiBold');stat_weight.Value=600
                stat.AxisValueArray.AxisValue.insert(1,stat_weight);stat.AxisValueCount=len(stat.AxisValueArray.AxisValue)
                stream=io.BytesIO();font.save(stream);data=stream.getvalue()
            font=TTFont(io.BytesIO(data),recalcTimestamp=False)
            if font['OS/2'].usWeightClass!=weight:raise ValueError('Unexpected font weight '+face)
            resource='google-sans-'+face.lower()+'.ttf';(output/resource).write_bytes(data)
            rows.append(dict(file='GoogleSans-'+face+'.ttf',resource=resource,sha256=hashlib.sha256(data).hexdigest(),bytes=len(data),weight=weight,source_entry=entry,source_sha256=hashlib.sha256(original).hexdigest(),derived=face=='SemiBold',axes={'opsz':18,'wght':600,'GRAD':0} if face=='SemiBold' else None,static_stat_weight=600 if face=='SemiBold' else None))
    provenance=dict(repository='https://github.com/googlefonts/googlesans',revision='5c8f512c5fb42a7be099b951a7c097f96209c78e',release='v14.000',archive='https://github.com/googlefonts/googlesans/releases/download/v14.000/GoogleSans-v14.000.zip',archive_sha256=ARCHIVE_SHA256,files=rows,fonttools_version='4.67.0',license_source='https://github.com/google/fonts/blob/main/ofl/googlesans/OFL.txt',license_sha256='2b75ef20f13d83a7514aee452c4782c20cdc9ff2dee17600f44d37a06d4fb958')
    (output/'google-sans-provenance.json').write_text(json.dumps(provenance,indent=2)+'\n',encoding='utf-8')
    return provenance

if __name__=='__main__':
    parser=argparse.ArgumentParser();parser.add_argument('--archive',type=Path,required=True);parser.add_argument('--output',type=Path,required=True);parser.add_argument('--fonttools',type=Path)
    args=parser.parse_args()
    if args.fonttools:sys.path.insert(0,str(args.fonttools))
    print(json.dumps(generate(args.archive,args.output),indent=2))
