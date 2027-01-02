"""Offline QCL 2 host checks. JDK 17, Python 3.9+ and the project's Gson 2.10.1 are required."""
from pathlib import Path
import argparse, hashlib, os, shutil, subprocess, sys, tempfile

HERE=Path(__file__).resolve().parent
JAVA=HERE.parent/'QCL/src/main/java/com/qcl/launcher'
GSON='4241c14a7727c34feea6507ec801318a3d4a90f070e4525681079fb94ee4c593'
TESTS={
    'utils.ProcessCompatTest':['utils/ProcessCompat'],
    'launcher.launch.check.LegacyAssetsTest':['launcher/launch/check/LegacyAssets'],
    'launcher.q2.LibraryTest':['launcher/q2/LibraryTransfer','launcher/q2/StorageLens','launcher/download/game/VersionKind'],
    'launcher.download.game.CatalogTest':['launcher/download/game/VersionCatalog','launcher/download/game/VersionManifest','launcher/download/game/VersionKind'],
    'update.UpdateTest':['update/UpdateJSON','update/LauncherVersion'],
    'auth.microsoft.DeviceTest':['auth/microsoft/MsaDeviceCode','auth/microsoft/XboxSession'],
    'auth.microsoft.RetryTest':[],
    'launcher.dialogs.account.PageTest':['launcher/dialogs/account/MicrosoftPages'],
    'launcher.server.ServerCheck':['launcher/server/ServerInstallTask','launcher/server/ServerProperties'],
    'launcher.starling.CatalogChecks':['launcher/starling/'+n for n in ('StarlingTrust','StarlingCatalog','StarlingNetwork','StarlingZip')],
    'launcher.setting.RuntimeTest':['launcher/setting/RuntimeProbe'],
    'utils.io.DownloadTest':['launcher/list/install/DownloadTaskListBean','launcher/download/game/InstallPaths','utils/io/DownloadBatch','utils/io/VerifiedDownload'],
}
def executable(name):
    if os.getenv('JAVA_HOME'):
        return Path(os.environ['JAVA_HOME'])/'bin'/(name+('.exe' if os.name=='nt' else ''))
    return shutil.which(name) or name

def classic(gson):
    tests=HERE/'qcl2zh/test'
    jars=[HERE.parent/'QCL/src/main/assets/qcl2zh'/name for name in
          ('bridge-text.jar','bridge-saves.jar','bridge-audio.jar','bridge-motion.jar')]
    sources=[JAVA/'localization'/(name+'.java') for name in ('LegacyFont','Catalog','LevelCheck','WorldStore','AgentFiles','Payload')]
    sources.append(JAVA/'launcher/setting/RuntimeProbe.java')
    with tempfile.TemporaryDirectory(prefix='q2-') as folder:
        root=Path(folder)
        cp=os.pathsep.join([str(root),str(gson.resolve()),*(str(jar) for jar in jars)])
        subprocess.run([executable('javac'),'-J-Xmx144m','-encoding','UTF-8','-proc:none','--release','8',
                        '-cp',cp,'-d',root,*sources,tests/'GL11.java',tests/'ClassicSmoke.java',tests/'HistoryTest.java',tests/'HumanMotionTest.java',
                        tests/'DomainRoutes.java'],check=True)
        subprocess.run([executable('java'),'-Xmx112m','-ea','-Dfile.encoding=UTF-8','-cp',cp,
                        'com.qcl.launcher.localization.ClassicSmoke',root,tests/'clients.tsv',jars[0]],check=True)
        subprocess.run([executable('java'),'-Xmx96m','-ea','-Dfile.encoding=UTF-8','-cp',cp,
                        'com.qcl.launcher.localization.HistoryTest',root,tests/'clients.tsv'],check=True)
        subprocess.run([executable('java'),'-Xmx48m','-ea','-cp',cp,
                        'dev.qcl2.zh.HumanMotionTest'],check=True)
        # The agent requires an ASCII directory without spaces; set TMPDIR/TEMP if needed.
        subprocess.run([executable('java'),'-Xmx64m','-ea','-Dfile.encoding=UTF-8','-cp',cp,
                        'com.qcl.launcher.localization.DomainRoutes',root,jars[0].parent],check=True)

def main():
    p=argparse.ArgumentParser(description=__doc__)
    p.add_argument('--gson',type=Path,help='Path to the local Gson 2.10.1 jar (or use the existing Gradle cache)')
    p.add_argument('apk',nargs='*',type=Path,help='Optionally check exact 1.7.6 native and control payloads')
    p.add_argument('--classic-only',action='store_true',help='Test legacy text, save selection, motion and independent bridge loading')
    args=p.parse_args()
    gson=args.gson
    if not gson:
        cache=Path(os.environ['GRADLE_USER_HOME']) if os.getenv('GRADLE_USER_HOME') else Path.home()/'.gradle'
        gson=next((cache/'caches/modules-2/files-2.1/com.google.code.gson/gson/2.10.1').glob('*/gson-2.10.1.jar'),None)
    if not gson or not gson.is_file() or hashlib.sha256(gson.read_bytes()).hexdigest()!=GSON:
        p.error('Supply --gson pointing to the unmodified Gson 2.10.1 jar used to build QCL 2.')
    classic(gson)
    if args.classic_only:return
    subprocess.run([sys.executable,'-B',HERE/'alpha_tests/contrast.py'],check=True)
    subprocess.run([sys.executable,'-B',HERE/'verify_input.py',*args.apk],check=True)
    subprocess.run([sys.executable,'-B',HERE/'renderer/verify_gl4es.py',*args.apk],check=True)
    sources=[JAVA/(name+'.java') for names in TESTS.values() for name in names]
    fixtures=[HERE/'alpha_tests'/(cls.split('.')[-1]+'.java') for cls in TESTS]
    fixtures += [HERE/'alpha_tests'/f for f in ('FeedTest.java','Log.java','ServerProcess.java')]
    with tempfile.TemporaryDirectory(prefix='qcl2-test-') as temp:
        root=Path(temp)
        cp=os.pathsep.join([str(root),str(gson.resolve())])
        subprocess.run([executable('javac'),'-J-Xmx160m','-encoding','UTF-8','-proc:none','--release','8',
                        '-cp',cp,'-d',root,*sources,*fixtures],check=True)
        for cls in TESTS:
            work=root/cls
            work.mkdir()
            subprocess.run([executable('java'),'-Xmx120m','-ea','-Dfile.encoding=UTF-8','-cp',cp,
                            'com.qcl.launcher.'+cls,work],check=True)
        subprocess.run([executable('java'),'-Xmx96m','-ea','-Dfile.encoding=UTF-8','-cp',cp,
                        'com.qcl.launcher.update.FeedTest',HERE/'qcl2_version.example.json',*args.apk],check=True)
    print('PASS: QCL 2 Alpha host checks (no live accounts, game servers or physical devices)')
if __name__=='__main__':
    main()
