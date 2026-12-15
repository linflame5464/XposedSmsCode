"""Install this project's signed Release with its matching Android 13+ dex metadata.

Run after :app:assembleRelease. Pass explicit adb serials; never targets all devices.
"""
import argparse
import hashlib
from pathlib import Path
import re
import subprocess
import zipfile


ROOT = Path(__file__).resolve().parents[1]
OUTPUT = ROOT / 'app/build/outputs'
APK = OUTPUT / 'apk/release/XposedSmsCode.apk'
PACKAGE = 'com.linflame.xposedsmscode'
THEME = PACKAGE + '.ui.screen.theme.'
PAGES = ('ThemeScreenKt', 'ThemeScreenMaterialKt', 'ThemeScreenMiuixKt')


def dex_metadata():
    with zipfile.ZipFile(APK) as apk:
        metadata = apk.read('assets/dexopt/baseline.profm')
    for path in APK.parent.glob('baselineProfiles/*/XposedSmsCode.dm'):
        with zipfile.ZipFile(path) as dm:
            if (dm.read('primary.prof').startswith(b'pro\x00015\x00') and
                    dm.read('primary.profm') == metadata):
                return path
    raise RuntimeError('Rebuild the Release APK and dex metadata together.')


def install(serial, dm):
    def adb(*args):
        return subprocess.check_output(['adb', '-s', serial, *args], text=True, encoding='utf-8', timeout=120).strip()

    if int(adb('shell', 'getprop', 'ro.build.version.sdk')) < 33:
        raise RuntimeError('Android 13+ required')
    print(serial, adb('install-multiple', '-r', str(APK), str(dm)))
    paths = adb('shell', 'pm', 'path', PACKAGE).splitlines()
    apk = next(line.removeprefix('package:') for line in paths if line.endswith('/base.apk'))
    if adb('shell', 'sha256sum', apk).split()[0] != hashlib.sha256(APK.read_bytes()).hexdigest():
        raise RuntimeError('Installed APK does not match Release')
    status = adb('shell', 'pm', 'art', 'dump', PACKAGE)
    print('\n'.join(s.strip() for s in status.splitlines() if 'status=' in s))
    if not re.search(r'\[status=speed(?:-profile)?\]', status):
        raise RuntimeError('ART did not confirm ahead-of-time compilation')
    if adb('shell', 'id', '-u') != '0':
        print('Skipping private ART profile inspection: adb is not root.')
        return
    mapping = (OUTPUT / 'mapping/release/mapping.txt').read_text(encoding='utf-8')
    profile = adb('shell', 'profman', '--dump-classes-and-methods',
                  f'--profile-file=/data/misc/profiles/ref/{PACKAGE}/primary.prof',
                  f'--apk={apk}', f'--dex-location={apk}')
    for page in PAGES:
        label = re.escape(THEME + page)
        mapped = re.search(rf'^{label} -> (\S+):$', mapping, re.M)
        if not mapped:
            raise RuntimeError(f'No Release class mapping for {page}')
        cls = re.escape(mapped[1].replace('.', '/'))
        count = len(re.findall(rf'^H[SP]*L{cls};->', profile, re.M))
        print(f'{page}: {count} hot method entries in ART reference profile')
        if not count:
            raise RuntimeError(f'No hot methods for {page}')


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('serial', nargs='+', help='adb device serial')
    args = parser.parse_args()
    metadata = dex_metadata()
    for device in args.serial:
        install(device, metadata)
