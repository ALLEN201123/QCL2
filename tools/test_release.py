"""Offline update metadata regression. All hypothetical versions stay in memory."""
from copy import deepcopy
from pathlib import Path
import json, hashlib, sys, unittest
from unittest.mock import patch
sys.path.insert(0,str(Path(__file__).resolve().parent))
import qcl2_release as q

def entry(name,code):
    v,_,_=q.release(name,code)
    return dict(v,notes='更新 · 测试',artifacts={k:{'bytes':n,'sha256':'d'*64} for n,k in enumerate(q.ABI,1)})

class ChannelTests(unittest.TestCase):
    def setUp(self):
        self.first=q.advance(None,entry('Alpha 1.0.0',1))
    def test_names(self):
        for n,channel,tag,prefix in [('Alpha 1.0.1','alpha','qcl2-alpha-1.0.1','QCL2-Alpha-1.0.1'),
                                     ('Beta 1.1.0','beta','qcl2-beta-1.1.0','QCL2-Beta-1.1.0'),
                                     ('1.1.0','stable','qcl2-1.1.0','QCL2-1.1.0')]:
            v,t,p=q.release(n,2)
            self.assertEqual((channel,tag,prefix),(v['channel'],t,p))
    def test_next(self):
        state=self.first
        for code,name in enumerate(['Alpha 1.0.1','Beta 1.1.0','1.1.0','Alpha 1.2.0'],2):
            state=q.advance(state,entry(name,code))
            self.assertEqual(q.parse(q.encode(state)),state)
        self.assertEqual([r['versionCode'] for r in q.validate(state)],[5,4,3])
        self.assertEqual([r['versionCode'] for r in q.validate(self.first)],[1])
    def test_non_increasing(self):
        for n,c in [('Alpha 1.0.0',2),('Beta 1.0.0',1),('1.0.0',1)]:
            with self.assertRaises(ValueError):q.advance(self.first,entry(n,c))
    def test_wrong_package_and_schema(self):
        for name,val in [('schema',1),('schema',2.0),('packageName','com.qcl.launcher'),('releases',[])]:
            with self.assertRaises(ValueError):q.encode(dict(self.first,**{name:val}))
    def test_wrong_version(self):
        for name in ['Alpha 1.0', 'alpha 1.0.0', 'v1.0.0', '1.0.0/../', 'Alpha 1.2.3\n','1.0.0-RC']:
            with self.assertRaises(ValueError):q.release(name,2)
        for code in [0,-1,True,2147483648,1.5]:
            with self.assertRaises(ValueError):q.release('1.0.0',code)
    def test_malformed_artifact(self):
        for key,val in [('sha256','d'*63),('bytes',True),('bytes',0),('bytes',768*1024**2+1),('url','https://example.invalid/')]:
            record=deepcopy(self.first)
            record['releases'][0]['artifacts']['arm64'][key]=val
            with self.assertRaises(ValueError):q.encode(record)
    def test_missing_abi(self):
        for abi in q.ABI:
            r=deepcopy(self.first)
            del r['releases'][0]['artifacts'][abi]
            with self.assertRaises(ValueError):q.encode(r)
    def test_malformed_feed(self):
        for raw in [b'bad',b'a'*65537,b'{"schema":2,"schema":2}']:
            with self.assertRaises(ValueError):q.parse(raw)
        for key,val in [('channel','stable'),('notes',''),('notes','🧱'*1001)]:
            r=deepcopy(self.first)
            r['releases'][0][key]=val
            with self.assertRaises(ValueError):q.encode(r)
    def test_snapshot_follows_build(self):
        item=q.parse(q.SAMPLE.read_bytes())['releases'][0]
        identity,_,_=q.current()
        for key,val in identity.items():self.assertEqual(item[key],val)
    def test_repo_endpoints(self):
        where=Path('QCL/src/main/java/com/qcl/launcher/update')
        urls=(q.ROOT/where/'UpdateChecker.java').read_text('utf8')
        downloads=(q.ROOT/where/'LauncherVersion.java').read_text('utf8')
        self.assertIn(q.RAW,urls);self.assertIn(q.CONTENTS,urls)
        self.assertIn('https://github.com/'+q.REPO+'/releases/download/',downloads)
        self.assertNotIn('/Quanta-Craft-Launcher/',urls+downloads)
    def test_release_checksums_and_fallback(self):
        item=self.first['releases'][0]
        _,tag,prefix=q.release(item['versionName'],item['versionCode'])
        entries=[]
        for key,a in item['artifacts'].items():
            n=prefix+'-'+key+'.apk'
            entries.append(dict(name=n,size=a['bytes'],digest='sha256:'+a['sha256'],state='uploaded',
                browser_download_url='https://github.com/'+q.REPO+'/releases/download/'+tag+'/'+n))
        sums=q.checksum_bytes(item,prefix,'a'*64)
        self.assertEqual(len(sums.decode().splitlines()),6)
        entries.extend([dict(name=prefix+'-source.zip',size=42,state='uploaded',digest='sha256:'+'a'*64),
            dict(name='SHA256SUMS.txt',size=len(sums),state='uploaded',digest='sha256:'+hashlib.sha256(sums).hexdigest())])
        published=dict(tag_name=tag,draft=False,prerelease=True,assets=entries,html_url='offline fixture')
        def fake(url,mime,limit):
            if url==q.API+'/releases/tags/'+tag:return json.dumps(published).encode()
            if url==q.CONTENTS:self.assertEqual(mime,'application/vnd.github.raw+json')
            else:self.assertEqual(url,q.RAW)
            return q.encode(self.first)
        with patch.object(q,'fetch',side_effect=fake) as stub:
            q.verify_online(self.first,True)
            self.assertEqual(stub.call_count,3)
            for field in ['draft','prerelease']:
                published[field]=not published[field]
                with self.assertRaises(ValueError):q.verify_online(self.first,False)
                published[field]=not published[field]
            for index in [0,5,6]:
                prior=entries[index]['digest'];entries[index]['digest']='sha256:'+'b'*64
                with self.assertRaises(ValueError):q.verify_online(self.first,False)
                entries[index]['digest']=prior
            entries[0]['browser_download_url']='https://example.invalid/example.apk'
            with self.assertRaises(ValueError):q.verify_online(self.first,False)
if __name__=='__main__':unittest.main(verbosity=2)
