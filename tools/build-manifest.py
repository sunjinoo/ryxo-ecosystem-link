#!/usr/bin/env python3
"""Builds the component manifests that the installer and the website both read.

Every size is read from the file itself and every hash is computed from it, except the AI engines,
whose sizes and hashes come from the publisher's own record in packaging/components/engines.json.
Nothing is typed by hand into a manifest: this script is the only writer.
"""
import hashlib, json, os, re, sys, datetime, zipfile

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
DIST = os.path.join(ROOT, 'dist')
OUT = os.path.join(ROOT, 'dist', 'packages')
BASE_URL = 'https://dsx-downloads.surge.sh/'
EDITIONS = ['lite', 'max', 'infinity']

# the four real core packages, keyed by edition and platform
CORE = {
    ('lite', 'windows-x64'): 'ryxo-2.0.0.1-lite.1-windows-x64.zip',
    ('max', 'windows-x64'): 'ryxo-2.0.0.1-max.1-windows-x64.zip',
    ('infinity', 'windows-x64'): 'ryxo-2.0.0.1-infinity.1-windows-x64.zip',
    ('infinity', 'linux-x64'): 'ryxo-2.0.0-infinity-linux-x64.zip',
}

# what the core package carries inside it, per edition: named on the page, never offered as a download
INCLUDED = {
    'themes': ('Themes pack', 'Desktop themes with their wallpapers and accents', ['lite', 'max', 'infinity']),
    'skins': ('Skins pack', 'Skins with their window and control shapes', ['lite', 'max', 'infinity']),
    'widgets': ('Widgets and desktop extras', 'Widgets, window frames and desktop extras', ['lite', 'max', 'infinity']),
    'languages': ('Language packs', 'Seven interface languages, complete in the core package', ['lite', 'max', 'infinity']),
    'gaming': ('Gaming components', 'Gaming mode and its pages', ['max', 'infinity']),
    'chat': ('Chat', "Lisa's chat interface", ['max', 'infinity']),
    'docs': ('Documentation', 'The offline guide and the third-party notices', ['lite', 'max', 'infinity']),
}

def sha256(path):
    h = hashlib.sha256()
    with open(path, 'rb') as f:
        for b in iter(lambda: f.read(1 << 20), b''):
            h.update(b)
    return h.hexdigest()


VOICE_SRC = os.path.join(ROOT, 'app', 'src', 'main', 'java', 'com', 'dsx', 'voice', 'tts', 'TtsModelManifest.java')

def voice_component():
    """Reads the voice model's own manifest in the application code, so there is one source for its facts."""
    src = open(VOICE_SRC).read()
    repos = dict(re.findall(r'final String (\w+) = "(https://huggingface\.co/[^"]+)";', src))
    revs = dict(re.findall(r'final String (\w+Rev) = "([0-9a-f]{40})";', src))
    files, total = [], 0
    for name, repo_var, rev_var, size, digest, req in re.findall(
            r'new TtsComponent\("([^"]+)",\s*"[^"]+",\s*(\w+),\s*(\w+),\s*(\d+)L,\s*"([0-9a-f]{64})",\s*(true|false)\)', src):
        url = '%s/resolve/%s/%s' % (repos[repo_var], revs[rev_var], name)
        files.append({'file': name, 'size_bytes': int(size), 'sha256': digest,
                      'required': req == 'true', 'url': url})
        total += int(size)
    if not files:
        raise SystemExit('could not read the voice manifest from ' + VOICE_SRC)
    return {'id': 'voice-namaa-egyptian', 'name': 'Egyptian voice model', 'kind': 'model',
            'description': ('The Egyptian Arabic speech model and its pipeline files, fetched from the two MIT '
                            'repositories that publish them. The runtime it needs is installed from its own upstream '
                            'source at install time and is never shipped inside our package.'),
            'product': 'ryxo-desktop', 'editions': ['infinity'], 'platform': 'any', 'version': '2.0.0',
            'size_bytes': total, 'sha256': None, 'url': files[0]['url'], 'required': False,
            'dependencies': [], 'install_destination': 'models', 'install_order': 30, 'offline': True,
            'in_complete_package': True, 'voice_group': 'voice', 'files': files,
            'installed_bytes': total, 'licences': ['MIT (NAMAA-Space/NAMAA-Egyptian-TTS)',
                                                   'MIT (ResembleAI/chatterbox)'],
            'fetched_from_upstream': ['pykakasi (GPL-3.0-or-later), installed from its own upstream source, never redistributed by RYXO']}


RUNTIME_SRC = os.path.join(ROOT, 'packaging', 'components', 'python-runtime.json')

def runtime_component():
    """The interpreter and wheels the voice needs, measured from the artifacts themselves."""
    d = json.load(open(RUNTIME_SRC))
    files = [dict(d['interpreter'], required=True)]
    files += [dict(f, required=True) for f in d['wheels']['files']]
    total = sum(f['size_bytes'] for f in files)
    return {'id': 'voice-runtime-python', 'name': 'Voice runtime (Python and its packages)',
            'kind': 'runtime',
            'description': ('The interpreter and the Python packages the Egyptian voice needs, so a user is never '
                            'asked to install Python. Fetched at install time; the one GPL package the voice runtime '
                            'uses is installed from its own upstream and is not part of this set.'),
            'product': 'ryxo-desktop', 'editions': ['infinity'], 'platform': 'any', 'version': '2.0.0',
            'size_bytes': total, 'sha256': None, 'url': d['interpreter']['url'], 'required': False,
            'dependencies': ['voice-namaa-egyptian'], 'install_destination': 'runtime', 'install_order': 40,
            'offline': True, 'in_complete_package': True, 'files': files,
            'installed_bytes': d.get('installed_bytes_measured'),
            'licences': ['Python Software Foundation Licence 2.0', 'BSD-3-Clause (torch, numpy, scipy, scikit-learn, llvmlite)',
                         'Apache-2.0 (transformers, tokenizers)', 'BSD (sympy)'],
            'fetched_from_upstream': ['pykakasi (GPL-3.0-or-later)']}

def core_component(edition, platform):
    name = CORE[(edition, platform)]
    path = os.path.join(DIST, name)
    if not os.path.exists(path):
        raise SystemExit('missing core package: ' + path)
    return {
        'id': 'core-' + platform, 'name': 'Core Application', 'kind': 'package',
        'description': ('The application, its runtime and its interface modules, cut as the %s edition.'
                        % edition.capitalize()),
        'product': 'ryxo-desktop', 'editions': [edition], 'platform': platform,
        'version': '2.0.0' + ('' if platform == 'linux-x64' else '.' + '1'),
        'size_bytes': os.path.getsize(path), 'sha256': sha256(path),
        'installed_bytes': sum(i.file_size for i in zipfile.ZipFile(path).infolist()),
        'licences': ['RYXO build; third-party notices inside the package: OpenJDK GPL-2.0 with Classpath Exception, '
                     'OpenJFX GPL-2.0 with Classpath Exception, JNA Apache-2.0 and LGPL-2.1, OSHI MIT, SLF4J MIT, '
                     'sqlite-jdbc Apache-2.0, SQLite public domain'],
        'url': BASE_URL + name, 'required': True, 'dependencies': [],
        'install_destination': 'program', 'install_order': 10, 'offline': True,
    }

def engine_components(edition):
    with open(os.path.join(ROOT, 'packaging', 'components', 'engines.json')) as f:
        data = json.load(f)
    out = []
    for e in data['engines']:
        if edition not in e['editions']:
            continue
        c = {'id': e['id'], 'name': e['name'], 'kind': 'model', 'description': e['description'],
             'product': 'ryxo-desktop', 'editions': e['editions'], 'platform': 'any',
             'version': '2.0.0', 'size_bytes': e['size_bytes'], 'sha256': e['sha256'],
             'url': e['url'], 'revision': e['revision'],
             'required': False, 'dependencies': [], 'install_destination': 'models',
             'install_order': 20, 'offline': True, 'engine_group': 'engine',
             'installed_bytes': e['size_bytes'], 'licences': ['Apache-2.0'],
             'publisher': {'repo': e['repo'], 'file': e['file']}}
        if e.get('shards'):
            c['shards'] = e['shards']
        out.append(c)
    return out

def included_for(edition):
    return [{'name': n, 'description': d, 'in_core': True}
            for key, (n, d, eds) in INCLUDED.items() if edition in eds]

def totals(components, platforms):
    """One total per platform and per engine choice: engines are alternatives, never a sum.

    A user picks one engine. So "optional" and "complete" are reported per configuration, medium and large,
    and never as a single number that adds two engines together.
    """
    out = {}
    for plat in platforms:
        core = sum(c['size_bytes'] for c in components if c['required'] and c['platform'] == plat)
        core_installed = sum(c.get('installed_bytes') or 0 for c in components
                             if c['required'] and c['platform'] == plat)
        extras = [c for c in components if c.get('in_complete_package')]
        extras_bytes = sum(c['size_bytes'] for c in extras)
        extras_installed = sum(c.get('installed_bytes') or 0 for c in extras)
        engines = [c for c in components if c.get('engine_group') == 'engine']
        configs = []
        if not engines:
            configs.append({'id': 'core', 'label': 'No engine', 'engine': None,
                            'required_bytes': core, 'optional_bytes': extras_bytes,
                            'complete_package_bytes': core + extras_bytes,
                            'installed_bytes': core_installed + extras_installed})
        for e in engines:
            configs.append({'id': e['id'].replace('ai-engine-', ''), 'label': e['name'], 'engine': e['id'],
                            'required_bytes': core,
                            'optional_bytes': e['size_bytes'] + extras_bytes,
                            'complete_package_bytes': core + e['size_bytes'] + extras_bytes,
                            'installed_bytes': core_installed + (e.get('installed_bytes') or 0) + extras_installed})
        out[plat] = {'core_bytes': core, 'installer_bytes': core, 'required_bytes': core,
                     'configurations': configs}
    return out

def validate(m):
    errors = []
    ids = [c['id'] for c in m['components']]
    if len(ids) != len(set(ids)):
        errors.append('duplicate component id')
    for c in m['components']:
        if c['size_bytes'] <= 0:
            errors.append('%s: size is not a real byte count' % c['id'])
        if c['kind'] not in ('model', 'runtime'):
            s = c['sha256'] or ''
            if len(s) != 64 or any(ch not in '0123456789abcdef' for ch in s):
                errors.append('%s: sha256 is not a real hash' % c['id'])
        elif c.get('shards') or c.get('files'):
            parts = c.get('shards') or c.get('files')
            if any(len(x.get('sha256', '')) != 64 for x in parts):
                errors.append('%s: a part has no real hash' % c['id'])
            counted = sum(x['size_bytes'] for x in parts)
            if counted != c['size_bytes']:
                errors.append('%s: part sizes %d do not add up to the component size %d' % (c['id'], counted, c['size_bytes']))
        elif not c['sha256']:
            errors.append('%s: no hash' % c['id'])
        for d in c['dependencies']:
            if d not in ids:
                errors.append('%s: depends on missing %s' % (c['id'], d))
        if m['edition_id'] not in c['editions'] and c['kind'] == 'package':
            errors.append('%s: not allowed in %s' % (c['id'], m['edition_id']))
    if not m['components'] and m.get('status') != 'in-development':
        errors.append('an edition with no components must say it is in development')
    if errors:
        raise SystemExit('manifest invalid for %s %s: %s' % (m['product'], m['edition'], '; '.join(errors)))

def build(product_id, product, edition, status):
    comps = []
    if status != 'in-development':
        for (ed, platform), _ in CORE.items():
            if ed == edition:
                comps.append(core_component(ed, platform))
        comps.extend(engine_components(edition))
        if edition == 'infinity':
            comps.append(voice_component())
            comps.append(runtime_component())
    m = {'schema': 1, 'product_id': product_id, 'product': product, 'edition_id': edition,
         'edition': edition.capitalize(), 'version': '2.0.0', 'status': status,
         'generated_at': datetime.datetime.now(datetime.timezone.utc).strftime('%Y-%m-%dT%H:%M:%SZ'),
         'base_url': BASE_URL, 'components': comps,
         'included_in_core': included_for(edition) if status != 'in-development' else [],
         'totals': totals(comps, sorted({c['platform'] for c in comps if c['kind'] == 'package'}))}
    validate(m)
    return m

def main():
    site_dir = None
    if '--site-dir' in sys.argv:
        site_dir = sys.argv[sys.argv.index('--site-dir') + 1]
    os.makedirs(OUT, exist_ok=True)
    written = []
    for edition in EDITIONS:
        m = build('ryxo-desktop', 'RYXO Desktop', edition, 'released')
        p = os.path.join(OUT, 'desktop-%s.json' % edition)
        json.dump(m, open(p, 'w'), indent=2)
        written.append((p, m))
        a = build('ryxo-ai', 'RYXO AI', edition, 'in-development')
        p = os.path.join(OUT, 'ai-%s.json' % edition)
        json.dump(a, open(p, 'w'), indent=2)
        written.append((p, a))
    if site_dir:
        os.makedirs(site_dir, exist_ok=True)
        for p, m in written:
            json.dump(m, open(os.path.join(site_dir, os.path.basename(p)), 'w'), indent=2)
        print('site copy written to', site_dir)
    for p, m in written:
        if not m['totals']:
            print('%-34s %-14s %-16s no components yet' % (os.path.basename(p), m['product'], m['status']))
        for plat, t in m['totals'].items():
            for cfg in t['configurations']:
                print('%-24s %-10s %-7s core=%-11s complete=%-13s installed=%-13s'
                      % (os.path.basename(p), plat, cfg['id'], t['core_bytes'],
                         cfg['complete_package_bytes'], cfg['installed_bytes']))

main()
