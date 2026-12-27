# Julia
# A visual customization mod for Minecraft using Minecraft Forge.
# https://github.com/opZywl/juliavisuals
# Reference: https://lucas-lima.xyz

"""Validates the Julia JAR: Forge metadata, class versions, assets and the ZAVZ entry point."""
from pathlib import Path
import argparse
import hashlib
import io
import json
import os
import re
import struct
import zipfile

ROOT = Path(__file__).resolve().parents[1]
PREFIX = 'xyz/zywl/visuals/'


def declarations(data):
    stream = io.BytesIO(data)
    def read(fmt):
        return struct.unpack('>' + fmt, stream.read(struct.calcsize('>' + fmt)))
    def u2():
        return read('H')[0]
    magic, minor, major = read('IHH')
    if magic != 0xCAFEBABE:
        raise ValueError('Invalid class header')
    cp = [None] * u2()
    i = 1
    while i < len(cp):
        tag = read('B')[0]
        if tag == 1:
            cp[i] = stream.read(u2()).decode('utf8', errors='replace')
        elif tag in (7, 8, 16, 19, 20):
            cp[i] = u2()
        elif tag in (3, 4, 9, 10, 11, 12, 17, 18):
            stream.read(4)
        elif tag in (5, 6):
            stream.read(8)
            i += 1
        elif tag == 15:
            stream.read(3)
        else:
            raise ValueError('Unsupported class constant tag ' + str(tag))
        i += 1
    access, owner, superclass = read('HHH')
    stream.read(2 * u2())
    def attributes():
        for _ in range(u2()):
            name, size = read('HI')
            stream.read(size)
    def members():
        result = {}
        for _ in range(u2()):
            flags, name, descriptor = read('HHH')
            result[(cp[name], cp[descriptor])] = flags
            attributes()
        return result
    members()
    methods = members()
    return major, methods


UNRELOCATED_KOTLIN = re.compile(r'(?:^|[L\[(;])kotlin/')


def linked_names(data):
    stream = io.BytesIO(data)
    def read(fmt):
        return struct.unpack('>' + fmt, stream.read(struct.calcsize('>' + fmt)))
    read('IHH')
    count = read('H')[0]
    texts, wanted = {}, []
    i = 1
    while i < count:
        tag = read('B')[0]
        if tag == 1:
            texts[i] = stream.read(read('H')[0]).decode('utf8', errors='replace')
        elif tag in (7, 16):
            wanted.append(read('H')[0])
        elif tag == 12:
            read('H')
            wanted.append(read('H')[0])
        elif tag in (8, 19, 20):
            read('H')
        elif tag in (3, 4, 9, 10, 11, 17, 18):
            stream.read(4)
        elif tag in (5, 6):
            stream.read(8)
            i += 1
        elif tag == 15:
            stream.read(3)
        else:
            raise ValueError('Unsupported class constant tag ' + str(tag))
        i += 1
    read('HHH')
    stream.read(2 * read('H')[0])
    linked = [texts.get(index, '') for index in wanted]
    for _ in range(2):
        for _ in range(read('H')[0]):
            linked.append(texts.get(read('HHH')[2], ''))
            for _ in range(read('H')[0]):
                stream.read(read('HI')[1])
    return linked


def string_constants(data):
    stream = io.BytesIO(data)
    def read(fmt):
        return struct.unpack('>' + fmt, stream.read(struct.calcsize('>' + fmt)))
    read('IHH')
    count = read('H')[0]
    texts, strings = {}, []
    i = 1
    while i < count:
        tag = read('B')[0]
        if tag == 1:
            texts[i] = stream.read(read('H')[0]).decode('utf8', errors='replace')
        elif tag == 8:
            strings.append(read('H')[0])
        elif tag in (7, 16, 19, 20):
            read('H')
        elif tag in (3, 4, 9, 10, 11, 12, 17, 18):
            stream.read(4)
        elif tag in (5, 6):
            stream.read(8)
            i += 1
        elif tag == 15:
            stream.read(3)
        else:
            raise ValueError('Unsupported class constant tag ' + str(tag))
        i += 1
    return [texts[index] for index in strings if index in texts]


def class_file(name):
    return name.replace('.', '/') + '.class'


def zavz_contract(jar, names, headers):
    for key in ('Zavz-Entry-Class', 'Zywl-Payload-Class'):
        assert headers.get(key), 'The manifest has no ' + key + ', and ZAVZ needs it to load the JAR'
        assert class_file(headers[key]) in names, key + ' names ' + headers[key] + ', which is not in the JAR'
    entry = class_file(headers['Zavz-Entry-Class'])
    payload = class_file(headers['Zywl-Payload-Class'])
    shared = os.path.commonprefix([entry.split('/')[:-1], payload.split('/')[:-1]])
    assert len(shared) >= 2, 'The ZAVZ entry and payload classes must share the project package'
    bridge = entry.rsplit('/', 1)[0] + '/'
    assert bridge + 'LunarRuntime.class' in names, 'Missing the Lunar Client loader next to the ZAVZ entry'
    root = '/'.join(shared) + '/'
    for name in names:
        if name.startswith(bridge) and name.endswith('.class'):
            for text in string_constants(jar.read(name)):
                candidate = text.replace('.', '/')
                if candidate.startswith(root) and not candidate.endswith('/') and re.fullmatch(r'[\w/$]+', candidate):
                    assert candidate + '.class' in names, name + ' refers to ' + text + ', which is not in the JAR'
    return entry


def manifest(data):
    result = {}
    key = None
    for line in data.decode('utf8').splitlines():
        if line.startswith(' ') and key:
            result[key] += line[1:]
        elif ': ' in line:
            key, value = line.split(': ', 1)
            result[key] = value
    return result


def verify(path, version):
    with zipfile.ZipFile(path) as jar:
        names = jar.namelist()
        if len(names) != len(set(names)):
            raise ValueError('Duplicate ZIP entries: ' + str(path))
        metadata = json.loads(jar.read('mcmod.info'))[0]
        assert metadata['modid'] == 'julia'
        assert metadata['name'] == 'Julia'
        assert metadata['version'] == version
        assert metadata['mcversion'] == '1.8.9'
        assert not any(name.startswith('net/zywl/fdp/') for name in names), 'Other project entry aliases must not be included'
        own = [name for name in names if name.startswith(PREFIX) and name.endswith('.class')]
        assert len(own) >= 1800, 'Visual implementation missing from package'
        assert PREFIX + 'Julia.class' in names
        assert PREFIX + 'ZywlVisualsMod.class' not in names, 'Replaced Java mod entry point is still packaged'
        assert PREFIX + 'shadow/kotlin/jvm/internal/Intrinsics.class' in names, 'Kotlin standard library is missing from the runtime JAR'
        assert not any(name.startswith('kotlin/') for name in names), 'Kotlin must stay relocated, so another mod cannot replace it'
        julia_bytes = jar.read(PREFIX + 'Julia.class')
        assert b'Lnet/minecraftforge/fml/common/Mod;' in julia_bytes, 'Julia is missing the Forge @Mod annotation'
        assert b'Lnet/minecraftforge/fml/common/Mod$EventHandler;' in julia_bytes, 'Julia is missing Forge event handlers'
        _, julia_methods = declarations(julia_bytes)
        assert ('<init>', '()V') in julia_methods, 'Forge requires a public no-argument mod constructor'
        assert ('preInit', '(Lnet/minecraftforge/fml/common/event/FMLPreInitializationEvent;)V') in julia_methods
        assert ('init', '(Lnet/minecraftforge/fml/common/event/FMLInitializationEvent;)V') in julia_methods
        assert PREFIX + 'bootstrap/ZavzBootstrap.class' in names
        assert b'@ZYWL_VERSION@' not in jar.read(PREFIX + 'core/Core.class'), 'Unexpanded version in the runtime class'
        for required in ('core/Core.class', 'injection/Loader.class'):
            assert PREFIX + required in names, 'Missing ' + required
        for asset in ('lang/en_US.lang', 'sounds.json', 'weapons/index.json', 'shaders/gui/ui_fade.glsl'):
            assert 'assets/julia/' + asset in names, 'Missing asset ' + asset
        for text in ('LICENSE', 'THIRD_PARTY_NOTICES.md', 'licenses/Apache-2.0.txt', 'licenses/Boost-1.0.txt', 'licenses/ThreeTenBP-BSD-3-Clause.txt'):
            assert 'META-INF/julia/' + text in names, 'The JAR must carry the license text ' + text
        resources = declarations(jar.read(PREFIX + 'hook/ResourceHooks$Pack.class'))[1]
        assert ('func_110590_a', '(Lnet/minecraft/util/ResourceLocation;)Ljava/io/InputStream;') in resources, 'JAR is not reobfuscated'
        versions = set()
        forge_allowed = (PREFIX + 'Julia.class', PREFIX + 'hook/ForgeRuntime')
        for name in names:
            if name.endswith('.class'):
                data = jar.read(name)
                major, methods = declarations(data)
                versions.add(major)
                assert major <= 52, 'Requires a newer JVM: ' + name
                stray = [linked for linked in linked_names(data) if UNRELOCATED_KOTLIN.search(linked)]
                assert not stray, name + ' still links to the unrelocated Kotlin runtime: ' + stray[0]
                if b'net/minecraftforge' in data:
                    assert name.startswith(forge_allowed), 'Forge classes would break Lunar Client: ' + name
        headers = manifest(jar.read('META-INF/MANIFEST.MF'))
        assert headers['Implementation-Version'] == version
        entry = zavz_contract(jar, names, headers)
        _, methods = declarations(jar.read(entry))
        assert ('<init>', '()V') in methods, 'ZAVZ needs a public no-argument constructor on ' + headers['Zavz-Entry-Class']
        return {'path': str(path.relative_to(ROOT)), 'version': version, 'visual_classes': len(own),
                'class_major_versions': sorted(versions), 'zavz_contract': True,
                'bytes': path.stat().st_size, 'sha256': hashlib.sha256(path.read_bytes()).hexdigest()}


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--version')
    args = parser.parse_args()
    properties = dict(line.split('=', 1) for line in (ROOT/'gradle.properties').read_text().splitlines() if '=' in line)
    version = args.version or properties['mod_version']
    records = [verify(ROOT/'build/libs'/('julia-' + version + '.jar'), version)]
    (ROOT/'build/libs/SHA256SUMS').write_text(''.join(record['sha256'] + '  ' + Path(record['path']).name + '\n' for record in records), encoding='utf8')
    reports = ROOT/'build/reports'
    reports.mkdir(parents=True, exist_ok=True)
    record = {'artifacts': records, 'runtime_injection_verified': False,
              'scope': 'Package and ABI validation only; does not inject into Minecraft'}
    (reports/'artifact-verification.json').write_text(json.dumps(record, indent=2), encoding='utf8')
    print(json.dumps(record, indent=2))


if __name__ == '__main__':
    main()
