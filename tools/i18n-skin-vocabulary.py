import re

# 1) the theme card shows the composed description, not the stored English one
p = 'app/src/main/java/com/dsx/ui/views/ThemesView.java'
s = open(p, encoding='utf-8').read()
if 'import com.dsx.theme.SkinText;' not in s:
    s = s.replace('import com.dsx.theme.Theme;', 'import com.dsx.theme.SkinText;\nimport com.dsx.theme.Theme;', 1)
s = s.replace('c.subtitle(th.description);', 'c.subtitle(SkinText.describe(th));')
open(p, 'w', encoding='utf-8').write(s)
print('theme card uses SkinText:', 'SkinText.describe(th)' in s)

rows = [
# palette identity lines
("coal and hot iron, warm metal highlights", "فحم وحديد ساخن، ولمعات معدن دافئة"),
("cold blue steel with icy edge light", "فولاذ أزرق بارد بضوء جليدي على الحواف"),
("library green, quiet and papery", "أخضر مكتبي هادئ بملمس ورقي"),
("violet smoke with pink bloom", "دخان بنفسجي مع توهج وردي"),
("aged copper against oxidised green", "نحاس عتيق على أخضر مؤكسد"),
("sun-on-black, high contrast amber", "شمس على سواد، كهرماني عالي التباين"),
("teal depth with coral-free clarity", "عمق أزرق مخضر بصفاء بلا مرجانيات"),
("stone grey, no colour noise", "رمادي حجري بلا ضجيج لوني"),
("brush-ink black with one blue note", "سواد حبر الفرشاة مع نغمة زرقاء واحدة"),
("dark red field, lunar glow", "حقل أحمر داكن مع توهج قمري"),
("rain-slick cyan with violet reflection", "سماوي مبلل بالمطر مع انعكاس بنفسجي"),
("amber phosphor console", "كهرماني فسفوري كشاشة قديمة"),
("jade PCB traces on black", "مسارات يشم على سواد"),
("naval steel, disciplined blue", "فولاذ بحري، أزرق منضبط"),
("warm paper with terracotta ink", "ورق دافئ بحبر طيني"),
("glazed white with cobalt lines", "أبيض مزجج بخطوط كوبالتية"),
("muted studio green, editorial calm", "أخضر استوديو خافت، هدوء تحريري"),
("graphite on off-white, accounting clean", "جرافيت على أبيض مائل، نظافة محاسبية"),
("pale rose with berry accent", "وردي شاحب مع لمسة توتية"),
("cocoa and cream, café light", "كاكاو وكريمة، ضوء مقهى"),
("deep ultraviolet with neon violet", "فوق بنفسجي عميق مع بنفسجي نيوني"),
("hazard orange, industrial signal", "برتقالي تحذيري، إشارة صناعية"),
("mint frost on deep green", "نعناعي صقيعي على أخضر عميق"),
("brick red with warm dust", "أحمر طوبي مع غبار دافئ"),
("low-light neutral with soft indigo", "محايد لإضاءة خفيفة مع نيلي ناعم"),
("oxidised copper-green, museum quiet", "أخضر نحاسي مؤكسد، هدوء متحفي"),
# shape names, as they appear inside the sentence
("glass grid", "شبكة زجاجية"),
("hard edge", "حافة صلبة"),
("soft pill", "كبسولة ناعمة"),
("outline sheet", "صحيفة خطية"),
("neon frame", "إطار نيون"),
("console slab", "لوح طرفية"),
("editorial serif", "تحريري مذيّل"),
("dense panel", "لوحة كثيفة"),
("lifted glass", "زجاج مرتفع"),
("quiet mono", "أحادي هادئ"),
# shape phrases
("layered glass surfaces on a diagonal wash", "أسطح زجاجية متعددة الطبقات على غسل قطري"),
("square corners, flat fills, zero shadow", "زوايا قائمة وتعبئات مسطحة بلا ظل"),
("very round glass with a radial bloom", "زجاج دائري جداً مع توهج شعاعي"),
("hairline outlines instead of filled cards", "خطوط رفيعة بدل البطاقات الممتلئة"),
("lit borders over a two-point mesh backdrop", "حدود مضيئة على خلفية شبكية بنقطتين"),
("solid slab panels, monospaced throughout", "ألواح صلبة بخط ثابت العرض في كل مكان"),
("serif headings with generous margins", "عناوين مذيّلة وهوامش واسعة"),
("tight padding, information first", "حشو ضيق، والمعلومة أولاً"),
("deeper glass with a stronger lift", "زجاج أعمق برفع أقوى"),
("monospaced body, sans headings, no shadow", "نص ثابت العرض وعناوين بلا حواف وظل"),
# the two sentence templates
("{0}, cut as {1}: {2}. Changes the whole interface.", "{0}، مقطوعة على {1}: {2}. تُغيّر الواجهة بالكامل."),
("{0}, applied to the {1} only. Rest of the interface keeps the current skin.",
 "{0}، مطبَّقة على {1} فقط. وباقي الواجهة يحتفظ بالثيم الحالي."),
]
q = 'app/resources/i18n/ar.tsv'
have = {L.split('\t')[0] for L in open(q, encoding='utf-8').read().splitlines() if '\t' in L}
added = 0
with open(q, 'a', encoding='utf-8') as f:
    for en, ar in rows:
        if en not in have:
            f.write(en + '\t' + ar + '\n')
            added += 1
print('vocabulary entries added', added)
