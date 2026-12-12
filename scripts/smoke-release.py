"""Check the production APK on the project AVDs without uninstalling previous versions."""
from pathlib import Path
import argparse
import hashlib
import re
import subprocess
import time
import xml.etree.ElementTree as ET


ROOT = Path(__file__).resolve().parents[1]
ADB = ROOT / 'tools/android-sdk/platform-tools/adb.exe'
AAPT = ROOT / 'tools/android-sdk/build-tools/35.0.0/aapt.exe'
GRADLE = (ROOT / 'app/build.gradle').read_text(encoding='utf-8')
VERSION = re.search(r"versionName '([^']+)'", GRADLE).group(1)
CODE = re.search(r'versionCode (\d+)', GRADLE).group(1)
PACKAGE = 'org.hachile.tongjitap'
TABS = ['连点', 'Wi-Fi', '随步', '更多']


def manifest(apk):
    info = subprocess.check_output([str(AAPT), 'dump', 'badging', str(apk)]).decode('utf-8')
    assert f"package: name='{PACKAGE}' versionCode='{CODE}' versionName='{VERSION}'" in info
    assert 'application-debuggable' not in info
    allowed = {'INTERNET', 'ACCESS_NETWORK_STATE', 'ACCESS_WIFI_STATE', 'CHANGE_WIFI_STATE',
               'FOREGROUND_SERVICE', 'FOREGROUND_SERVICE_MEDIA_PLAYBACK', 'VIBRATE',
               'POST_NOTIFICATIONS', 'RECEIVE_BOOT_COMPLETED', 'WAKE_LOCK'}
    actual = set(re.findall(r"uses-permission: name='android\.permission\.([^']+)'", info))
    assert actual == allowed, f'Unexpected permission changes: {actual ^ allowed}'
    assert "name='android.permission.CHANGE_WIFI_STATE' maxSdkVersion='28'" in info
    return hashlib.sha256(apk.read_bytes()).hexdigest()


def smoke(api, apk, digest, verify_live):
    serial = 'emulator-5556' if api == 26 else 'emulator-5558'
    avd = f'TongjiTap{api}'
    folder = ROOT / f'dist/checks/Release{api}/{VERSION}'
    folder.mkdir(parents=True, exist_ok=True)

    def adb(*args, binary=False):
        data = subprocess.check_output([str(ADB), '-s', serial, *args], timeout=90)
        return data if binary else data.decode('utf-8', 'replace').strip()

    if not (ROOT / 'tools/avds' / (avd + '.avd')).is_dir() or adb('emu', 'avd', 'name').splitlines()[0] != avd:
        raise RuntimeError('A project AVD is required')
    if adb('shell', 'getprop', 'ro.build.version.sdk') != str(api):
        raise RuntimeError('Wrong Android version')

    def installed():
        details = adb('shell', 'dumpsys', 'package', PACKAGE)
        uid = re.search(r'\b(?:userId|appId)=(\d+)', details)
        version = re.search(r'\bversionName=(\S+)', details)
        if version is None:
            return None, None
        assert uid, 'Installed app UID missing'
        return uid.group(1), version.group(1)

    def ui():
        for _ in range(4):
            dump = adb('exec-out', 'uiautomator', 'dump', '/dev/tty', binary=True)
            start, end = dump.find(b'<hierarchy'), dump.rfind(b'</hierarchy>')
            if 0 <= start < end:
                tree = ET.fromstring(dump[start:end + len(b'</hierarchy>')])
                nodes = [n for n in tree.iter('node') if n.get('package') == PACKAGE]
                if nodes:
                    return nodes
            time.sleep(.3)
        raise RuntimeError('No stable app UI. Check for system dialogs, a locked screen or an active timer.')

    def find(nodes, name):
        # Android 8 appends the current state to a switch's accessibility text.
        return next((n for n in nodes if name in (n.get('text'), n.get('content-desc'))
                     or (n.get('class') == 'android.widget.Switch' and n.get('text', '').startswith(name + ' '))), None)

    def expect(nodes, *names):
        missing = [name for name in names if find(nodes, name) is None]
        assert not missing, f'Missing controls: {missing}'

    def bounds(node):
        return list(map(int, re.findall(r'\d+', node.get('bounds'))))

    def tap(nodes, name):
        node = find(nodes, name)
        assert node is not None and node.get('enabled') == 'true', f'Cannot tap {name}'
        left, top, right, bottom = bounds(node)
        adb('shell', 'input', 'tap', str((left + right) // 2), str((top + bottom) // 2))
        time.sleep(.35)

    def capture(name):
        (folder / f'{name}.png').write_bytes(adb('exec-out', 'screencap', '-p', binary=True))

    old_uid, previous = installed()
    result = adb('install', '-r', str(apk))
    if 'Success' not in result:
        raise RuntimeError(result)
    uid, version = installed()
    assert version == VERSION and (old_uid is None or old_uid == uid), 'Upgrade failed'
    adb('shell', 'am', 'force-stop', PACKAGE)
    adb('shell', 'am', 'start', '-W', '-n', PACKAGE + '/.MainActivity')
    time.sleep(.7)
    nodes = ui()
    consent = find(nodes, '同意并进入')
    if consent is not None:
        assert consent.get('enabled') == 'false'
        capture('01-consent')
        checkbox = '我已阅读并理解功能、权限和风险说明'
        for _ in range(10):
            check = find(nodes, checkbox)
            if check is not None and check.get('enabled') == 'true':
                break
            scroll = next(n for n in nodes if n.get('scrollable') == 'true')
            left, top, right, bottom = bounds(scroll)
            x, margin = str((left + right) // 2), (bottom - top) // 8
            adb('shell', 'input', 'swipe', x, str(bottom - margin), x, str(top + margin), '250')
            nodes = ui()
        tap(nodes, checkbox)
        tap(ui(), '同意并进入')
        nodes = ui()
    elif previous is None:
        raise AssertionError('First launch skipped consent')

    if find(nodes, '稍后再学') is not None:
        expect(nodes, '设置连点步骤', '滑动调整音乐倍速', '设置 Wi-Fi 定时任务')
        capture('02-tutorial')
        tap(nodes, '稍后再学')
        nodes = ui()
    elif previous is None:
        raise AssertionError('First launch skipped tutorial')
    if find(nodes, '下次再说') is not None:
        tap(nodes, '下次再说')
        nodes = ui()
    tabs = [n.get('content-desc') for n in nodes if n.get('content-desc') in TABS]
    assert tabs == TABS, f'Unexpected tab order: {tabs}'
    screens = [
        ('03-clicker', ('目标应用', '循环次数', '点击步骤')),
        ('04-wifi', ('系统设置', '开启 Wi-Fi', '关闭 Wi-Fi', '倒计时', '开始计时' if api == 26 else '设置提醒')),
        ('05-music', ('调速设置', '曲库')),
        ('06-more', (VERSION, '检查更新', '自动更新提醒')),
    ]
    for name, (filename, controls) in zip(TABS, screens):
        tap(nodes, name)
        nodes = ui()
        expect(nodes, *controls)
        capture(filename)

    if verify_live:
        tap(nodes, '检查更新')
        deadline = time.monotonic() + 22
        while time.monotonic() < deadline:
            nodes = ui()
            if find(nodes, '关闭') is not None:
                break
        capture('07-update')
        expect(nodes, '当前已是最新版本', '下载最新版')
        tap(nodes, '关闭')

    result = (f'PASS: API {api}, {previous} -> {version}, uid={uid}, '
              f'consent={consent is not None}, four tabs, live update={verify_live}\nSHA256={digest}\n')
    (folder / 'release-result.txt').write_text(result, encoding='utf-8')
    print(result, flush=True)


if __name__ == '__main__':
    parser = argparse.ArgumentParser()
    parser.add_argument('--api', type=int, choices=(26, 36), action='append')
    parser.add_argument('--apk', type=Path, default=ROOT / f'dist/tongjitap-{VERSION}.apk')
    parser.add_argument('--verify-live', action='store_true', help='Check for updates after publishing Latest')
    args = parser.parse_args()
    checksum = manifest(args.apk)
    for api in args.api or (26, 36):
        smoke(api, args.apk, checksum, args.verify_live)
