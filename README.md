# RYXO

**RYXO Desktop** — سطح مكتب لويندوز ولينكس: ثيمات وسكينات، ويدجت، دوك، أتمتة، ومساعد.
**RYXO Desktop** — a desktop for Windows and Linux: themes and skins, widgets, a dock, automation, and an assistant.

الإصدار الحالي / Current version: **2.5.5**

---

## العربية

### ما هو RYXO

RYXO سطح مكتب بواجهة من تصميمه: خلفية وثيم كامل، بطاقات زجاجية، ساعة، دوك، بطاقة وسائط، ويدجت، ومركز إشعارات. وفوق ذلك أدوات النظام (معالجات، رام، تخزين، شبكة)، والأتمتة، ووضع الألعاب، والمساعد.

تغيير خلفية سطح المكتب يمر عبر واجهة النظام نفسها على ويندوز وعلى GNOME، وحين يرفض النظام التغيير يقول التطبيق ذلك ولا يدّعي أنه نجح.

### الإصدارات

| الإصدار | ما فيه |
| --- | --- |
| **Lite** | سطح المكتب وثيماته وسكيناته، اللانشر، الأتمتة، سجل الحافظة، الحِزم (Profiles)، الاستعادة والنسخ الاحتياطي. |
| **Max** | كل ما في Lite، وزائد وضع الألعاب وصفحاته. |
| **Infinity** | كل ما في Max، وزائد صفحات الاستوديو (Theme Studio، Visual Studio، Icon Studio، Widget Studio، Mod Forge)، والرابط بين سطح المكتب و RYXO AI، والمساعد Lisa. |

Infinity هو الإصدار الوحيد الذي يحمل موديلاً (Qwen2.5-0.5B) والبرنامج الذي يشغّله، فيعمل المساعد بلا إنترنت وبلا مفتاح. ومن يريد موديلاً أكبر يضع مفتاحه لمزوّد متوافق مع OpenAI؛ المفتاح يُخزَّن بصلاحيات المالك فقط ولا يُكتب في أي سجل.

### ما فيه الآن

- **300 ثيم سطح مكتب**، كل واحد تصميم كامل: خلفية مشهد خاص، لوحة ألوان، أشكال بطاقات، دوك، شكل ساعة، ومعالجة أيقونات.
- **20 سكيناً** تغيّر الشكل والكثافة والمسافات والخطوط، وتعمل مع أي ثيم.
- **Theme Studio** (Infinity) لبناء ثيم من لوحة ألوان ومشهد، ومحرر الثيم في كل إصدار: معاينة، تصدير، استيراد، وتطبيق فوري.
- **محرر السكينات**: لون وخط واستدارة زاوية وتوهج، يُحفظ JSON.
- **وضع الأداء** الذي يُسقط التوهج والظلال.
- **سطح المكتب**: خلفية، بطاقات زجاجية بطبقات، ساعة حيّة، دوك بـ **34 شكلاً**، بطاقة وسائط بأزرار تشغيل، محلل طيف صوتي، ومركز إشعارات داخل التطبيق.
- **ويدجت**: ساعة، تقويم، معالجات الذاكرة والمعالج والشبكة والتخزين، وملاحظات — والمواضع تُحفظ بين التشغيلات.
- **لوحة النظام**: معالجات ورام وتخزين وشبكة كل ثانية على شكل رسوم، وصفحة نظام تعرض العتاد ومنافذ الشبكة والمستشعرات والشاشات وجدول ما تستطيعه هذه الآلة وما لا تستطيعه.
- **الألعاب** (Max و Infinity): تعريف الألعاب، حِزم لكل لعبة، إغلاق لطيف للتطبيقات الخلفية مع قائمة حماية لعمليات النظام، وقياسات قبل وبعد.
- **الأتمتة**: سبع حِزم (Gaming، Work، Study، Night، Performance، Battery Saving، Custom)، وقواعد تعمل على موعد أو عند تشغيل تطبيق أو بدء لعبة أو ملء الشاشة، وكل قاعدة تُعرض جملة واضحة قبل الحفظ.
- **Lisa المساعدة** (Infinity): تعمل بلا مفتاح من قدرات التطبيق نفسها ومن أرقامه الحيّة، بالعربية والإنجليزية.
- **أدوات**: لانشر يقرأ اختصارات النظام، مركز الحافظة، Icon Studio و Mod Forge (Infinity)، والاستعادة والنسخ الاحتياطي ببصمات تحقّق.
- **سبع لغات للواجهة**: العربية، الإنجليزية، الإسبانية، الفرنسية، الألمانية، البرتغالية (البرازيل)، الصينية (المبسطة).
- **استعادة بعد الانهيار**: خروج غير نظيف يُلاحَظ في التشغيل التالي، فيدخل التطبيق الوضع الآمن ويقول ما حدث.

### التشغيل من المصدر

تحتاج JDK 17، وجارات JavaFX 17.0.13 لِمنصّتك، وجارات JNA وOSHI وSLF4J وsqlite-jdbc.

```bash
export JH=~/jdk/jdk-17.0.21.1+2     # JDK 17
export JFX=~/jfx                    # javafx-{base,graphics,controls,media}-17.0.13-<platform>.jar
export LIBS=~/libs                  # jna, jna-platform, oshi-core, slf4j-api, sqlite-jdbc
bash build.sh                       # writes build/ryxo.jar
java -cp "build/ryxo.jar:$(ls $JFX/*.jar $LIBS/*.jar | tr '\n' ':')" com.dsx.ui.Main
```

`build.sh` يقرأ الإصدار من `app/version.txt` ويولّد `com.dsx.core.AppVersion` منه، ويحذف كل برامج الاختبار من الجار.

### البناء للحِزم

```bash
bash packaging/build-windows-edition.sh infinity   # Lite أو max أو infinity
bash packaging/build-linux.sh                      # لينكس: إصدار Infinity واحد
```

كل حزمة تحمل `BUILD.txt` فيه الـ commit والوقت والإصدار والإصدار الفرعي، ويحمل الإصدار Infinity أيضاً ملفات الإشعارات والمكوّنات الخارجية.

### الترقيم

رقم الإصدار مكتوب في مكان واحد: `app/version.txt`. و`tools/version-check.py` يفشل البناء إذا خالف أي ملف يشحن رقماً هذا الرقم.

### الترخيص

© 2026 Mohamed.A.F. كل الحقوق محفوظة.
المكوّنات الخارجية التي تُشحن مع التطبيق، بإصداراتها ورخصها ونصوص الرخص كاملة، في `THIRD-PARTY-NOTICES.txt` داخل كل حزمة.

---

## English

### What RYXO is

RYXO is a desktop with an interface of its own: a wallpaper and a whole theme, layered glass cards, a live clock, a dock, a media card, widgets, and an in-app notification centre. On top of that sit the system tools (CPU, RAM, storage, network), automation, gaming mode, and the assistant.

Changing the desktop wallpaper goes through the system's own API on Windows and on GNOME, and where the system refuses the change the app says so instead of pretending it worked.

### Editions

| Edition | What it has |
| --- | --- |
| **Lite** | The desktop, its themes and skins, the launcher, automation, clipboard history, profiles, recovery and backup. |
| **Max** | Everything in Lite, plus gaming mode and its pages. |
| **Infinity** | Everything in Max, plus the studio pages (Theme Studio, Visual Studio, Icon Studio, Widget Studio, Mod Forge), the link between the desktop and RYXO AI, and the Lisa assistant. |

Infinity is the only edition that carries a model (Qwen2.5-0.5B) and the program that runs it, so the assistant works with no internet and no key. A larger model can be used by bringing your own key for an OpenAI-compatible endpoint; the key is stored with owner-only permissions and never logged.

### What is in it today

- **300 desktop themes**, each a full redesign: its own wallpaper scene, palette, card shapes, dock, clock face and icon treatment.
- **20 skins** that change shape, density, spacing and type as well as colour, and pair with any theme.
- **Theme Studio** (Infinity) to build a theme from a palette and a scene, and the theme editor card in every edition: preview, export, import, apply instantly.
- **Skin editor**: colour, font, corner radius and glow, saved as JSON.
- **Performance mode** that drops glow and shadows.
- **The desktop surface**: wallpaper, layered glass cards, a live clock, a dock in **34 styles**, a media card with transport controls, a spectrum visualizer, and an in-app notification centre.
- **Widgets**: clock, calendar, CPU/memory/network/storage monitors and notes, with positions remembered between runs.
- **System dashboard**: CPU, RAM, storage and network sampled every second and drawn as sparklines, and a system page with the hardware, network adapters, sensors, displays, and a capability table that says what this machine can and cannot do.
- **Gaming** (Max and Infinity): game detection, per-game profiles, graceful close of background apps with a protected-process deny list, and before-and-after measurements.
- **Automation**: seven profiles (Gaming, Work, Study, Night, Performance, Battery Saving, Custom), rules that fire on a schedule, on an application launching, on a game starting, and on fullscreen, with every rule shown as a plain sentence before you save it.
- **Lisa, the assistant** (Infinity): works with no key, answering from the app's own capabilities and live counters, in English and Arabic.
- **Tools**: a launcher that reads the system's own shortcuts, clipboard centre, Icon Studio and Mod Forge (Infinity), and recovery and backup with checksums recorded.
- **Seven interface languages**: Arabic, English, Spanish, French, German, Portuguese (Brazil), Chinese (Simplified).
- **Crash recovery**: an unclean exit is noticed on the next start, safe mode engages, and the app says what happened.

### Running it from source

You need JDK 17, the JavaFX 17.0.13 jars for your platform, and the JNA, OSHI, SLF4J and sqlite-jdbc jars.

```bash
export JH=~/jdk/jdk-17.0.21.1+2     # JDK 17
export JFX=~/jfx                    # javafx-{base,graphics,controls,media}-17.0.13-<platform>.jar
export LIBS=~/libs                  # jna, jna-platform, oshi-core, slf4j-api, sqlite-jdbc
bash build.sh                       # writes build/ryxo.jar
java -cp "build/ryxo.jar:$(ls $JFX/*.jar $LIBS/*.jar | tr '\n' ':')" com.dsx.ui.Main
```

`build.sh` reads the version from `app/version.txt` and generates `com.dsx.core.AppVersion` from it, and strips every test program out of the jar.

### Packaging

```bash
bash packaging/build-windows-edition.sh infinity   # lite, max or infinity
bash packaging/build-linux.sh                      # Linux: the single Infinity package
```

Every package carries a `BUILD.txt` with the commit, the build time, the version and the edition, and the Infinity package carries the third-party notices and the model runtime.

### Versioning

The version is written down in exactly one place: `app/version.txt`. `tools/version-check.py` fails the build when any shipped file states a different number.

### Licence

© 2026 Mohamed.A.F. All Rights Reserved.
The third-party components that ship with the application, with their versions and their licence texts in full, are in `THIRD-PARTY-NOTICES.txt` inside every package.
