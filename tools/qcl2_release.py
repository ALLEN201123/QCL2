"""QCL 2 manual release checks. No token, signing key, Git write, deployment or scheduled job."""
from pathlib import Path
import argparse, hashlib, json, os, re, subprocess, sys, urllib.request, zipfile

ROOT=Path(__file__).resolve().parents[1]
PUBLIC=ROOT/'docs/releases/qcl2_version.json'
SAMPLE=ROOT/'tools/qcl2_version.example.json'
REPO='ALLEN201123/QCL2'
API='https://api.github.com/repos/'+REPO
RAW='https://raw.githubusercontent.com/'+REPO+'/main/docs/releases/qcl2_version.json'
CONTENTS=API+'/contents/docs/releases/qcl2_version.json'
APP='com.qcl.launcher.v2'
CERT='2c319796bc0bb73bf1e4b67b909226ebf828d14adffc05c36a93d6cabe91473b'
ABI={'arm64':'arm64-v8a','arm':'armeabi-v7a','x86_64':'x86_64','x86':'x86','universal':None}
LIMIT=65536

def require(ok,reason):
    if not ok:raise ValueError(reason)

def release(name,code):
    require(type(code) is int and 0<code<=2100000000,'versionCode outside Android range')
    require(isinstance(name,str) and re.fullmatch(r'(?:(Alpha|Beta) )?[0-9]{1,3}\.[0-9]{1,3}\.[0-9]{1,4}',name),'Invalid versionName')
    channel=name.split()[0].lower() if ' ' in name else 'stable'
    title=name.replace(' ','-')
    return dict(versionCode=code,versionName=name,channel=channel), 'qcl2-'+title.lower(),'QCL2-'+title

def current():
    gradle=(ROOT/'QCL/build.gradle').read_text('utf-8')
    def one(expr):
        m=re.findall(expr,gradle,re.M)
        require(len(m)==1,'Check build.gradle: '+expr);return m[0]
    require(one(r'^\s*applicationId "([^"]+)"\s*$')==APP,'Wrong application ID')
    return release(one(r'^\s*versionName "([^"]+)"\s*$'),int(one(r'^\s*versionCode ([0-9]+)\s*$')))

def validate(data):
    require(isinstance(data,dict) and set(data)=={'schema','packageName','releases'},'Bad feed structure')
    require(type(data['schema']) is int and data['schema']==2 and data['packageName']==APP,'Bad feed identity')
    items=data['releases']
    require(isinstance(items,list) and 1<=len(items)<=3,'Keep only newest entry per channel')
    channels=set();last=2100000001
    for item in items:
        require(isinstance(item,dict) and set(item)=={'versionCode','versionName','channel','artifacts','notes'},'Bad release fields')
        identity,_,_=release(item['versionName'],item['versionCode'])
        require(item['channel']==identity['channel'] and item['channel'] not in channels,'Channel mismatch/duplicate')
        channels.add(item['channel'])
        require(item['versionCode']<last,'Codes must be unique and descending')
        last=item['versionCode']
        notes=item['notes']
        require(isinstance(notes,str) and notes.strip() and len(notes.encode('utf-16-le'))<=4000,'Blank or long notes')
        arts=item['artifacts']
        require(isinstance(arts,dict) and set(arts)==set(ABI),'Five APK variants required')
        for key,asset in arts.items():
            require(isinstance(asset,dict) and set(asset)=={'bytes','sha256'},key+': bad asset fields')
            require(type(asset['bytes']) is int and 0<asset['bytes']<=768*1024**2,key+': invalid size')
            require(isinstance(asset['sha256'],str) and re.fullmatch('[a-f0-9]{64}',asset['sha256']),key+': bad SHA-256')
    return items

def encode(data):
    validate(data)
    b=(json.dumps(data,ensure_ascii=False,indent=2)+'\n').encode('utf-8')
    require(len(b)<=LIMIT,'Feed exceeds 64 KiB');return b

def parse(b):
    require(len(b)<=LIMIT,'Feed exceeds 64 KiB')
    def unique(pairs):
        obj=dict(pairs);require(len(obj)==len(pairs),'Duplicate JSON keys');return obj
    obj=json.loads(b.decode('utf8'),object_pairs_hook=unique)
    validate(obj);return obj

def advance(old,new):
    rows=validate(old) if old else []
    if rows:
        require(new['versionCode']>rows[0]['versionCode'],'Bump versionCode above every public channel')
        require(not any(t['versionName']==new['versionName'] for t in rows),'Never reuse a release tag')
    result={'schema':2,'packageName':APP,'releases':[new]+[r for r in rows if r['channel']!=new['channel']]}
    validate(result);return result

def digest(file):
    h=hashlib.sha256()
    with file.open('rb') as f:
        for block in iter(lambda:f.read(1024**2),b''):h.update(block)
    return {'bytes':file.stat().st_size,'sha256':h.hexdigest()}

def command(argv,cwd=None):
    p=subprocess.run([str(a) for a in argv],capture_output=True,cwd=cwd)
    require(p.returncode==0,Path(argv[0]).name+' failed: '+p.stderr.decode('utf-8','replace')[-500:])
    return p.stdout.decode('utf8','replace')

def inspect(directory,tools,identity,prefix):
    exe='.exe' if os.name=='nt' else ''
    j=os.getenv('JAVA_HOME')
    java=Path(j)/'bin'/('java'+exe) if j else 'java'+exe
    assets={}
    for key,native in ABI.items():
        p=directory/(prefix+'-'+key+'.apk')
        require(p.is_file() and not p.is_symlink(),str(p)+' missing or symlink')
        require(p.stat().st_size<=768*1024**2,p.name+': too large')
        certs=command([java,'-Xmx144m','-jar',tools/'lib/apksigner.jar','verify','--verbose','--print-certs',p])
        require(re.findall(r'Signer #\d+ certificate SHA-256 digest: ([a-f0-9]{64})',certs)==[CERT],p.name+': unexpected signer')
        require('Verified using v2 scheme (APK Signature Scheme v2): true' in certs,p.name+': v2 missing')
        # Old Windows aapt rejects non-ASCII command-line paths; keep just the ASCII APK name.
        command([tools.resolve()/('zipalign'+exe),'-c','4',p.name],cwd=p.parent)
        badge=command([tools.resolve()/('aapt'+exe),'dump','badging',p.name],cwd=p.parent)
        pkg=re.search(r"^package: name='([^']+)' versionCode='([^']+)' versionName='([^']+)'",badge,re.M)
        require(pkg and pkg.groups()==(APP,str(identity['versionCode']),identity['versionName']),p.name+': wrong package/version')
        require('application-debuggable' not in badge and "application-label:'QCL 2'" in badge,p.name+': wrong build type')
        abis={native} if native else {v for v in ABI.values() if v}
        with zipfile.ZipFile(p) as z:
            libs={n.split('/')[1]for n in z.namelist() if n.startswith('lib/') and n.endswith('.so')}
            require(libs==abis and all('lib/'+a+'/libpojavexec.so' in z.namelist() for a in abis),p.name+': ABI mismatch')
        assets[key]=digest(p)
        print('OK',p.name,assets[key]['bytes'],assets[key]['sha256'])
    return assets

class Strict(urllib.request.HTTPRedirectHandler):
    def redirect_request(self,*args):return None

def fetch(url,mime,limit):
    req=urllib.request.Request(url,headers={'Accept':mime,'User-Agent':'QCL2-Android'})
    with urllib.request.build_opener(Strict).open(req,timeout=35) as res:
        require(res.status==200,'Non-200 '+url)
        body=res.read(limit+1)
    require(len(body)<=limit,'Large response: '+url)
    return body

def checksum_bytes(item,prefix,source_sha):
    entries=[(prefix+'-'+k+'.apk',a['sha256']) for k,a in item['artifacts'].items()]
    entries.append((prefix+'-source.zip',source_sha))
    return ''.join(h+'  '+n+'\n' for n,h in sorted(entries)).encode('ascii')

def checksums(directory,item,prefix):
    source=directory/(prefix+'-source.zip')
    require(not source.is_symlink() and zipfile.is_zipfile(source),'Supply the corresponding source ZIP')
    with zipfile.ZipFile(source) as z:
        for file in ('LICENSE','QCL/build.gradle','tools/qcl2_release.py','tools/qcl2_version.example.json'):
            require(z.read(prefix+'/'+file)==(ROOT/file).read_bytes(),'Source ZIP mismatch: '+file)
        require(not any(n.lower().endswith(('.p12','.pfx','.jks','.keystore','.dpapi','.apk','.pem','.key')) or
            not n.startswith(prefix+'/') or '..' in Path(n).parts for n in z.namelist()),'Unexpected source ZIP path')
    content=checksum_bytes(item,prefix,digest(source)['sha256'])
    path=directory/'SHA256SUMS.txt'
    require(ROOT not in path.resolve().parents and not path.is_symlink(),'Checksums belong outside checkout')
    if not path.exists():
        with path.open('xb') as out:out.write(content)
    require(path.read_bytes()==content,'Existing checksum list differs; use a fresh staging folder')
    print(path,len(content),hashlib.sha256(content).hexdigest())

def verify_online(data,live):
    item=validate(data)[0];_,tag,prefix=release(item['versionName'],item['versionCode'])
    rel=json.loads(fetch(API+'/releases/tags/'+tag,'application/vnd.github+json',2*1024**2))
    require(rel['tag_name']==tag and not rel['draft'] and rel['prerelease']==(item['channel']!='stable'),'Wrong GitHub release flags')
    assets={a['name']:a for a in rel['assets']}
    expected={prefix+'-'+a+'.apk':v for a,v in item['artifacts'].items()}
    require(set(expected)=={n for n in assets if n.lower().endswith('.apk')},'APK set mismatch')
    for filename,descriptor in expected.items():
        a=assets[filename]
        require(a['state']=='uploaded' and a['size']==descriptor['bytes'] and a.get('digest')=='sha256:'+descriptor['sha256'],filename+': GitHub digest mismatch')
        require(a['browser_download_url']=='https://github.com/'+REPO+'/releases/download/'+tag+'/'+filename,'Unexpected download URL')
    for name in [prefix+'-source.zip','SHA256SUMS.txt']:
        require(assets.get(name,{}).get('state')=='uploaded' and assets[name]['size']>0,name+' unavailable')
    src=assets[prefix+'-source.zip'].get('digest') or ''
    require(re.fullmatch(r'sha256:[0-9a-f]{64}',src),'Source digest missing')
    expected_sum=checksum_bytes(item,prefix,src.split(':')[1])
    require(assets['SHA256SUMS.txt'].get('digest')=='sha256:'+hashlib.sha256(expected_sum).hexdigest(),'Bad checksum list')
    print('OK public GitHub release:',rel['html_url'])
    if live:
        for url,accept in [(RAW,'*/*'),(CONTENTS,'application/vnd.github.raw+json')]:
            require(parse(fetch(url,accept,LIMIT))==data,'Metadata differs at '+url)
            print('OK published index:',url)

def main():
    cli=argparse.ArgumentParser(description=__doc__)
    cli.add_argument('action',choices=['prepare','check','sums','published','live'])
    cli.add_argument('--file',type=Path,help='Metadata input (defaults to docs/releases/qcl2_version.json); for prepare: NEW file outside repository')
    cli.add_argument('--apks',type=Path,help='Directory containing all signed APKs')
    cli.add_argument('--build-tools',type=Path,help='Android SDK build-tools/34.0.0')
    cli.add_argument('--notes',type=Path,help='UTF-8 update message')
    args=cli.parse_args()
    path=args.file or PUBLIC
    identity,tag,prefix=current()
    print('Release',tag,'versionCode',identity['versionCode'])
    if args.action=='prepare':
        require(args.file and args.apks and args.notes,'Specify --file, --apks and --notes')
        require(not path.exists() and ROOT not in path.resolve().parents,'Write a NEW review file outside the checkout')
        prior=parse(PUBLIC.read_bytes()) if PUBLIC.is_file() else None
        require(prior or identity['versionCode']==1,'Existing public index required for subsequent releases')
        previous=validate(prior) if prior else []
        require(not previous or identity['versionCode']>previous[0]['versionCode'],'Version code already public')
    else:
        data=parse(path.read_bytes())
        newest=validate(data)[0]
        require(all(newest[k]==v for k,v in identity.items()),'Build and newest index entry differ')
    if args.apks:
        sdk=os.getenv('ANDROID_HOME') or os.getenv('ANDROID_SDK_ROOT')
        require(args.build_tools or sdk,'Specify --build-tools or ANDROID_HOME')
        tools=args.build_tools or Path(sdk)/'build-tools/34.0.0'
        assets=inspect(args.apks,tools,identity,prefix)
    if args.action=='prepare':
        notes=args.notes.read_text('utf-8-sig').strip()
        data=advance(prior,dict(identity,notes=notes,artifacts=assets))
        content=encode(data)
        with path.open('xb') as f:f.write(content)
        require(path.read_bytes()==content and parse(path.read_bytes())==data,'Readback differs')
        print('Review locally. No deployment:',path,len(content),hashlib.sha256(content).hexdigest())
    elif args.apks:require(assets==newest['artifacts'],'Binaries differ from index')
    if args.action=='sums':
        require(args.apks and path.read_bytes()==SAMPLE.read_bytes(),'Use --apks and the exact build snapshot')
        checksums(args.apks,newest,prefix)
    if args.action in ('published','live'):verify_online(data,args.action=='live')
    print('PASS',tag,args.action)

if __name__=='__main__':
    try:main()
    except (OSError,KeyError,ValueError,zipfile.BadZipFile) as error:
        sys.exit('FAIL: '+str(error))
