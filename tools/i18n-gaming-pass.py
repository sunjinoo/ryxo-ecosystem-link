import re

p = 'app/src/main/java/com/dsx/ui/views/GamingView.java'
s = open(p, encoding='utf-8').read()
reps = [
('''Label cap = new Label("Detection support: " + PlatformInfo.label(PlatformInfo.capability("fullscreen.detect"))
                + " - " + PlatformInfo.note("fullscreen.detect"));''',
 '''Label cap = new Label(T.fmt("Detection support: {0} - {1}",
                T.t(PlatformInfo.label(PlatformInfo.capability("fullscreen.detect"))),
                T.t(PlatformInfo.note("fullscreen.detect"))));'''),
('''Label note = new Label("No frame-rate promises. This build measures CPU and memory before and after the mode changes, "
                + "not frames per second, because it cannot hook a game's renderer.");''',
 '''Label note = new Label(T.t("No frame-rate promises. This build measures CPU and memory before and after the mode changes, not frames per second, because it cannot hook a game's renderer."));'''),
('''Label note = new Label("Pick from running applications. Closing is graceful and always asks first. "
                + "System, security, driver, audio, input and accessibility processes are refused, and anti-cheat is never touched.");''',
 '''Label note = new Label(T.t("Pick from running applications. Closing is graceful and always asks first. System, security, driver, audio, input and accessibility processes are refused, and anti-cheat is never touched."));'''),
('''detectionLabel.setText((d.fullscreen ? "Fullscreen application detected: " : "Foreground application: ")
                    + (d.process == null || d.process.isBlank() ? "none" : d.process) + " - " + d.note);''',
 '''detectionLabel.setText(d.fullscreen
                    ? T.fmt("Fullscreen application detected: {0} - {1}", d.process == null || d.process.isBlank() ? T.t("none") : d.process, d.note)
                    : T.fmt("Foreground application: {0} - {1}", d.process == null || d.process.isBlank() ? T.t("none") : d.process, d.note));'''),
('''modeLabel.setText(ctx.gaming.active() ? "Gaming mode: ON" + (ctx.gaming.activeGame().isBlank() ? "" : " (" + ctx.gaming.activeGame() + ")") : "Gaming mode: off");''',
 '''modeLabel.setText(ctx.gaming.active()
                ? T.t("Gaming mode: ON") + (ctx.gaming.activeGame().isBlank() ? "" : " (" + ctx.gaming.activeGame() + ")")
                : T.t("Gaming mode: off"));'''),
]
n = 0
for a, b in reps:
    if a in s:
        s = s.replace(a, b)
        n += 1
open(p, 'w', encoding='utf-8').write(s)
print('gaming patched', n, 'of', len(reps))

a2 = 'app/src/main/java/com/dsx/ui/views/AboutView.java'
t = open(a2, encoding='utf-8').read()
t = t.replace('row(box, "Application type", "Java desktop application (JavaFX). Not a native Windows binary; see the compatibility matrix.");',
              'row(box, "Application type", T.t("Java desktop application (JavaFX). Not a native Windows binary; see the compatibility matrix."));')
open(a2, 'w', encoding='utf-8').write(t)

rows = [("Detection support: {0} - {1}", "دعم الاكتشاف: {0} - {1}"),
("No frame-rate promises. This build measures CPU and memory before and after the mode changes, not frames per second, because it cannot hook a game's renderer.",
 "لا وعود بمعدل الإطارات. هذا الإصدار يقيس المعالج والذاكرة قبل تغيير الوضع وبعده، لا الإطارات في الثانية، لأنه لا يستطيع الوصول إلى مُصيِّر اللعبة."),
("Pick from running applications. Closing is graceful and always asks first. System, security, driver, audio, input and accessibility processes are refused, and anti-cheat is never touched.",
 "اختر من التطبيقات قيد التشغيل. الإغلاق لطيف ويسأل أولاً دائماً. تُرفض عمليات النظام والحماية والتعريفات والصوت والإدخال وإمكانية الوصول، ولا تُمس برامج مكافحة الغش أبداً."),
("Fullscreen application detected: {0} - {1}", "تطبيق بملء الشاشة: {0} - {1}"),
("Foreground application: {0} - {1}", "التطبيق في المقدمة: {0} - {1}"),
("none", "لا شيء"),
("Gaming mode: ON", "وضع الألعاب: مفعّل"),
("Gaming mode: off", "وضع الألعاب: متوقف"),
("Supported", "مدعوم"),
("Unsupported", "غير مدعوم"),
("X11 EWMH fullscreen state", "حالة ملء الشاشة عبر X11 EWMH"),
("Java desktop application (JavaFX). Not a native Windows binary; see the compatibility matrix.",
 "تطبيق سطح مكتب بـ Java (JavaFX). ليس برنامجاً أصلياً لويندوز؛ انظر مصفوفة التوافق.")]
q = 'app/resources/i18n/ar.tsv'
have = {L.split('\t')[0] for L in open(q, encoding='utf-8').read().splitlines() if '\t' in L}
added = 0
with open(q, 'a', encoding='utf-8') as f:
    for en, ar in rows:
        if en not in have:
            f.write(en + '\t' + ar + '\n')
            added += 1
print('added', added)
