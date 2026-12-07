import re, os, io

VIEWS = 'app/src/main/java/com/dsx/ui/views'

# labels that are currently built in code and never reach the translation table
ROW_LABELS = ["Name","Architecture","Available","Base frequency","CPU temperature","CPU voltage","Display",
              "Displays","Fan speeds","GPU load","Kernel / build","Logical threads","Model","Page size",
              "Physical cores","Physical modules","Processes","Reported by the system","Runs on","Total","Uptime"]
PREFIXES = ["Log file: ","Mechanism on this system: ","Sampling interval: ","Saved to ","Version ",
            "Permissions: ","Detection failed: ","Last error: ","Plugin panel failed: ","This rule will: "]

changed = 0
for fn in sorted(os.listdir(VIEWS)):
    if not fn.endswith('.java'):
        continue
    p = os.path.join(VIEWS, fn)
    s = open(p, encoding='utf-8').read()
    orig = s
    for lab in ROW_LABELS:
        s = s.replace('row(%s, "%s"' % ('X', lab), 'row(X, "%s"' % lab)  # no-op guard
        s = re.sub(r'row\((\w+), "' + re.escape(lab) + r'"', r'row(\1, T.t("' + lab + r'")', s)
    for pre in PREFIXES:
        s = s.replace('setText("%s"' % pre, 'setText(T.t("%s")' % pre)
        s = s.replace('new Label("%s"' % pre, 'new Label(T.t("%s")' % pre)
    s = s.replace('new Label("user")', 'new Label(T.t("user"))')
    if s != orig:
        open(p, 'w', encoding='utf-8').write(s)
        changed += 1
        print('patched', fn)

AR = {
 "Name":"الاسم","Architecture":"المعمارية","Available":"متاح","Base frequency":"التردد الأساسي",
 "CPU temperature":"حرارة المعالج","CPU voltage":"جهد المعالج","Display":"الشاشة","Displays":"الشاشات",
 "Fan speeds":"سرعات المراوح","GPU load":"حمل كرت الرسوميات","Kernel / build":"النواة / الإصدار",
 "Logical threads":"الخيوط المنطقية","Model":"الطراز","Page size":"حجم الصفحة",
 "Physical cores":"الأنوية الفيزيائية","Physical modules":"الوحدات الفيزيائية","Processes":"العمليات",
 "Reported by the system":"كما يبلّغ النظام","Runs on":"يعمل على","Total":"الإجمالي","Uptime":"مدة التشغيل",
 "Log file: ":"ملف السجل: ","Mechanism on this system: ":"الآلية على هذا النظام: ",
 "Sampling interval: ":"فاصل القياس: ","Saved to ":"محفوظ في ","Version ":"الإصدار ",
 "Permissions: ":"الأذونات: ","Detection failed: ":"فشل الكشف: ","Last error: ":"آخر خطأ: ",
 "Plugin panel failed: ":"فشل لوحة الإضافة: ","This rule will: ":"هذه القاعدة سوف: ","user":"المستخدم",
}

q = 'app/resources/i18n/ar.tsv'
have = {l.split('\t')[0] for l in open(q, encoding='utf-8').read().splitlines() if '\t' in l}
added = 0
with open(q, 'a', encoding='utf-8') as f:
    for en, ar in AR.items():
        if en not in have:
            f.write(en + '\t' + ar + '\n')
            added += 1
print('files patched:', changed, 'translations added:', added)
