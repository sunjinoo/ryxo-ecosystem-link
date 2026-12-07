import re

# fall back to a table lookup for hand-written descriptions (the 14 built-in themes)
p = 'app/src/main/java/com/dsx/theme/SkinText.java'
s = open(p, encoding='utf-8').read()
s = s.replace('        if (identity.isEmpty()) return th.description;',
              '        if (identity.isEmpty()) return T.t(th.description);')
s = s.replace('            return th.description;\n        }\n        for (Object o : labels)',
              '            return T.t(th.description);\n        }\n        for (Object o : labels)')
s = s.replace('        return th.description;\n    }\n}',
              '        return T.t(th.description);\n    }\n}')
open(p, 'w', encoding='utf-8').write(s)
print('fallbacks now translate hand-written descriptions:', s.count('T.t(th.description)'))

rows = [
("Deep black with a hot red edge. Built for the gaming dashboard.", "أسود عميق بحافة حمراء ساخنة. مصمم للوحة الألعاب."),
("Night-city cyan and magenta over near-black glass.", "سماوي وأرجواني مدينة ليلية على زجاج شبه أسود."),
("Cool light interface for daylight work.", "واجهة فاتحة باردة للعمل في ضوء النهار."),
("Indigo depth with a violet accent.", "عمق نيلي مع لمسة بنفسجية."),
("Terminal green on black, minimal chrome.", "أخضر طرفية على سواد، بأقل عناصر زخرفية."),
("Graphite and steel with no colour noise.", "جرافيت وفولاذ بلا ضجيج لوني."),
("Cold blue console look with soft glow.", "مظهر طرفية أزرق بارد مع توهج ناعم."),
("Quiet, dense and neutral. Least visual noise.", "هادئ وكثيف ومحايد. أقل ضجيج بصري."),
("Flat graphite slabs, square corners, no shadow at all. Nothing decorative.",
 "ألواح جرافيت مسطحة، زوايا قائمة، وبلا ظل إطلاقاً. لا شيء زخرفي."),
("Paper-white outline skin: hairline borders instead of fills, generous air.",
 "ثيم ورقي أبيض بخطوط رفيعة بدل التعبئات، ومساحات واسعة."),
("Monospaced terminal skin with square chips and a lit grid backdrop.",
 "ثيم طرفية بخط ثابت العرض، وشرائح مربعة، وخلفية شبكية مضيئة."),
("Very round glass bubbles over a violet glow. The softest skin in the set.",
 "فقاعات زجاجية دائرية جداً على توهج بنفسجي. أنعم ثيم في المجموعة."),
("Green-on-black console: monospace everywhere, tight padding, flat panels.",
 "طرفية خضراء على سواد: خط ثابت العرض في كل مكان، وحشو ضيق، وألواح مسطحة."),
("Serif headings on warm paper. Reads like a magazine, not a console.",
 "عناوين مذيّلة على ورق دافئ. تُقرأ كمجلة لا كطرفية."),
]
q = 'app/resources/i18n/ar.tsv'
have = {L.split('\t')[0] for L in open(q, encoding='utf-8').read().splitlines() if '\t' in L}
added = 0
with open(q, 'a', encoding='utf-8') as f:
    for en, ar in rows:
        if en not in have:
            f.write(en + '\t' + ar + '\n')
            added += 1
print('theme descriptions added', added)
