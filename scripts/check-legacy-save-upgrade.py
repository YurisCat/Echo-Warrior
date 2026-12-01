"""Boot a published 0.3.1 server then its 0.4.0 candidate on the same isolated legacy world."""

import argparse
import gzip
import hashlib
import json
import os
from pathlib import Path
import re
import shutil
import struct
import subprocess
import time
from uuid import UUID

from acceptance_nbt import read_nbt
from server_save_evidence import require_normal_save

ROOT = Path(__file__).resolve().parents[1]
LEGACY_HASH = {
    ("1.21.1", "fabric"): "32341e279c5feea9ac9437adb29b454ca6881e1f9caeb2627653bd38d6216b57",
    ("1.21.1", "neoforge"): "919f50807275267dbccf0fd94d7c954673e23efd0715637fe381c40f9c1616ac",
    ("1.20.1", "fabric"): "64a077a3b8bf518e9f871f5d177c9b3b11e14c0f7da81c91922df84012633d8f",
    ("1.20.1", "forge"): "f685d1b4b83f127bf3cecfcd3c20ffc3d473f187a94f630f5f6de56bfa6c1647",
}
OLD_PAGES = (14, 16, 40, 43)
PAGE_IDS = ("accessories_overview", "chainmail_armor_accessory", "thanks", "sources_2")
NEW_PAGES = (15, 17, 46, 49)
SUMMONER, OWNER, SPIRIT, RELIC, OLD_DIRTY, NEW_DIRTY = [UUID(int=i) for i in range(400001, 400007)]


def digest(path):
    with path.open('rb') as stream:
        return hashlib.file_digest(stream, 'sha256').hexdigest()


def require(ok, message):
    if not ok:
        raise RuntimeError(message)


def string(text):
    data = text.encode('ascii')
    return struct.pack('>H', len(data)) + data


def payload(kind, value):
    if kind in (1, 3, 4, 5, 6):
        return struct.pack({1: '>b', 3: '>i', 4: '>q', 5: '>f', 6: '>d'}[kind], value)
    if kind == 8:
        return string(value)
    if kind == 9:  # All fixture lists contain compounds.
        return struct.pack('>Bi', 10, len(value)) + b''.join(payload(10, child) for child in value)
    if kind == 10:
        return b''.join(bytes([t]) + string(name) + payload(t, item) for name, (t, item) in value.items()) + b'\0'
    if kind == 11:
        return struct.pack('>i', 4) + value.bytes
    raise ValueError(f'Unsupported fixture tag {kind}')


def write_seed(path, mc):
    """Seed three test UUIDs only. Both boots must then parse, dirty and reserialize the ledger."""
    old_item = mc == '1.20.1'
    def item(name, data=None):
        result = {'id': (8, 'echo_warrior:' + name), 'Count' if old_item else 'count': (1 if old_item else 3, 1)}
        if data:
            if old_item:
                result['tag'] = (10, data)
            else:
                result['components'] = (10, {'minecraft:custom_data': (10, data)})
        return result

    relic = item('guandao_warrior_relic', {'EchoWarriorRelicId': (8, str(RELIC)),
                                        'EchoWarriorTraitsInitialized': (1, 1), 'EchoWarriorTraitMask': (3, 2),
                                        'EchoWarriorSkillLayoutVersion': (3, 2), 'EchoWarriorEnabledSkills': (3, 13)})
    equipment = [(0, item('chainmail_armor_accessory')), (1, item('plate_armor_accessory')), (3, item('victors_laurel_accessory'))]
    state = {'Dimension': (8, 'minecraft:overworld'), 'X': (6, 8.5), 'Y': (6, 160.), 'Z': (6, 8.5),
             'Health': (5, 17.5), 'AirSupply': (3, 290), 'MigrationState': (10, {})}
    rows = []
    for id_ in [SUMMONER, OLD_DIRTY, NEW_DIRTY]:
        row = {'Summoner': (11, id_), 'Controller': (11, OWNER), 'Spirit': (11, SPIRIT if id_ == SUMMONER else UUID(int=id_.int+10)),
               'Generation': (4, 9), 'Active': (1, 1), 'StateRevision': (4, 37), 'Fuel': (3, 988), 'FuelFraction': (6, 0.4)}
        if old_item:
            row['Contents'] = (9, [dict(stack, Slot=(3, slot)) for slot, stack in [*equipment, (7, relic)]])
            row['Snapshot'] = (10, state)
        else:
            row.update(state, FuelInitialized=(1, 1), RelicInitialized=(1, 1), AccessoriesInitialized=(1, 1),
                       Relic=(10, relic), Accessories=(9, [{'Slot': (3, slot), 'Item': (10, stack)} for slot, stack in equipment]))
        rows.append(row)
    data = {'DataVersion': (3, 3465 if old_item else 3955), 'data': (10, {'Bindings': (9, rows)})}
    path.parent.mkdir(parents=True, exist_ok=False)
    path.write_bytes(gzip.compress(b'\x0a\x00\x00' + payload(10, data)))


def as_uuid(ints):
    return UUID(bytes=struct.pack('>iiii', *ints))


def check_ledger(path, mc, candidate):
    rows = {as_uuid(row['Summoner']): row for row in read_nbt(path)['data']['Bindings']}
    row = rows[SUMMONER]
    require(as_uuid(row['Controller']) == OWNER and as_uuid(row['Spirit']) == SPIRIT and row['Generation'] == 9 and row['Active'], 'Binding identity changed')
    require(row['Fuel'] == 988 and abs(row['FuelFraction'] - .4) < 1e-10, 'Authoritative fuel/debt changed')
    require(not rows[OLD_DIRTY]['Active'] and bool(rows[NEW_DIRTY]['Active']) != candidate, 'Server did not reserialize the appropriate dismissal')
    require(all((k in row) == candidate and row.get(k, 0) == 0 for k in ('HammerReady', 'BroochReady')), 'Version-specific cooldown defaults wrong')
    if mc == '1.20.1':
        slots = {x['Slot']: x for x in row['Contents']}
        relic = slots.pop(7)
        props = relic.get('tag', {})
        saved = row['Snapshot']
    else:
        slots = {x['Slot']: x['Item'] for x in row['Accessories']}
        relic = row['Relic']
        props = relic['components']['minecraft:custom_data']
        saved = row
    require(relic['id'] == 'echo_warrior:guandao_warrior_relic' and props['EchoWarriorRelicId'] == str(RELIC)
            and props['EchoWarriorTraitMask'] == 2 and props['EchoWarriorEnabledSkills'] == 13, 'Relic identity/traits/skills changed')
    require({k: x['id'] for k, x in slots.items()} == {0: 'echo_warrior:chainmail_armor_accessory', 1: 'echo_warrior:plate_armor_accessory', 3: 'echo_warrior:victors_laurel_accessory'}, 'Accessory slot changed')
    require([saved[k] for k in ('Dimension', 'X', 'Y', 'Z', 'Health', 'AirSupply')] == ['minecraft:overworld', 8.5, 160., 8.5, 17.5, 290], 'Spirit snapshot changed')
    return {k: val for k, val in row.items() if k not in ('HammerReady', 'BroochReady')}


def check_books(world, mc, candidate):
    books = read_nbt(world / 'data/command_storage_echo_warrior.dat')['data']['contents']['upgrade']['books']
    require(len(books) == len(OLD_PAGES), 'Missing tutorial books')
    for book in books:
        i = book['Slot']
        attrs = book['tag'] if mc == '1.20.1' else book['components']['minecraft:custom_data']
        require(book['id'] == 'echo_warrior:tutorial_manual' and attrs['EchoWarriorTutorialPage'] == (NEW_PAGES if candidate else OLD_PAGES)[i], 'Wrong saved page')
        require(attrs.get('EchoWarriorTutorialPageId') == (PAGE_IDS[i] if candidate else None), 'Wrong saved page identity')


def copy_runtime(source, dest, loader, mc):
    """Reuse a completed packaged smoke install. Never copy worlds, user data or mutable config."""
    for name in ['libraries'] + (['.fabric/server'] if loader == 'fabric' else []):
        folder = source / name
        if folder.is_dir():
            shutil.copytree(folder, dest / name)
    (dest / 'mods').mkdir()
    for pattern in ('geckolib-*.jar', 'SmartBrainLib-*.jar') + (('fabric-api-*.jar',) if loader == 'fabric' else ()):
        matches = list((source / 'mods').glob(pattern))
        require(len(matches) == 1, f'Expected one runtime dependency {pattern} in {source}')
        shutil.copy2(matches[0], dest / 'mods')
    if loader == 'fabric':
        launchers = list(source.glob(f'fabric-server-{mc}-*.jar'))
        require(len(launchers) == 1, 'Expected one Fabric production launcher')
        shutil.copy2(launchers[0], dest)
        return ['-jar', launchers[0].name, 'nogui']
    group = 'net/neoforged/neoforge' if loader == 'neoforge' else 'net/minecraftforge/forge'
    [args] = (dest / 'libraries' / group).glob('*/' + ('win_args.txt' if os.name == 'nt' else 'unix_args.txt'))
    return ['@' + str(args.relative_to(dest)), 'nogui']


def boot(case, java, args, mc, candidate, timeout):
    name = 'candidate' if candidate else 'legacy'
    log = case / f'{name}.log'
    start = time.time()
    sent = False
    forceload = False
    next_probe = 0
    with log.open('w', encoding='utf-8') as out:
        proc = subprocess.Popen([str(java), '-Xms512M', '-Xmx2G', '-Dfile.encoding=UTF-8', '-Decho_warrior.legacy_upgrade_test=true', *args],
                                cwd=case, stdin=subprocess.PIPE, stdout=out, stderr=subprocess.STDOUT, text=True,
                                encoding='utf-8', creationflags=getattr(subprocess, 'CREATE_NO_WINDOW', 0))
        def send(*commands):
            proc.stdin.write('\n'.join(commands) + '\n')
            proc.stdin.flush()
        try:
            while time.time() - start < timeout:
                text = log.read_text(encoding='utf-8', errors='replace')
                require(proc.poll() is None, f'Server exited before acceptance: {log}')
                if not forceload and re.search(r'Done \([\d.]+s\)!', text):
                    send('forceload add 8 8')
                    forceload = True
                if forceload and not sent and time.monotonic() >= next_probe:
                    send('execute if loaded 8 160 8 run say EW_LEGACY_CHUNK_READY')
                    next_probe = time.monotonic() + 1
                if not sent and '[Server] EW_LEGACY_CHUNK_READY' in text:
                    send(f'echo_warrior binding status {SUMMONER}', f'echo_warrior binding dismiss {NEW_DIRTY if candidate else OLD_DIRTY}')
                    if candidate:
                        send('echo_warrior upgrade_book_test')
                    else:
                        send('setblock 8 160 8 minecraft:chest')
                        for i, page in enumerate(OLD_PAGES):
                            data = f'{{EchoWarriorTutorialPage:{page}}}'
                            suffix = data if mc == '1.20.1' else f'[minecraft:custom_data={data}]'
                            send(f'item replace block 8 160 8 container.{i} with echo_warrior:tutorial_manual{suffix}')
                    send('data modify storage echo_warrior:upgrade books set from block 8 160 8 Items', 'say EW_LEGACY_COMMANDS_FINISHED')
                    sent = True
                if sent and '[Server] EW_LEGACY_COMMANDS_FINISHED' in text:
                    require('generation=9 stateRevision=37 fuel=988' in text or re.search(r'generation=9[^\n]*fuel=988', text), f'Cannot resolve authoritative binding: {log}')
                    if candidate:
                        require('LEGACY BOOK UPGRADE PASSED pages=4' in text, f'Old bookmark runtime check failed: {log}')
                    send('forceload remove 8 8', 'save-all flush', 'stop')
                    require(proc.wait(timeout=90) == 0, f'Unclean exit: {log}')
                    final = log.read_text(encoding='utf-8', errors='replace')
                    require_normal_save(final, case / 'world', mc, start)
                    allowed = re.compile(r".*\[main/ERROR\]: No data fixer registered for echo_warrior:"
                                         r"(?:roman_legionary_echo|aztec_warrior_echo|egyptian_archer_echo|guandao_warrior_echo|"
                                         r"japanese_samurai_echo|viking_berserker_echo|egyptian_archer_arrow)$"
                                         r"|.*\[Yggdrasil Key Fetcher/ERROR\].*Failed to request yggdrasil public key.*")
                    errors = [line for line in final.splitlines() if re.search(r"\[(?:[^\]\r\n]+/)?(?:ERROR|FATAL)\]", line)
                              and not allowed.fullmatch(line)]
                    require(not errors, f'Unexpected server errors: {errors[:3]}')
                    return
                time.sleep(.5)
            raise TimeoutError(f'Server stalled: {log}')
        finally:
            if proc.poll() is None:
                try:
                    send('stop')
                    proc.wait(timeout=25)
                except (OSError, subprocess.TimeoutExpired):
                    proc.kill()
                    proc.wait(timeout=15)
            proc.stdin.close()


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--minecraft', required=True, choices=['1.20.1', '1.21.1'])
    parser.add_argument('--loader', required=True, choices=['fabric', 'forge', 'neoforge'])
    for arg in ['runtime', 'old', 'candidate', 'java', 'case']:
        parser.add_argument('--' + arg, required=True, type=Path)
    parser.add_argument('--candidate-sha', required=True)
    parser.add_argument('--timeout', type=int, default=450)
    args = parser.parse_args()
    mc = args.minecraft
    old_hash = LEGACY_HASH[mc, args.loader]
    require(digest(args.old) == old_hash and digest(args.candidate) == args.candidate_sha.lower(), 'Release input hash mismatch')
    case = args.case.resolve()
    case.mkdir(parents=True, exist_ok=False)
    launch = copy_runtime(args.runtime.resolve(), case, args.loader, mc)
    binding = case / 'world/data' / f'echo_warrior_bindings_{"1201" if mc == "1.20.1" else "1211"}.dat'
    write_seed(binding, mc)
    import socket
    with socket.socket() as sock:
        sock.bind(('127.0.0.1', 0))
        port = sock.getsockname()[1]
    (case / 'eula.txt').write_text('eula=true\n', encoding='utf-8')
    (case / 'server.properties').write_text(f'server-ip=127.0.0.1\nserver-port={port}\nonline-mode=false\nlevel-name=world\nview-distance=2\nsimulation-distance=2\nmax-players=1\ngenerate-structures=false\nsync-chunk-writes=true\n', encoding='utf-8')
    mod = case / 'mods' / 'echo-warrior-under-test.jar'
    report = {'minecraft': mc, 'loader': args.loader, 'old_sha256': old_hash, 'candidate_sha256': args.candidate_sha, 'boots': []}
    try:
        old_row = None
        for candidate, jar in [(False, args.old), (True, args.candidate)]:
            shutil.copyfile(jar, mod)
            boot(case, args.java.resolve(), launch, mc, candidate, args.timeout)
            row = check_ledger(binding, mc, candidate)
            check_books(case / 'world', mc, candidate)
            if candidate:
                require(old_row == row, 'Ledger payload differs after real loading and resaving')
            old_row = row
            report['boots'].append({'version': '0.4.0' if candidate else '0.3.1', 'ledger_sha256': digest(binding),
                                    'usable_fuel': row['Fuel'] - row['FuelFraction'], 'generation': row['Generation'],
                                    'books': PAGE_IDS if candidate else OLD_PAGES})
        report['passed'] = True
    finally:
        (case / 'upgrade-report.json').write_text(json.dumps(report, indent=2) + '\n', encoding='utf-8')
    print(f'LEGACY UPGRADE PASSED {mc} {args.loader} 0.3.1 -> 0.4.0 fuel=987.6 books=4', flush=True)


if __name__ == '__main__':
    main()
