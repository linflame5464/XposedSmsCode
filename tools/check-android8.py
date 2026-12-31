"""Check Android 8 compatibility without generating or installing a lower-minSdk APK."""
from collections import Counter
import os
from pathlib import Path
import re
import subprocess
import xml.etree.ElementTree as ET
from zipfile import ZipFile


ROOT = Path(__file__).resolve().parents[1]
APP = ROOT / 'app'
BUILD = APP / 'build'
INTERMEDIATES = BUILD / 'intermediates'
ANDROID = '{http://schemas.android.com/apk/res/android}'
GRADLE = ROOT / ('gradlew.bat' if os.name == 'nt' else 'gradlew')


def gradle(*args):
    subprocess.run([str(GRADLE), '--console=plain', *args], cwd=ROOT, check=True)


def min_sdk(manifest):
    sdk = ET.parse(manifest).find('uses-sdk')
    return int(sdk.get(ANDROID + 'minSdkVersion', '1')) if sdk is not None else 1


def manifest_checks(audit=False):
    manifest = INTERMEDIATES / 'merged_manifest/release/processReleaseMainManifest/AndroidManifest.xml'
    minimum = min_sdk(manifest)
    print(f'{"Audit" if audit else "Release"} minSdk: {minimum}', flush=True)
    if audit and minimum != 26:
        raise RuntimeError('Audit must merge an API 26 manifest')
    blocked = minimum != 26
    report = BUILD / 'outputs/logs/manifest-merger-release-report.txt'
    libraries = dict(re.findall(r'^MERGED from \[([^\]]+)\] (.+?AndroidManifest\.xml):',
                                report.read_text(encoding='utf-8'), re.MULTILINE))
    if not libraries:
        raise RuntimeError('No dependency manifests found in the merge report')
    if ':miuix-blur-compat' not in libraries or any(':miuix-blur-android:' in name for name in libraries):
        raise RuntimeError('Expected the API 26 Blur adapter, not the upstream Android AAR')
    for name, path in sorted(libraries.items()):
        sdk = min_sdk(path)
        if sdk > 26:
            print(f'Dependency requires API {sdk}: {name}')
            blocked = True

    return blocked


def release_checks():
    blocked = manifest_checks()
    jar = INTERMEDIATES / 'merged_java_res/release/mergeReleaseJavaResource/base.jar'
    with ZipFile(jar) as resources:
        for name in ('LICENSE.txt', 'NOTICE.txt'):
            if not resources.read(f'META-INF/miuix-blur/{name}'):
                raise RuntimeError(f'Missing MIUIX Blur {name}')
        props = resources.read('META-INF/xposed/module.prop').decode().splitlines()
        for key in ('minApiVersion', 'targetApiVersion'):
            if f'{key}=102' not in props:
                raise RuntimeError(f'Unexpected {key} in merged module.prop')
    print('Merged LibXposed min/target: 102/102')
    if 'de.robv.android.xposed:api:' in (APP / 'build.gradle').read_text(encoding='utf-8'):
        print('Legacy Xposed dependency still declared')
        blocked = True
    sources = APP / 'src/main/java'
    for path in sorted(sources.rglob('*')):
        if path.suffix in ('.java', '.kt') and 'de.robv.android.xposed.' in path.read_text(encoding='utf-8'):
            print('Legacy Xposed reference:', path.relative_to(sources))
            blocked = True
    return blocked


def lint_checks():
    model = INTERMEDIATES / 'incremental/lintAnalyzeRelease/release.xml'
    if ET.parse(model).getroot().get('minSdkVersion') != '26':
        raise RuntimeError('Lint did not analyze API 26')
    report = ET.parse(BUILD / 'reports/android8-lint.xml')
    counts = Counter()
    for item in report.findall('issue'):
        issue = item.get('id')
        if issue not in ('NewApi', 'InlinedApi'):
            raise RuntimeError(f'Unexpected lint issue {issue}: {item.get("message")}')
        location = item.find('location')
        filename = Path(location.get('file')).name
        counts[issue] += 1
        print(f'{issue} {filename}:{location.get("line")}')
    print('Lint findings:', dict(counts), flush=True)
    return bool(counts)


if __name__ == '__main__':
    compile_tasks = [':app:processReleaseManifestForPackage', ':app:compileReleaseJavaWithJavac']
    try:
        gradle('-I', 'tools/android8-lint.gradle', *compile_tasks, ':app:lintRelease')
        audit_blockers = manifest_checks(audit=True)
        candidates = lint_checks()
    finally:
        # Restore the normal variant's intermediates, even after a failed audit.
        gradle(':app:test', ':miuix-blur-compat:test', ':miuix-blur-compat:lintRelease',
               ':app:mergeReleaseJavaResource', *compile_tasks)
    if release_checks() or audit_blockers or candidates:
        print('Compatibility review required. No APK generated.')
        raise SystemExit(2)
    print('Static checks passed. Device validation still required.')
