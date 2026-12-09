p = 'app/src/main/java/com/dsx/ui/views/GamingView.java'
s = open(p, encoding='utf-8').read()
s = s.replace('Label label = new Label("- " + l);', 'Label label = new Label("- " + T.t(l));')
open(p, 'w', encoding='utf-8').write(s)
print('limits loop translated:', 'T.t(l)' in s)

rows = [
("Never terminates Windows system processes, antivirus, security software, drivers, audio services, input services or accessibility tools.",
 "لا يُنهي عمليات ويندوز أو برامج الحماية أو تعريفات الأجهزة أو خدمات الصوت أو الإدخال أو أدوات إمكانية الوصول."),
("Never force-kills anything: a graceful close request only, and you confirm each one.",
 "لا يُغلق أي شيء بالقوة: طلب إغلاق لطيف فقط، وأنت تؤكّد كل طلب."),
("Never interferes with game anti-cheat systems.", "لا يتداخل مع أنظمة مكافحة الغش في الألعاب."),
("Never disables security software or Windows protections.", "لا يُعطّل برامج الحماية أو وسائل حماية ويندوز."),
("Does not claim frame-rate improvements: it cannot measure FPS without hooking the game.",
 "لا يدّعي تحسين معدل الإطارات: لا يستطيع قياس الإطارات في الثانية دون الوصول إلى اللعبة."),
("Reopens previously closed applications only if you ask it to; anything it cannot restore is reported.",
 "يعيد فتح التطبيقات التي أُغلقت فقط إذا طلبت ذلك؛ وكل ما لا يستطيع استعادته يُبلَّغ عنه."),
("Fully supported", "مدعوم بالكامل"),
("Partially supported", "مدعوم جزئياً"),
]
q = 'app/resources/i18n/ar.tsv'
have = {L.split('\t')[0] for L in open(q, encoding='utf-8').read().splitlines() if '\t' in L}
added = 0
with open(q, 'a', encoding='utf-8') as f:
    for en, ar in rows:
        if en not in have:
            f.write(en + '\t' + ar + '\n')
            added += 1
print('added', added)
