#!/usr/bin/env python3
"""Emits the skin description vocabulary so the app can compose a description in any language.

The 430 skin descriptions are not 430 sentences: they are built from 26 palette identity lines, 10 shape
names, 10 shape phrases, 6 component element labels and two sentence templates. Translating the vocabulary
gives every skin a real description in every language, and it stays correct when a skin changes.
"""
import ast, json, re

src = open('assets/gen-skin-library.py', encoding='utf-8').read()


def block(name):
    m = re.search(name + r"\s*=\s*\[(.*?)\n\]", src, re.S)
    return ast.literal_eval("[" + m.group(1) + "]")


PALETTES, SHAPES, COMPONENTS = block('PALETTES'), block('SHAPES'), block('COMPONENTS')

# the shape phrases live inside main() as a dict literal
m = re.search(r'\{\s*\n(\s*"(?:[^"\\]|\\.)*":\s*"(?:[^"\\]|\\.)*",?\s*\n)+\s*\}\[s\[0\]\]', src)
phrases = dict(re.findall(r'"([^"]+)":\s*"([^"]+)"', m.group(0))) if m else {}

vocab = {
    "palette_identity": {p[0]: p[11] for p in PALETTES},
    "shape_phrase": phrases,
    "shape_names": [s[0] for s in SHAPES],
    "component_labels": [c[0] for c in COMPONENTS],
    "templates": {
        "comprehensive": "{0}, cut as {1}: {2}. Changes the whole interface.",
        "component": "{0}, applied to the {1} only. Rest of the interface keeps the current skin.",
    },
    "note": "Translate the values, not the keys: the keys are the English source strings the app looks up.",
}
out = 'app/resources/skins/vocabulary.json'
json.dump(vocab, open(out, 'w', encoding='utf-8'), indent=1, ensure_ascii=False)
print('palettes', len(vocab['palette_identity']), 'phrases', len(phrases),
      'shapes', len(vocab['shape_names']), 'components', len(vocab['component_labels']))
print('written', out)
