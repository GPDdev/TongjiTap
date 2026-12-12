"""Run debug checks on a disposable project AVD without changing system permissions."""
from pathlib import Path
import argparse
import re
import subprocess


ROOT = Path(__file__).resolve().parents[1]
ADB = ROOT / 'tools/android-sdk/platform-tools/adb.exe'
RUNNER = 'org.hachile.tongjitap.test/org.hachile.tongjitap.DeviceChecks'


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument('--serial', required=True)
    parser.add_argument('--suite', choices=('regression', 'formal', 'integration', 'onboarding'), default='regression')
    parser.add_argument('--upgrade-from', help='Also check the live GitHub release against this older version')
    args = parser.parse_args()
    if not re.fullmatch(r'emulator-\d+', args.serial):
        raise SystemExit('A project emulator is required.')

    def adb(*command):
        return subprocess.check_output([str(ADB), '-s', args.serial, *command],
                                       cwd=ROOT, timeout=90).decode('utf-8', 'replace').strip()

    avd = adb('emu', 'avd', 'name').splitlines()[0]
    match = re.fullmatch(r'TongjiTap(?:Checks)?(26|36)', avd)
    if not match or not (ROOT / 'tools/avds' / (avd + '.avd')).is_dir():
        raise SystemExit('Unexpected AVD ' + avd)
    if adb('shell', 'getprop', 'ro.build.version.sdk') != match.group(1):
        raise SystemExit('AVD Android version mismatch')
    packages = [
        ROOT / 'app/build/outputs/apk/debug/app-debug.apk',
        ROOT / 'app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk',
        ROOT / 'fixture/build/outputs/apk/debug/fixture-debug.apk',
    ]
    if not all(path.is_file() for path in packages):
        raise SystemExit('Build :app:assembleDebug :app:assembleDebugAndroidTest :fixture:assembleDebug first.')
    for path in packages:
        if 'Success' not in adb('install', '-r', str(path)):
            raise SystemExit(f'Could not install {path.name}')
    options = ['-e', 'suite', args.suite]
    if args.upgrade_from:
        options.extend(['-e', 'upgradeFrom', args.upgrade_from])
    output = adb('shell', 'am', 'instrument', '-w', '-r', *options, RUNNER)
    folder = ROOT / 'dist/checks' / avd / args.suite
    folder.mkdir(parents=True, exist_ok=True)
    (folder / 'device-result.txt').write_text(output, encoding='utf-8')
    print(output)
    if f'PASS: {args.suite} ' not in output or 'FAIL:' in output:
        raise SystemExit(f'Device checks failed. See {folder}')


if __name__ == '__main__':
    main()
