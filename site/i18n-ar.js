/* Arabic layer. Every entry maps the exact English text on the page to Arabic.
   Switching sets lang and dir on <html>, swaps text nodes and the few translated attributes,
   and remembers the choice. Code blocks are never touched. */
(function () {
  var AR = {
    "DESKTOP STUDIO X - Infinity Edition": "ديسكتوب ستوديو إكس - إصدار إنفينيتي",
    "INFINITY EDITION": "إصدار إنفينيتي",
    "Skins": "الثيمات",
    "Features": "المزايا",
    "Requirements": "المتطلبات",
    "Compatibility": "التوافق",
    "Download": "التنزيل",
    "Plugin SDK": "حزمة تطوير الإضافات",
    "JAVA 17 + JAVAFX · WINDOWS FIRST · ONE CODEBASE": "جافا 17 + جافا إف إكس · ويندوز أولاً · قاعدة كود واحدة",
    "One studio for the look, the readings and the behaviour of your desktop.": "استوديو واحد لمظهر سطح مكتبك، ولقراءاته، ولسلوكه.",
    "Live CPU, memory, storage and network counters read from the operating system. Four hundred and thirty skins, each changing shape, type and density, not only colour. Wallpaper control through the OS interface, always-on-top widgets, a gaming mode, a rules engine and a plugin host that runs nothing before you approve it.": "عدّادات حيّة للمعالج والذاكرة والتخزين والشبكة تُقرأ من نظام التشغيل. أربعمئة وثلاثون ثيماً، كل واحد منها يغيّر الشكل والخط والكثافة، لا اللون وحده. تحكّم في خلفية الشاشة عبر واجهة النظام، وأدوات تبقى فوق النوافذ، ووضع للألعاب، ومحرّك قواعد، ومضيف إضافات لا يشغّل شيئاً قبل موافقتك.",
    "Download status": "حالة التنزيل",
    "What each OS supports": "ما يدعمه كل نظام",
    "Every number on this page comes from the running application. Where the platform does not expose a value, the application says so instead of showing a placeholder that looks like data.": "كل رقم في هذه الصفحة يأتي من التطبيق وهو يعمل. وحين لا يوفّر النظام قيمة ما، يقول التطبيق ذلك بدلاً من عرض رقم بديل يشبه البيانات الحقيقية.",
    "430 skins, not 430 palettes": "430 ثيماً، لا 430 لوحة ألوان",
    "A skin carries surface treatment, corner geometry, border weight, shadow depth, card density and type family. The library filters by what a skin changes: whole interface, or a single element such as the taskbar, files, clock, window frame, open-apps area or lock screen. These three screenshots are the same application.": "الثيم يحمل معالجة الأسطح، وهندسة الزوايا، وسماكة الحدود، وعمق الظل، وكثافة البطاقات، وعائلة الخط. وتُصفّي المكتبة حسب ما يغيّره الثيم: الواجهة بالكامل، أو عنصر واحد مثل شريط المهام أو الملفات أو الساعة أو إطار النافذة أو منطقة التطبيقات المفتوحة أو شاشة القفل. هذه اللقطات الثلاث لتطبيق واحد.",
    "- 2px corners, no shadow, monospace, 10px card padding.": "- زوايا 2 بكسل، بلا ظل، خط ثابت العرض، حشو البطاقة 10 بكسل.",
    "- 26px corners, pill controls, violet radial backdrop, 20px padding.": "- زوايا 26 بكسل، أزرار كبسولية، خلفية بنفسجية دائرية، حشو 20 بكسل.",
    "- outline surfaces, hairline borders, generous spacing.": "- أسطح محدّدة بإطار، حدود رفيعة جداً، مسافات واسعة.",
    "What is in the build": "ما الذي يحتويه هذا الإصدار",
    "Live system dashboard": "لوحة النظام الحيّة",
    "OSHI counters sampled once a second: CPU load and per-core split, memory, storage, network throughput, uptime, process count.": "عدّادات OSHI تُقرأ مرة كل ثانية: حمل المعالج وتوزيعه على الأنوية، والذاكرة، والتخزين، وسرعة الشبكة، ومدة التشغيل، وعدد العمليات.",
    "GPU load is not shown because no portable API exposes it; the card names the adapter and says so. Temperature appears only when the firmware reports a sensor.": "لا يُعرض حمل كرت الرسوميات لأن لا واجهة برمجية محمولة تكشفه؛ البطاقة تذكر اسم الكرت وتقول ذلك صراحة. أما الحرارة فتظهر فقط حين يوفّر البرنامج الثابت حسّاساً.",
    "Skin engine": "محرّك الثيمات",
    "Hundreds of skins plus a full editor and a scope filter. Applying one rewrites the stylesheet for every open window instantly, no restart.": "مئات الثيمات مع محرّر كامل ومُصفٍّ للنطاق. تطبيق أي ثيم يعيد كتابة ورقة الأنماط لكل نافذة مفتوحة فوراً، دون إعادة تشغيل.",
    "Skins are stylesheet-driven, so a skin can change geometry and type but cannot re-arrange page content.": "الثيمات مبنية على أوراق الأنماط، لذا يستطيع الثيم تغيير الهندسة والخط، لكنه لا يستطيع إعادة ترتيب محتوى الصفحة.",
    "Desktop and wallpaper": "سطح المكتب وخلفيته",
    "Wallpaper changes go through the system's own interface: SystemParametersInfo on Windows, gsettings on GNOME, osascript on macOS. Rotation runs while the app is open.": "تغيير الخلفية يمر عبر واجهة النظام نفسها: SystemParametersInfo في ويندوز، وgsettings في جنوم، وosascript في ماك. والتبديل الدوري يعمل ما دام التطبيق مفتوحاً.",
    "Per-monitor wallpapers, video wallpapers and taskbar/Start modification are listed as unsupported on platforms where they are not available, rather than half-working.": "الخلفيات لكل شاشة على حدة، وخلفيات الفيديو، وتعديل شريط المهام أو قائمة ابدأ، تُذكر كغير مدعومة على الأنظمة التي لا تتيحها، بدلاً من أن تعمل نصف عمل.",
    "Widgets": "الأدوات",
    "Frameless always-on-top windows: digital clock, calendar, CPU, memory, network, storage and notes. Positions persist across launches.": "نوافذ بلا إطار تبقى فوق غيرها: ساعة رقمية، وتقويم، ومعالج، وذاكرة، وشبكة، وتخزين، وملاحظات. وتبقى مواضعها محفوظة بين التشغيلات.",
    "Widgets read the same counters as the dashboard; they do not add sensors of their own.": "تقرأ الأدوات العدّادات نفسها التي تقرأها اللوحة، ولا تضيف حسّاسات خاصة بها.",
    "Gaming mode": "وضع الألعاب",
    "Reduces effects, hides widgets, closes the processes on your deny list, and restores everything when it ends.": "يقلّل المؤثرات، ويخفي الأدوات، ويغلق العمليات الموجودة في قائمة المنع، ويعيد كل شيء عند انتهائه.",
    "Game and fullscreen detection use Windows APIs. On Linux and macOS those paths are disabled and labelled, not simulated. No FPS counter is claimed anywhere.": "كشف الألعاب والشاشة الكاملة يستخدم واجهات ويندوز. وفي لينكس وماك تتعطّل هذه المسارات وتُذكر بوضوح، ولا تُحاكى. ولا يُدّعى وجود عدّاد إطارات في أي مكان.",
    "Automation": "الأتمتة",
    "Rules checked every 15 seconds against the clock, application launches, game detection and fullscreen state. Every rule shows a plain-language sentence describing what it will change before you save it.": "قواعد تُفحص كل 15 ثانية مقابل الساعة، وتشغيل التطبيقات، وكشف الألعاب، وحالة الشاشة الكاملة. وكل قاعدة تعرض جملة واضحة تصف ما ستغيّره قبل أن تحفظها.",
    "System-state triggers are not implemented and are listed as such in the editor.": "المُشغّلات المبنية على حالة النظام غير منفّذة، وهي مذكورة كذلك في المحرّر.",
    "Plugin host": "مضيف الإضافات",
    "A plugin is a folder with plugin.json and jars. The host scans it, shows the permissions it declares, and runs nothing until you approve it. Safe mode disables every plugin.": "الإضافة مجلد فيه ملف plugin.json وملفات jar. يفحصه المضيف، ويعرض الأذونات التي يصرّح بها، ولا يشغّل شيئاً حتى توافق. والوضع الآمن يعطّل كل الإضافات.",
    "Plugins run in an isolated class loader with no elevation and no network rights granted by the host.": "تعمل الإضافات في محمّل أصناف معزول، بلا صلاحيات رفع، وبلا حقوق شبكة يمنحها المضيف.",
    "Assistant": "المساعد",
    "Connect your own OpenAI-compatible endpoint and key, or use the preset assistant built into the copy. The interface states which one is answering, at all times.": "اربط نقطة نهاية متوافقة مع OpenAI ومفتاحك الخاص، أو استخدم المساعد الجاهز المدمج في النسخة. والواجهة تذكر دائماً أي الاثنين يجيب.",
    "With no key stored the assistant is a rule-based preset, not a language model, and it says so on the page and in its first answer.": "بلا مفتاح محفوظ، يكون المساعد قواعد جاهزة لا نموذجاً لغوياً، وهو يقول ذلك في صفحته وفي أول إجابة له.",
    "Compatibility, stated honestly": "التوافق، بصراحة",
    "Each row states whether the capability is supported on that system or not. The compatibility layer in the application is the same table it uses at runtime.": "كل سطر يبيّن هل الخاصية مدعومة على ذلك النظام أم لا. وطبقة التوافق داخل التطبيق هي الجدول نفسه الذي يستخدمه أثناء العمل.",
    "Capability": "الخاصية",
    "Windows 10/11": "ويندوز 10/11",
    "Linux": "لينكس",
    "macOS": "ماك",
    "Live counters and charts": "العدّادات والرسوم الحيّة",
    "Supported": "مدعوم",
    "Verified": "مُتحقَّق منه",
    "Wallpaper set and rotation": "ضبط الخلفية وتبديلها",
    "SystemParametersInfo": "SystemParametersInfo",
    "GNOME via gsettings": "جنوم عبر gsettings",
    "Always-on-top widgets": "أدوات تبقى فوق النوافذ",
    "Game detection": "كشف الألعاب",
    "Not supported, stated in UI": "غير مدعوم، ومذكور في الواجهة",
    "Fullscreen detection": "كشف الشاشة الكاملة",
    "Not supported": "غير مدعوم",
    "Per-monitor wallpaper": "خلفية لكل شاشة",
    "Not in this build": "غير موجود في هذا الإصدار",
    "Video wallpaper": "خلفية فيديو",
    "Taskbar / Start modification": "تعديل شريط المهام / ابدأ",
    "Planned, not built": "مخطّط، لم يُبنَ",
    "No equivalent": "لا مقابل له",
    "GPU load": "حمل كرت الرسوميات",
    "Not exposed portably": "غير متاح بشكل محمول",
    "What it needs to run": "ما يحتاجه للتشغيل",
    "Both editions ship their own trimmed Java runtime, so nothing has to be installed first. Every number below is measured from the packages in": "الإصداران يحملان معهما زمن تشغيل جافا مختصراً، فلا حاجة لتثبيت أي شيء أولاً. وكل رقم أدناه مقيس من الحزم في",
    "on this machine, not estimated.": "على هذا الجهاز، لا مقدَّراً.",
    "Requirement": "المتطلب",
    "Lite": "لايت",
    "Full": "كامل",
    "Download size": "حجم التنزيل",
    "Disk after unpacking": "المساحة بعد فك الضغط",
    "Java": "جافا",
    "Not needed, runtime included": "غير مطلوبة، زمن التشغيل مضمّن",
    "Memory": "الذاكرة",
    "512 MB free; measured working set 254 to 315 MB": "512 ميجابايت حرة، والمقيس من 254 إلى 315 ميجابايت",
    "Processor": "المعالج",
    "x86-64 with SSE2": "x86-64 مع SSE2",
    "Windows 10 21H2 or later, Windows 11": "ويندوز 10 إصدار 21H2 أو أحدث، وويندوز 11",
    "Supported target; Windows package not built yet": "هدف مدعوم؛ حزمة ويندوز لم تُبنَ بعد",
    "Linux x64, glibc 2.28 or later": "لينكس x64، glibc 2.28 أو أحدث",
    "Measured, this package": "مقيس، هذه الحزمة",
    "Full adds the wallpaper pack and the Windows runtime on top of Lite. The Windows packages are the next build step; until they exist the table says so rather than listing a size for a file nobody can download.": "إصدار كامل يضيف حزمة الخلفيات وزمن تشغيل ويندوز فوق إصدار لايت. وحزم ويندوز هي خطوة البناء التالية؛ وإلى أن توجد، يقول الجدول ذلك بدلاً من ذكر حجم لملف لا يمكن تنزيله.",
    "This project has not published a signed installer. The table below is generated from the dist/ folder at build time: it lists real files with their real SHA-256 sums, and says plainly when there are none.": "لم ينشر هذا المشروع مثبّتاً موقّعاً. الجدول أدناه يُبنى من مجلد dist/ وقت البناء: يعرض ملفات حقيقية مع بصمات SHA-256 الحقيقية، ويقول صراحةً حين لا توجد ملفات.",
    "File": "الملف",
    "Size": "الحجم",
    "SHA-256": "SHA-256",
    "Build it yourself": "ابنِه بنفسك",
    "Requires JDK 17 and JavaFX 17. Packaging scripts for jlink images (Lite and Full per platform) live in": "يتطلب JDK 17 وJavaFX 17. وسكربتات التغليف لصور jlink (لايت وكامل لكل نظام) موجودة في",
    "packaging/": "packaging/",
    ". No release date, download link or checksum appears on this page unless a file exists.": ". ولا يظهر على هذه الصفحة تاريخ إصدار ولا رابط تنزيل ولا بصمة إلا إذا كان الملف موجوداً.",
    "Implement one interface, declare what you need, ship a folder.": "نفّذ واجهة واحدة، وأعلن ما تحتاجه، وسلّم مجلداً.",
    "plugin.json carries id, name, version, mainClass, permissions and jars. A sample plugin lives in": "ملف plugin.json يحمل المعرّف والاسم والإصدار وmainClass والأذونات وملفات jar. وهناك إضافة نموذجية في",
    "sdk/samples/hello-panel": "sdk/samples/hello-panel",
    "and is loaded by the host in this build.": "وهي محمّلة من المضيف في هذا الإصدار.",
    "Built as a JavaFX application, not a native Win32 program, and stated as such in the application's About page. Not affiliated with Microsoft or MSI; third-party themes are mentioned as inspiration only.": "مبني كتطبيق JavaFX، لا كبرنامج Win32 أصلي، وهذا مذكور في صفحة \"حول\" داخل التطبيق. غير تابع لمايكروسوفت ولا لـ MSI؛ والثيمات الخارجية تُذكر كمصدر إلهام فقط."
  };
  var ATTRS = {
    "Skins gallery": "معرض الثيمات",
    "Lite": "لايت",
    "Full": "كامل",
    "Requirement": "المتطلب",
    "Capability": "الخاصية",
    "Windows 10/11": "ويندوز 10/11",
    "Linux": "لينكس",
    "macOS": "ماك",
    "File": "الملف",
    "Size": "الحجم",
    "SHA-256": "SHA-256",
    "Build": "البناء"
  };

  function walkText(root, fn) {
    var walker = document.createTreeWalker(root, NodeFilter.SHOW_TEXT, {
      acceptNode: function (n) {
        var p = n.parentNode;
        if (!p) return NodeFilter.FILTER_REJECT;
        var tag = p.nodeName.toLowerCase();
        if (tag === 'script' || tag === 'style' || tag === 'pre' || tag === 'code') return NodeFilter.FILTER_REJECT;
        if (!n.nodeValue || !n.nodeValue.trim()) return NodeFilter.FILTER_REJECT;
        return NodeFilter.FILTER_ACCEPT;
      }
    });
    var nodes = [], n;
    while ((n = walker.nextNode())) nodes.push(n);
    nodes.forEach(fn);
  }

  var originals = [];
  function collect() {
    originals = [];
    walkText(document.body, function (n) { originals.push([n, n.nodeValue]); });
    var titleEl = document.querySelector('title');
    if (titleEl) originals.push([titleEl.firstChild, titleEl.firstChild.nodeValue]);
  }

  function applyArabic() {
    if (!originals.length) collect();
    originals.forEach(function (pair) {
      var node = pair[0], text = pair[1];
      if (!node) return;
      var key = text.trim().replace(/\s+/g, ' ');
      var ar = AR[key];
      if (ar) { node.nodeValue = text.replace(text.trim(), ar); return; }
      // generated strings carry a date or commit, so they are matched by shape
      if (/·\s*page generated/.test(key)) {
        node.nodeValue = text.replace(/·\s*page generated\s*([^·]+)$/, '· تم توليد الصفحة $1');
      } else if (/·\s*commit\s*$/.test(key)) {
        node.nodeValue = text.replace(/·\s*commit\s*$/, '· الإيداع');
      }
    });
    document.querySelectorAll('[alt]').forEach(function (el) {
      var ar = ATTRS[el.getAttribute('alt')];
      if (ar) el.setAttribute('alt', ar);
    });
    document.querySelectorAll('[data-label]').forEach(function (el) {
      var ar = ATTRS[el.getAttribute('data-label')];
      if (ar) el.setAttribute('data-label', ar);
    });
    document.documentElement.lang = 'ar';
    document.documentElement.dir = 'rtl';
    document.body.classList.add('is-ar');
  }

  function applyEnglish() {
    originals.forEach(function (pair) { if (pair[0]) pair[0].nodeValue = pair[1]; });
    document.querySelectorAll('[alt]').forEach(function (el) {
      for (var k in ATTRS) { if (ATTRS[k] === el.getAttribute('alt')) el.setAttribute('alt', k); }
    });
    document.querySelectorAll('[data-label]').forEach(function (el) {
      for (var k in ATTRS) { if (ATTRS[k] === el.getAttribute('data-label')) el.setAttribute('data-label', k); }
    });
    document.documentElement.lang = 'en';
    document.documentElement.dir = 'ltr';
    document.body.classList.remove('is-ar');
  }

  window.DSX_LANG = {
    set: function (code) {
      if (code === 'ar') applyArabic(); else applyEnglish();
      try { localStorage.setItem('dsx.lang', code); } catch (e) {}
      var btn = document.getElementById('langToggle');
      if (btn) btn.textContent = code === 'ar' ? 'English' : 'العربية';
      document.dispatchEvent(new CustomEvent('dsx:lang', { detail: code }));
    }
  };

  document.addEventListener('DOMContentLoaded', function () {
    collect();
    var btn = document.getElementById('langToggle');
    if (btn) btn.addEventListener('click', function () {
      window.DSX_LANG.set(document.documentElement.lang === 'ar' ? 'en' : 'ar');
    });
    var saved = null;
    try { saved = localStorage.getItem('dsx.lang'); } catch (e) {}
    if (saved === 'ar') window.DSX_LANG.set('ar');
  });
})();
