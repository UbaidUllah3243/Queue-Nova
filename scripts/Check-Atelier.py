"""Offline inspection. Never print real Firebase configuration values."""
from pathlib import Path
from hashlib import sha256
from struct import unpack_from
from zipfile import ZipFile
import json

root = Path(__file__).resolve().parents[1]
outputs = root / 'app/build/outputs/apk'
debug = outputs / 'debug/app-debug.apk'
release = outputs / 'release/app-release-unsigned.apk'


def check(condition, message):
    if not condition:
        raise SystemExit(message)


def contains(data, value):
    return any(value.encode(enc) in data for enc in ('utf8', 'utf-16le'))


def elf(data):
    check(data[:4] == b'\x7fELF' and data[5] == 1, 'Unexpected ELF')
    wide = data[4] == 2
    offset = unpack_from('<Q' if wide else '<I', data, 32 if wide else 28)[0]
    size, count = unpack_from('<HH', data, 54 if wide else 42)
    loads = []
    for i in range(count):
        segment = unpack_from('<IIQQQQQQ' if wide else '<IIIIIIII', data, offset + i * size)
        if segment[0] == 1:
            file_offset, virtual = segment[2:4] if wide else segment[1:3]
            check(segment[-1] >= 16384 and (file_offset - virtual) % 16384 == 0, 'Misaligned LOAD')
            loads.append(segment[-1])
    check(loads, 'Missing LOAD')
    return loads


def inspect(apk, forbidden):
    print(apk.name, sha256(apk.read_bytes()).hexdigest())
    with ZipFile(apk) as archive:
        abis = set()
        for name in archive.namelist():
            if name.endswith(('.dex', '.arsc', '.xml')):
                data = archive.read(name)
                check(not any(contains(data, value) for value in forbidden), 'Wrong variant data in ' + name)
            if name.endswith('.so'):
                abis.add(name.split('/')[1])
                print(name, elf(archive.read(name)))
        check({'arm64-v8a', 'x86_64'} <= abis, 'Expected 64-bit ABIs missing')


config = root / 'app/google-services.json'
values = []
if config.exists():
    settings = json.loads(config.read_text(encoding='utf-8-sig'))
    values = [settings['project_info']['project_id']]
    for client in settings['client']:
        values.append(client['client_info']['mobilesdk_app_id'])
        values.extend(key['current_key'] for key in client.get('api_key', []))
else:
    print('Production comparison unavailable. No local release configuration.')
inspect(debug, values)
if release.exists():
    inspect(release, ['demo-queuenova', 'Local-only-42!', 'DemoApplication', '127.0.0.1:8189',
                      '10.0.2.2:8189', 'android.permission.ACCESS_LOCAL_NETWORK', 'demo_network'])
else:
    print('Release comparison unavailable. No unsigned release built.')
