"""Run the real-emulator suite with temporary test credentials (never commit a credential file)."""
import argparse, os, subprocess, sys
from pathlib import Path
parser=argparse.ArgumentParser()
parser.add_argument('--email', default=os.environ.get('ANDROID_TEST_EMAIL'))
parser.add_argument('--password', default=os.environ.get('ANDROID_TEST_PASSWORD'))
args=parser.parse_args()
if not args.email or not args.password:parser.error('Supply temporary ADMIN test credentials via ANDROID_TEST_EMAIL / ANDROID_TEST_PASSWORD')
root=Path(__file__).resolve().parents[1]
adb=Path(os.environ.get('ANDROID_HOME',str(Path(os.environ['LOCALAPPDATA'])/'Android/Sdk')))/'platform-tools/adb.exe'
for apk in [root/'app/build/outputs/apk/debug/app-debug.apk',root/'app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk']:
 subprocess.run([str(adb),'install','-r',str(apk)],check=True)
result=subprocess.run([str(adb),'shell','am','instrument','-w','-e','email',args.email,'-e','password',args.password,'ru.mirea.fitness.android.debug.test/androidx.test.runner.AndroidJUnitRunner'],capture_output=True,text=True,encoding='utf-8',errors='replace')
output=(result.stdout+result.stderr).replace(args.password,'[redacted]')
print(output)
sys.exit(0 if result.returncode==0 and 'OK (3 tests)' in output and 'FAILURES' not in output else 1)
