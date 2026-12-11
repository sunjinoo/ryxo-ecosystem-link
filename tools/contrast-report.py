#!/usr/bin/env python3
"""Reads the contrast sweep logs and reports them, or refuses.

Every number this prints comes from a log line that was parsed and counted. Two failures are refused rather than
reported, because both have already produced a confident wrong answer in this project:

  - a log that is missing, empty, or has no measurement line at all is INCOMPLETE, and the script exits non-zero naming
    it. A killed run and a clean skin must never both read as zero;
  - a log whose BELOW lines do not all parse is REFUSED. The first parser here split a row on the wrong character and
    counted every dark row as "under 3:1"; the count of parsed rows must equal the count of rows in the file.

Usage:
    tools/contrast-report.py [--dir build/sweep] [--json]
    tools/contrast-report.py --selftest
"""
import glob
import json
import os
import re
import sys

# BELOW <skin> <mode> <page>: "<text>" <ratio>:1 (floor <n>) ink <ink> on ground <ground>[...] [<node> in <parent>]
ROW = re.compile(r'^BELOW (?P<skin>\S+) (?P<mode>dark|light) (?P<page>[a-z0-9_-]+): "(?P<text>.*)" '
                 r'(?P<ratio>\d+\.\d+):1 \(floor (?P<floor>\d+\.\d+)\)')
MEASURED = re.compile(r'^skins measured: (\d+), text nodes measured: (\d+)')
INCOMPLETE = re.compile(r'^INCOMPLETE ')
FINAL = re.compile(r'^(ALL PASS of (\d+) measured|(\d+) BELOW FLOOR of (\d+) measured|INCOMPLETE - )')


def read_log(path):
    """(rows, nodes_measured, final_line, problem). problem is None only when the log can be reported."""
    try:
        text = open(path, encoding='utf-8', errors='replace').read()
    except FileNotFoundError:
        return [], 0, '', 'the log does not exist'
    lines = [l for l in text.splitlines() if l.strip()]
    if not lines:
        return [], 0, '', 'the log is empty'
    measured = 0
    for line in lines:
        m = MEASURED.match(line)
        if m:
            measured = int(m.group(2))
    finals = [l for l in lines if FINAL.match(l)]
    final = finals[-1] if finals else ''
    below_lines = [l for l in lines if l.startswith('BELOW ')]
    rows = []
    for line in below_lines:
        m = ROW.match(line)
        if m:
            rows.append({'skin': m.group('skin'), 'mode': m.group('mode'), 'page': m.group('page'),
                         'text': m.group('text'), 'ratio': float(m.group('ratio')), 'floor': float(m.group('floor'))})
    if len(rows) != len(below_lines):
        return rows, measured, final, ('%d of %d BELOW rows did not parse; refusing to report a subset'
                                       % (len(below_lines) - len(rows), len(below_lines)))
    if measured == 0:
        return rows, measured, final, 'no measurement line: the sweep did not run'
    if any(INCOMPLETE.match(l) for l in lines):
        return rows, measured, final, 'the log says INCOMPLETE'
    return rows, measured, final, None


def summarise(rows):
    return {'rows': len(rows), 'under3': sum(1 for r in rows if r['ratio'] < 3.0),
            'under45': sum(1 for r in rows if r['ratio'] < 4.5)}


def selfcheck():
    """A hand-made log with a known answer. A parser with no test is one you find out about in the release report."""
    import tempfile
    body = (
        'skins measured: 1, text nodes measured: 2500, boxes with no glyph pixels (not counted): 3, disabled text (not counted): 2\n'
        'SKIN test dark\tnodes=2500\trows=4\tworst=1.10\tsomewhere\n'
        'BELOW test dark dashboard: "a" 1.10:1 (floor 4.5) ink #111111 on ground #222222 [Label in VBox]\n'
        'BELOW test dark dashboard: "b" 2.90:1 (floor 4.5) ink #333333 on ground #444444 [Label in VBox]\n'
        'BELOW test dark files: "c" 3.10:1 (floor 4.5) ink #555555 on ground #666666 [Label in VBox]\n'
        'BELOW test light themes: "d" 4.49:1 (floor 4.5) ink #777777 on ground #888888 [Label in VBox]\n'
        '4 BELOW FLOOR of 2500 measured\n')
    checks = []
    with tempfile.NamedTemporaryFile('w', suffix='.log', delete=False, encoding='utf-8') as f:
        f.write(body)
        good = f.name
    rows, measured, final, problem = read_log(good)
    checks.append(('the good log reports no problem', problem is None))
    checks.append(('it finds 4 rows', len(rows) == 4))
    checks.append(('it finds 2 rows under 3:1', summarise(rows)['under3'] == 2))
    checks.append(('it finds 4 rows under 4.5:1', summarise(rows)['under45'] == 4))
    checks.append(('it reads 2500 measured nodes', measured == 2500))
    os.unlink(good)

    broken = body.replace('"c" 3.10:1', '"c" about 3.1')
    with tempfile.NamedTemporaryFile('w', suffix='.log', delete=False, encoding='utf-8') as f:
        f.write(broken)
        bad = f.name
    _, _, _, problem = read_log(bad)
    checks.append(('an unparsable row is refused, not skipped', problem is not None and 'did not parse' in problem))
    os.unlink(bad)

    with tempfile.NamedTemporaryFile('w', suffix='.log', delete=False, encoding='utf-8') as f:
        f.write('')
        empty = f.name
    _, _, _, problem = read_log(empty)
    checks.append(('an empty log is INCOMPLETE, not clean', problem == 'the log is empty'))
    os.unlink(empty)

    _, _, _, problem = read_log('/nonexistent/contrast.log')
    checks.append(('a missing log is INCOMPLETE, not clean', problem == 'the log does not exist'))

    bad = 0
    for what, ok in checks:
        print(('PASS  ' if ok else 'FAIL  ') + what)
        bad += 0 if ok else 1
    print('ALL PASS' if bad == 0 else '%d FAILED' % bad)
    return 0 if bad == 0 else 1


def main(argv):
    if '--selftest' in argv:
        return selfcheck()
    root = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
    directory = os.path.join(root, 'build', 'sweep')
    if '--dir' in argv:
        directory = argv[argv.index('--dir') + 1]
    logs = sorted(glob.glob(os.path.join(directory, 'tc-*.log')))
    if not logs:
        print('INCOMPLETE no logs in %s - nothing was measured' % directory)
        return 1
    incomplete, refused, table = [], [], []
    for path in logs:
        name = os.path.basename(path)[3:-4]
        rows, measured, final, problem = read_log(path)
        if problem:
            (incomplete if 'INCOMPLETE' in problem or 'empty' in problem or 'does not exist' in problem
             or 'did not run' in problem else refused).append('%s: %s' % (name, problem))
            continue
        s = summarise(rows)
        table.append({'log': name, 'nodes': measured, 'rows': s['rows'], 'under3': s['under3'],
                      'under45': s['under45']})
    if '--json' in argv:
        print(json.dumps({'table': table, 'incomplete': incomplete, 'refused': refused}, indent=1))
    else:
        print('%-34s %7s %6s %7s %7s' % ('log', 'nodes', 'rows', 'under3', 'under4.5'))
        for t in table:
            print('%-34s %7d %6d %7d %7d' % (t['log'], t['nodes'], t['rows'], t['under3'], t['under45']))
    for line in incomplete:
        print('INCOMPLETE ' + line)
    for line in refused:
        print('REFUSED ' + line)
    if incomplete or refused:
        print('%d log(s) cannot be reported: %d INCOMPLETE, %d REFUSED' % (len(incomplete) + len(refused),
                                                                           len(incomplete), len(refused)))
        return 1
    return 0


if __name__ == '__main__':
    sys.exit(main(sys.argv[1:]))
