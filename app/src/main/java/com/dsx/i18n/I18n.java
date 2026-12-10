package com.dsx.i18n;

import com.dsx.core.Log;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Language layer. Every string the interface asks for goes through tr(key): the active language first, then
 * English, then the key itself. Arabic switches the whole interface to right-to-left.
 *
 * Switching language rebuilds the shell's labels in place; no restart.
 */
public final class I18n {

    public static final class Lang {
        public final String code;
        public final String name;
        public final boolean rtl;
        public final Map<String, String> strings;
        Lang(String code, String name, boolean rtl, Map<String, String> strings) {
            this.code = code; this.name = name; this.rtl = rtl; this.strings = strings;
        }
    }

    /**
     * The five languages of the product, in one place. The app, the site data and the documentation all read
     * this list: adding a sixth language is a data change here and in the translation table, not a code change
     * anywhere else. Arabic is the reference language for right-to-left layout.
     */
    public static final List<String> SHIPPED = List.of("ar", "en", "es", "fr", "de", "pt-BR", "zh-CN");

    private static final Map<String, Lang> LANGS = new LinkedHashMap<>();
    private static final List<Consumer<Lang>> listeners = new CopyOnWriteArrayList<>();
    private static String current = "en";
    /** Set when a saved value could not be restored, so the interface can say so instead of resetting silently. */
    private static String fallbackNote;
    public static String fallbackNote() { return fallbackNote; }

    private static Map<String, String> en() {
        Map<String, String> m = new LinkedHashMap<>();
        m.put("app.title", "Ryxo");
        m.put("app.edition", "INFINITY EDITION");
        m.put("nav.main", "MAIN");
        m.put("nav.system", "SYSTEM");
        m.put("nav.info", "INFO");
        m.put("nav.dashboard", "Dashboard");
        m.put("nav.themes", "Theme Engine");
        m.put("nav.skins", "Skins");
        m.put("page.skins.title", "Skin Library");
        m.put("nav.studio", "Visual Studio");
        m.put("nav.iconstudio", "Icon Studio");
        m.put("page.iconstudio.title", "Icon Studio");
        m.put("nav.desktop", "Desktop");
        m.put("nav.widgetstudio", "Widget Studio");
        m.put("nav.monitors", "Screens");
        m.put("page.monitors.title", "Screens");
        m.put("nav.gaming", "Gaming Center");
        m.put("nav.recovery", "Recovery & Backup");
        m.put("page.recovery.title", "Recovery & Backup");
        m.put("nav.modforge", "Mod Forge");
        m.put("nav.components", "Components");
        m.put("page.components.title", "Components");
        m.put("page.modforge.title", "Mod Forge");
        m.put("nav.automation", "Automation");
        m.put("nav.profiles", "Profiles");
        m.put("nav.integration", "Integration Manager");
        m.put("page.integration.title", "Integration Manager");
        m.put("nav.plugins", "Plugins");
        m.put("nav.assistant", "AI Assistant");
        m.put("nav.clipboard", "Clipboard Center");
        m.put("nav.launcher", "Launcher");
        m.put("nav.startx", "Start X");
        m.put("nav.systeminfo", "System Info");
        m.put("nav.settings", "Settings");
        m.put("nav.about", "About");
        m.put("nav.chrome", "Window chrome");
        m.put("nav.files", "Files");
        m.put("page.files.title", "Files");
        m.put("page.chrome.title", "Window chrome");
        m.put("action.changeTheme", "Change theme");
        m.put("action.apply", "Apply");
        m.put("action.edit", "Edit");
        m.put("action.save", "Save");
        m.put("action.send", "Send");
        m.put("action.close", "Close");
        m.put("action.refresh", "Refresh");
        m.put("action.showMore", "Show more");
        m.put("settings.language", "Language");
        m.put("settings.language.hint", "Applies to the whole interface immediately. Arabic switches the layout to right-to-left.");
        m.put("page.dashboard.title", "System dashboard");
        m.put("page.themes.title", "Theme engine");
        m.put("page.themestudio.title", "Theme Studio");
        m.put("nav.themestudio", "Theme Studio");
        m.put("page.studio.title", "Visual studio");
        m.put("page.desktop.title", "Desktop customisation");
        m.put("page.gaming.title", "Gaming Center");
        m.put("page.widgetstudio.title", "Widget Studio");
        m.put("page.automation.title", "Automation and profiles");
        m.put("page.clipboard.title", "Clipboard center");
        m.put("page.launcher.title", "Launcher");
        m.put("page.startx.title", "Start X");
        m.put("page.profiles.title", "Profiles");
        m.put("page.plugins.title", "Plugins");
        m.put("page.assistant.title", "AI assistant");
        m.put("page.system.title", "System information");
        m.put("page.settings.title", "Settings");
        m.put("page.about.title", "About");
        return m;
    }

    private static Map<String, String> ar() {
        Map<String, String> m = new LinkedHashMap<>();
        m.put("app.title", "ريكسو");
        m.put("app.edition", "إصدار إنفينيتي");
        m.put("nav.main", "الرئيسية");
        m.put("nav.components", "المكوّنات");
        m.put("nav.modforge", "مصنع التعديلات");
        m.put("nav.recovery", "الاستعادة والنسخ الاحتياطي");
        m.put("page.components.title", "المكوّنات");
        m.put("page.modforge.title", "مصنع التعديلات");
        m.put("page.recovery.title", "الاستعادة والنسخ الاحتياطي");
        m.put("nav.system", "النظام");
        m.put("nav.info", "معلومات");
        m.put("nav.dashboard", "لوحة النظام");
        m.put("nav.themes", "محرك الثيمات");
        m.put("nav.skins", "السكينات");
        m.put("page.skins.title", "مكتبة الأسطح");
        m.put("nav.studio", "الاستوديو المرئي");
        m.put("nav.iconstudio", "استوديو الأيقونات");
        m.put("page.iconstudio.title", "استوديو الأيقونات");
        m.put("nav.desktop", "سطح المكتب");
        m.put("nav.widgetstudio", "استوديو الودجات");
        m.put("nav.monitors", "الشاشات");
        m.put("page.monitors.title", "الشاشات");
        m.put("nav.gaming", "مركز الألعاب");
        m.put("nav.automation", "الأتمتة");
        m.put("nav.profiles", "الملفات الجاهزة");
        m.put("nav.integration", "مدير التكامل");
        m.put("page.integration.title", "مدير التكامل");
        m.put("nav.plugins", "الإضافات");
        m.put("nav.assistant", "المساعد الذكي");
        m.put("nav.clipboard", "مركز الحافظة");
        m.put("nav.launcher", "المشغّل");
        m.put("nav.startx", "ستارت إكس");
        m.put("nav.systeminfo", "معلومات النظام");
        m.put("nav.settings", "الإعدادات");
        m.put("nav.about", "حول البرنامج");
        m.put("nav.chrome", "إطار النوافذ");
        m.put("nav.files", "ملفات");
        m.put("page.files.title", "ملفات");
        m.put("page.chrome.title", "إطار النوافذ");
        m.put("action.changeTheme", "تغيير الثيم");
        m.put("action.apply", "تطبيق");
        m.put("action.edit", "تعديل");
        m.put("action.save", "حفظ");
        m.put("action.send", "إرسال");
        m.put("action.close", "إغلاق");
        m.put("action.refresh", "تحديث");
        m.put("action.showMore", "عرض المزيد");
        m.put("settings.language", "اللغة");
        m.put("settings.language.hint", "تُطبَّق على الواجهة بالكامل فوراً. العربية تحوّل التخطيط من اليمين إلى اليسار.");
        m.put("page.dashboard.title", "لوحة النظام");
        m.put("page.themes.title", "محرك الثيمات");
        m.put("page.themestudio.title", "استوديو الثيمات");
        m.put("nav.themestudio", "استوديو الثيمات");
        m.put("page.studio.title", "الاستوديو المرئي");
        m.put("page.desktop.title", "تخصيص سطح المكتب");
        m.put("page.gaming.title", "مركز الألعاب");
        m.put("page.widgetstudio.title", "استوديو الودجات");
        m.put("page.automation.title", "الأتمتة والملفات الجاهزة");
        m.put("page.clipboard.title", "مركز الحافظة");
        m.put("page.launcher.title", "المشغّل");
        m.put("page.startx.title", "ستارت إكس");
        m.put("page.plugins.title", "الإضافات");
        m.put("page.assistant.title", "المساعد الذكي");
        m.put("page.system.title", "معلومات النظام");
        m.put("page.settings.title", "الإعدادات");
        m.put("page.about.title", "حول البرنامج");
        m.put("page.profiles.title", "الملفات الجاهزة");
                m.put("Hardware", "العتاد");
        m.put("Live readings from this machine, with the source of every figure. Monitoring only: nothing on this page changes a clock, a voltage or a fan.", "قراءات حيّة من هذا الجهاز، ومصدر كل رقم مذكور. مراقبة فقط: لا شيء في هذه الصفحة يغيّر تردداً أو فولتية أو مروحة.");
        m.put("The monitor is taking its first sample.", "المراقب يأخذ أول قراءة له.");
        m.put("GPU usage", "استخدام الرسوميات");
        m.put("Memory in use", "الذاكرة المستخدمة");
        m.put("GPU temperature", "حرارة كرت الرسوميات");
        m.put("VRAM used", "ذاكرة الرسوميات المستخدمة");
        m.put("VRAM total", "إجمالي ذاكرة الرسوميات");
        m.put("Graphics driver", "تعريف الرسوميات");
        m.put("GPU memory clock", "تردد ذاكرة الرسوميات");
        m.put("GPU fan", "مروحة كرت الرسوميات");
        m.put("Storage read", "قراءة التخزين");
        m.put("Storage write", "كتابة التخزين");
        m.put("Logical processors", "المعالجات المنطقية");
        m.put("Average frame rate", "متوسط معدل الإطارات");
        m.put("1% low", "أدنى 1%");
        m.put("Average frame time", "متوسط زمن الإطار");
        m.put("99th percentile frame time", "زمن الإطار عند المئين 99");
        m.put("Per core", "لكل نواة");
        m.put("Each logical processor as the operating system counts it. A machine that reports one core per package shows what it has.", "كل معالج منطقي كما يعدّه نظام التشغيل. والجهاز الذي يبلّغ عن نواة واحدة يعرض ما لديه.");
        m.put("This machine does not report per-core usage.", "هذا الجهاز لا يبلّغ عن استخدام لكل نواة.");
        m.put("Every metric", "كل القياسات");
        m.put("What was read, where it came from, and why anything missing is missing.", "ما قُرئ، ومن أين جاء، ولماذا كل ناقص ناقص.");
        m.put("Metric", "القياس");
        m.put("Value", "القيمة");
        m.put("Source or reason", "المصدر أو السبب");
        m.put("This session", "هذه الجلسة");
        m.put("Lowest, average and highest of every metric measured since the app started. Absent samples are not counted as zero.", "الأدنى والمتوسط والأعلى لكل قياس منذ بدء التطبيق. والقراءات الغائبة لا تُحسب صفراً.");
        m.put("Low", "الأدنى");
        m.put("Average", "المتوسط");
        m.put("High", "الأعلى");
        m.put("Nothing measured yet.", "لم يُقس شيء بعد.");
        m.put("Alerts", "التنبيهات");
        m.put("An alert is raised once when a metric stays past its threshold, then stays quiet for its cooldown. A sensor that stops answering never raises one.", "يُطلق التنبيه مرة واحدة حين يبقى القياس متجاوزاً حدّه، ثم يصمت مدة التهدئة. والمستشعر الذي يتوقف عن الإجابة لا يُطلق تنبيهاً.");
        m.put("No alerts are set.", "لا توجد تنبيهات مضبوطة.");
        m.put("When", "عندما");
        m.put("above", "أعلى من");
        m.put("below", "أقل من");
        m.put("That threshold is not a number", "هذا الحد ليس رقماً");
        m.put("Write the figure the alert compares against, for example 85.", "اكتب الرقم الذي يقارن به التنبيه، مثل 85.");
        m.put("Per-game overlay profiles", "إعدادات التراكب لكل لعبة");
        m.put("What the overlay shows, where it sits and how big it is, for one game at a time. A profile matches a game by its executable name.", "ما يعرضه التراكب وأين يقف وحجمه، للعبة واحدة في المرة. ويُطابَق الإعداد باسم ملف اللعبة التنفيذي.");
        m.put("metrics", "قياساً");
        m.put("opaque", "عتامة");
        m.put("opacity", "العتامة");
        m.put("No game has its own profile yet. The overlay uses the global settings.", "لا لعبة لها إعداد خاص بعد. يستخدم التراكب الإعدادات العامة.");
        m.put("game executable, for example eldenring.exe", "ملف اللعبة التنفيذي، مثل eldenring.exe");
        m.put("Create profile", "إنشاء إعداد");
        m.put("Name the game", "سمِّ اللعبة");
        m.put("Write the executable name the game runs as, for example eldenring.exe.", "اكتب اسم الملف التنفيذي الذي تعمل به اللعبة، مثل eldenring.exe.");
        m.put("What monitoring costs", "ما تكلفه المراقبة");
        m.put("Measured, not estimated: the sampler's own time per sample, the app's processor use and the memory it holds.", "مقيس لا مقدّر: زمن أخذ القراءة نفسه، واستخدام التطبيق للمعالج، والذاكرة التي يشغلها.");
        m.put("not reported by this runtime", "لا يبلّغ عنها هذا التشغيل");
        m.put("{0} measured, {1} not supported on this machine, {2} not available right now.", "{0} مقيس، و{1} غير مدعوم على هذا الجهاز، و{2} غير متاح الآن.");
        m.put("Sampling every {0} ms costs about {1} ms of one core, which is {2} of the time between samples. The app is using {3} of the processor and {4} MB of memory. {5} of {6} sensor sources are answering.", "أخذ قراءة كل {0} مللي ثانية يكلّف نحو {1} مللي ثانية من نواة واحدة، أي {2} من الزمن بين القراءتين. والتطبيق يستخدم {3} من المعالج و{4} ميجابايت من الذاكرة. و{5} من {6} من مصادر المستشعرات تُجيب.");
        m.put("NOT SUPPORTED", "غير مدعوم");
        m.put("UNAVAILABLE", "غير متاح");
        m.put("measured", "مقيس");
        return m;
    }

    private static Map<String, String> fr() {
        Map<String, String> m = new LinkedHashMap<>();
        m.put("app.title", "Ryxo");
        m.put("app.edition", "ÉDITION INFINITY");
        m.put("nav.main", "PRINCIPAL");
        m.put("nav.system", "SYSTÈME");
        m.put("nav.info", "INFOS");
        m.put("nav.dashboard", "Tableau de bord");
        m.put("nav.themes", "Moteur de thèmes");
        m.put("nav.skins", "Skins");
        m.put("page.skins.title", "Bibliothèque de skins");
        m.put("nav.studio", "Studio visuel");
        m.put("nav.iconstudio", "Studio d'icônes");
        m.put("page.iconstudio.title", "Studio d'icônes");
        m.put("nav.desktop", "Bureau");
        m.put("nav.widgetstudio", "Studio de widgets");
        m.put("nav.monitors", "Écrans");
        m.put("nav.recovery", "Récupération et sauvegarde");
        m.put("page.recovery.title", "Récupération et sauvegarde");
        m.put("nav.modforge", "Forge de modules");
        m.put("page.modforge.title", "Forge de modules");
        m.put("nav.components", "Composants");
        m.put("page.components.title", "Composants");
        m.put("page.monitors.title", "Écrans");
        m.put("nav.gaming", "Mode jeu");
        m.put("nav.automation", "Automatisation");
        m.put("nav.plugins", "Extensions");
        m.put("nav.assistant", "Assistant IA");
        m.put("nav.systeminfo", "Infos système");
        m.put("nav.settings", "Réglages");
        m.put("nav.about", "À propos");
        m.put("nav.chrome", "Habillage des fenêtres");
        m.put("nav.files", "Fichiers");
        m.put("page.files.title", "Fichiers");
        m.put("page.chrome.title", "Habillage des fenêtres");
        m.put("action.changeTheme", "Changer de thème");
        m.put("action.apply", "Appliquer");
        m.put("action.edit", "Modifier");
        m.put("action.save", "Enregistrer");
        m.put("action.send", "Envoyer");
        m.put("action.close", "Fermer");
        m.put("action.refresh", "Actualiser");
        m.put("action.showMore", "Afficher plus");
        m.put("settings.language", "Langue");
        m.put("settings.language.hint", "S'applique immédiatement à toute l'interface. L'arabe passe la mise en page en droite à gauche.");
        m.put("page.dashboard.title", "Tableau de bord système");
        m.put("page.themes.title", "Moteur de thèmes");
        m.put("page.themestudio.title", "Studio de thèmes");
        m.put("nav.themestudio", "Studio de thèmes");
        m.put("page.studio.title", "Studio visuel");
        m.put("page.desktop.title", "Personnalisation du bureau");
        m.put("page.gaming.title", "Mode jeu");
        m.put("page.widgetstudio.title", "Studio de widgets");
        m.put("page.automation.title", "Automatisation et profils");
        m.put("page.plugins.title", "Extensions");
        m.put("page.assistant.title", "Assistant IA");
        m.put("page.system.title", "Informations système");
        m.put("page.settings.title", "Réglages");
        m.put("page.about.title", "À propos");
        m.put("page.profiles.title", "Profils");
        m.put("nav.profiles", "Profils");
        m.put("nav.integration", "Gestionnaire d'intégration");
        m.put("page.integration.title", "Gestionnaire d'intégration");
        m.put("nav.clipboard", "Presse-papiers");
        m.put("nav.launcher", "Lanceur");
        m.put("nav.startx", "Start X");
        m.put("page.clipboard.title", "Historique du presse-papiers");
        m.put("page.launcher.title", "Lanceur");
        m.put("page.startx.title", "Start X");
        return m;
    }

    private static Map<String, String> de() {
        Map<String, String> m = new LinkedHashMap<>();
        m.put("app.title", "Ryxo");
        m.put("app.edition", "INFINITY-AUSGABE");
        m.put("nav.main", "HAUPT");
        m.put("nav.system", "SYSTEM");
        m.put("nav.info", "INFO");
        m.put("nav.dashboard", "Übersicht");
        m.put("nav.themes", "Design-Engine");
        m.put("nav.skins", "Skins");
        m.put("page.skins.title", "Skin-Bibliothek");
        m.put("nav.studio", "Visuelles Studio");
        m.put("nav.iconstudio", "Icon-Studio");
        m.put("page.iconstudio.title", "Icon-Studio");
        m.put("nav.desktop", "Schreibtisch");
        m.put("nav.widgetstudio", "Widget-Studio");
        m.put("nav.monitors", "Bildschirme");
        m.put("nav.recovery", "Wiederherstellung und Backup");
        m.put("page.recovery.title", "Wiederherstellung und Backup");
        m.put("nav.modforge", "Mod Forge");
        m.put("page.modforge.title", "Mod Forge");
        m.put("nav.components", "Komponenten");
        m.put("page.components.title", "Komponenten");
        m.put("page.monitors.title", "Bildschirme");
        m.put("nav.gaming", "Spielmodus");
        m.put("nav.automation", "Automatisierung");
        m.put("nav.plugins", "Erweiterungen");
        m.put("nav.assistant", "KI-Assistent");
        m.put("nav.systeminfo", "Systeminfo");
        m.put("nav.settings", "Einstellungen");
        m.put("nav.about", "Über");
        m.put("nav.chrome", "Fensterrahmen");
        m.put("nav.files", "Dateien");
        m.put("page.files.title", "Dateien");
        m.put("page.chrome.title", "Fensterrahmen");
        m.put("action.changeTheme", "Design wechseln");
        m.put("action.apply", "Anwenden");
        m.put("action.edit", "Bearbeiten");
        m.put("action.save", "Speichern");
        m.put("action.send", "Senden");
        m.put("action.close", "Schließen");
        m.put("action.refresh", "Aktualisieren");
        m.put("action.showMore", "Mehr anzeigen");
        m.put("settings.language", "Sprache");
        m.put("settings.language.hint", "Gilt sofort für die gesamte Oberfläche. Arabisch stellt das Layout auf rechts nach links um.");
        m.put("page.dashboard.title", "Systemübersicht");
        m.put("page.themes.title", "Design-Engine");
        m.put("page.themestudio.title", "Theme-Studio");
        m.put("nav.themestudio", "Theme-Studio");
        m.put("page.studio.title", "Visuelles Studio");
        m.put("page.desktop.title", "Schreibtisch anpassen");
        m.put("page.gaming.title", "Spielmodus");
        m.put("page.widgetstudio.title", "Widget-Studio");
        m.put("page.automation.title", "Automatisierung und Profile");
        m.put("page.plugins.title", "Erweiterungen");
        m.put("page.assistant.title", "KI-Assistent");
        m.put("page.system.title", "Systeminformationen");
        m.put("page.settings.title", "Einstellungen");
        m.put("page.about.title", "Über das Programm");
        m.put("page.profiles.title", "Profile");
        m.put("nav.profiles", "Profile");
        m.put("nav.integration", "Integrationsmanager");
        m.put("page.integration.title", "Integrationsmanager");
        m.put("nav.clipboard", "Zwischenablage");
        m.put("nav.launcher", "Starter");
        m.put("nav.startx", "Start X");
        m.put("page.clipboard.title", "Zwischenablage-Verlauf");
        m.put("page.launcher.title", "Starter");
        m.put("page.startx.title", "Start X");
        return m;
    }

    private static Map<String, String> es() {
        Map<String, String> m = new LinkedHashMap<>();
        m.put("app.title", "Ryxo");
        m.put("app.edition", "EDICIÓN INFINITY");
        m.put("nav.main", "PRINCIPAL");
        m.put("nav.system", "SISTEMA");
        m.put("nav.info", "INFO");
        m.put("nav.dashboard", "Panel del sistema");
        m.put("nav.themes", "Motor de temas");
        m.put("nav.skins", "Skins");
        m.put("page.skins.title", "Biblioteca de skins");
        m.put("nav.studio", "Estudio visual");
        m.put("nav.iconstudio", "Estudio de iconos");
        m.put("page.iconstudio.title", "Estudio de iconos");
        m.put("nav.desktop", "Escritorio");
        m.put("nav.widgetstudio", "Estudio de widgets");
        m.put("nav.monitors", "Pantallas");
        m.put("nav.recovery", "Recuperación y copia de seguridad");
        m.put("page.recovery.title", "Recuperación y copia de seguridad");
        m.put("nav.modforge", "Forja de mods");
        m.put("page.modforge.title", "Forja de mods");
        m.put("nav.components", "Componentes");
        m.put("page.components.title", "Componentes");
        m.put("page.monitors.title", "Pantallas");
        m.put("nav.gaming", "Modo juego");
        m.put("nav.automation", "Automatización");
        m.put("nav.plugins", "Extensiones");
        m.put("nav.assistant", "Asistente IA");
        m.put("nav.systeminfo", "Info del sistema");
        m.put("nav.settings", "Ajustes");
        m.put("nav.about", "Acerca de");
        m.put("nav.chrome", "Marco de ventanas");
        m.put("nav.files", "Archivos");
        m.put("page.files.title", "Archivos");
        m.put("page.chrome.title", "Marco de ventanas");
        m.put("action.changeTheme", "Cambiar tema");
        m.put("action.apply", "Aplicar");
        m.put("action.edit", "Editar");
        m.put("action.save", "Guardar");
        m.put("action.send", "Enviar");
        m.put("action.close", "Cerrar");
        m.put("action.refresh", "Actualizar");
        m.put("action.showMore", "Mostrar más");
        m.put("settings.language", "Idioma");
        m.put("settings.language.hint", "Se aplica al instante a toda la interfaz. El árabe cambia el diseño a derecha a izquierda.");
        m.put("page.dashboard.title", "Panel del sistema");
        m.put("page.themes.title", "Motor de temas");
        m.put("page.themestudio.title", "Estudio de temas");
        m.put("nav.themestudio", "Estudio de temas");
        m.put("page.studio.title", "Estudio visual");
        m.put("page.desktop.title", "Personalización del escritorio");
        m.put("page.gaming.title", "Modo juego");
        m.put("page.widgetstudio.title", "Estudio de widgets");
        m.put("page.automation.title", "Automatización y perfiles");
        m.put("page.plugins.title", "Extensiones");
        m.put("page.assistant.title", "Asistente IA");
        m.put("page.system.title", "Información del sistema");
        m.put("page.settings.title", "Ajustes");
        m.put("page.about.title", "Acerca del programa");
        m.put("page.profiles.title", "Perfiles");
        m.put("nav.profiles", "Perfiles");
        m.put("nav.integration", "Gestor de integración");
        m.put("page.integration.title", "Gestor de integración");
        m.put("nav.clipboard", "Portapapeles");
        m.put("nav.launcher", "Lanzador");
        m.put("nav.startx", "Start X");
        m.put("page.clipboard.title", "Historial del portapapeles");
        m.put("page.launcher.title", "Lanzador");
        m.put("page.startx.title", "Start X");
        return m;
    }




    private static Map<String, String> pt() {
        Map<String, String> m = new LinkedHashMap<>();
        m.put("app.title", "Ryxo");
        m.put("app.edition", "EDIÇÃO INFINITY");
        m.put("nav.main", "PRINCIPAL");
        m.put("nav.system", "SISTEMA");
        m.put("nav.info", "INFORMAÇÕES");
        m.put("nav.dashboard", "Painel");
        m.put("nav.themes", "Motor de temas");
        m.put("nav.skins", "Skins");
        m.put("page.skins.title", "Biblioteca de skins");
        m.put("nav.studio", "Estúdio visual");
        m.put("nav.iconstudio", "Estúdio de ícones");
        m.put("page.iconstudio.title", "Estúdio de ícones");
        m.put("nav.desktop", "Área de trabalho");
        m.put("nav.widgetstudio", "Estúdio de widgets");
        m.put("nav.monitors", "Telas");
        m.put("nav.recovery", "Recuperação e Backup");
        m.put("page.recovery.title", "Recuperação e Backup");
        m.put("nav.modforge", "Forja de mods");
        m.put("page.modforge.title", "Forja de mods");
        m.put("nav.components", "Componentes");
        m.put("page.components.title", "Componentes");
        m.put("nav.themestudio", "Estúdio de temas");
        m.put("page.themestudio.title", "Estúdio de temas");
        m.put("page.monitors.title", "Telas");
        m.put("nav.gaming", "Modo jogo");
        m.put("nav.automation", "Automação");
        m.put("nav.profiles", "Perfis");
        m.put("nav.integration", "Gerenciador de integração");
        m.put("page.integration.title", "Gerenciador de integração");
        m.put("nav.plugins", "Complementos");
        m.put("nav.assistant", "Assistente de IA");
        m.put("nav.clipboard", "Central de transferência");
        m.put("nav.launcher", "Lançador");
        m.put("nav.startx", "Start X");
        m.put("nav.systeminfo", "Informações do sistema");
        m.put("nav.settings", "Configurações");
        m.put("nav.about", "Sobre");
        m.put("nav.chrome", "Moldura das janelas");
        m.put("nav.files", "Arquivos");
        m.put("page.files.title", "Arquivos");
        m.put("page.chrome.title", "Moldura das janelas");
        m.put("action.changeTheme", "Trocar tema");
        m.put("action.apply", "Aplicar");
        m.put("action.edit", "Editar");
        m.put("action.save", "Salvar");
        m.put("action.send", "Enviar");
        m.put("action.close", "Fechar");
        m.put("action.refresh", "Atualizar");
        m.put("action.showMore", "Mostrar mais");
        m.put("settings.language", "Idioma");
        m.put("settings.language.hint", "Aplica-se à interface inteira na hora. O árabe muda o layout para a direita para a esquerda.");
        m.put("page.dashboard.title", "Painel do sistema");
        m.put("page.themes.title", "Motor de temas");
        m.put("page.studio.title", "Estúdio visual");
        m.put("page.desktop.title", "Personalização da área de trabalho");
        m.put("page.gaming.title", "Modo jogo");
        m.put("page.widgetstudio.title", "Estúdio de widgets");
        m.put("page.automation.title", "Automação e perfis");
        m.put("page.clipboard.title", "Central de transferência");
        m.put("page.launcher.title", "Lançador");
        m.put("page.startx.title", "Start X");
        m.put("page.profiles.title", "Perfis");
        m.put("page.plugins.title", "Complementos");
        m.put("page.assistant.title", "Assistente de IA");
        m.put("page.system.title", "Informações do sistema");
        m.put("page.settings.title", "Configurações");
        m.put("page.about.title", "Sobre");
        return m;
    }

    private static Map<String, String> zh() {
        Map<String, String> m = new LinkedHashMap<>();
        m.put("nav.main", "主要");
        m.put("nav.system", "系统");
        m.put("nav.info", "信息");
        m.put("nav.dashboard", "仪表板");
        m.put("nav.themes", "主题引擎");
        m.put("nav.skins", "皮肤");
        m.put("page.skins.title", "皮肤库");
        m.put("nav.studio", "视觉工作室");
        m.put("nav.iconstudio", "图标工作室");
        m.put("page.iconstudio.title", "图标工作室");
        m.put("nav.desktop", "桌面");
        m.put("nav.widgetstudio", "小部件工作室");
        m.put("nav.monitors", "屏幕");
        m.put("page.monitors.title", "屏幕");
        m.put("nav.recovery", "恢复与备份");
        m.put("page.recovery.title", "恢复与备份");
        m.put("nav.modforge", "改装锻造");
        m.put("page.modforge.title", "改装锻造");
        m.put("nav.components", "组件");
        m.put("page.components.title", "组件");
        m.put("nav.themestudio", "主题工作室");
        m.put("page.themestudio.title", "主题工作室");
        m.put("nav.gaming", "游戏模式");
        m.put("nav.automation", "自动化");
        m.put("nav.clipboard", "剪贴板");
        m.put("nav.launcher", "启动器");
        m.put("nav.startx", "Start X");
        m.put("nav.profiles", "配置文件");
        m.put("nav.integration", "集成管理器");
        m.put("page.integration.title", "集成管理器");
        m.put("nav.plugins", "插件");
        m.put("nav.assistant", "AI 助手");
        m.put("nav.systeminfo", "系统信息");
        m.put("nav.settings", "设置");
        m.put("nav.about", "关于");
        m.put("nav.chrome", "窗口边框");
        m.put("nav.files", "文件");
        m.put("page.files.title", "文件");
        m.put("page.chrome.title", "窗口边框");
        m.put("action.apply", "应用");
        m.put("action.edit", "编辑");
        m.put("action.save", "保存");
        m.put("action.send", "发送");
        m.put("action.close", "关闭");
        m.put("action.refresh", "刷新");
        m.put("action.showMore", "显示更多");
        m.put("action.changeTheme", "更换主题");
        m.put("app.edition", "无限版");
        m.put("page.dashboard.title", "系统仪表板");
        m.put("page.themes.title", "主题引擎");
        m.put("page.studio.title", "视觉工作室");
        m.put("page.desktop.title", "桌面自定义");
        m.put("page.gaming.title", "游戏模式");
        m.put("page.widgetstudio.title", "小部件工作室");
        m.put("page.automation.title", "自动化与配置文件");
        m.put("page.profiles.title", "配置文件");
        m.put("page.plugins.title", "插件");
        m.put("page.assistant.title", "AI 助手");
        m.put("page.clipboard.title", "剪贴板中心");
        m.put("page.launcher.title", "启动器");
        m.put("page.startx.title", "Start X");
        m.put("page.system.title", "系统信息");
        m.put("page.settings.title", "设置");
        m.put("page.about.title", "关于");
        m.put("settings.language", "语言");
        m.put("page.profiles.title", "配置文件");
        m.put("app.title", "瑞克索");
        m.put("settings.language.hint", "立即应用到整个界面。阿拉伯语会把布局切换为从右到左。");
        return m;
    }

    static {
        LANGS.put("en", new Lang("en", "English", false, en()));
        LANGS.put("ar", new Lang("ar", "العربية", true, ar()));
        LANGS.put("fr", new Lang("fr", "Français", false, fr()));
        LANGS.put("de", new Lang("de", "Deutsch", false, de()));
        LANGS.put("es", new Lang("es", "Español", false, es()));
        LANGS.put("pt-BR", new Lang("pt-BR", "Português (Brasil)", false, pt()));
        LANGS.put("zh-CN", new Lang("zh-CN", "简体中文", false, zh()));
    }

    private I18n() { }

    /** Every registered language, in the order the product ships them. */
    public static List<Lang> languages() {
        List<Lang> out = new java.util.ArrayList<>();
        for (String code : SHIPPED) {
            Lang l = LANGS.get(code);
            if (l != null) out.add(l);
        }
        return out;
    }

    /**
     * A language ships complete or it does not ship. The picker offers only these, so a half-translated
     * language is never selectable in a released build.
     */
    public static List<Lang> shippable() {
        List<Lang> out = new java.util.ArrayList<>();
        for (Lang l : languages()) {
            if (l.code.equals("en") || (complete(l) && T.tableSize(l.code) >= T.REQUIRED_CONTENT_KEYS)) out.add(l);
        }
        return out;
    }

    private static boolean complete(Lang l) {
        for (String k : LANGS.get("en").strings.keySet()) {
            String v = l.strings.get(k);
            if (v == null || v.isBlank()) return false;
        }
        return true;
    }

    public static Lang active() { return LANGS.getOrDefault(current, LANGS.get("en")); }

    public static String code() { return active().code; }

    public static boolean rtl() { return active().rtl; }

    public static void set(String code) {
        if (!LANGS.containsKey(code)) {
            Log.warn("saved language '" + code + "' is not available in this build; using English");
            fallbackNote = T.fmt("The saved language ({0}) is not in this build, so English is in use.", code);
            code = "en";
        } else if (!code.equals(current)) {
            fallbackNote = null;
        }
        current = code;
        Log.info("language set to " + code);
        for (Consumer<Lang> l : listeners) {
            try { l.accept(active()); } catch (Exception e) { Log.error("language listener failed", e); }
        }
    }

    public static void onChange(Consumer<Lang> listener) { listeners.add(listener); }

    /** Translate: active language, then English, then the key itself. */
    public static String tr(String key) {
        Lang lang = active();
        String v = lang.strings.get(key);
        if (v != null) return v;
        v = LANGS.get("en").strings.get(key);
        return v != null ? v : key;
    }

    /** How many keys the active language actually covers, for the Settings page to state honestly. */
    public static String coverage() {
        int total = LANGS.get("en").strings.size();
        int done = 0;
        for (String k : LANGS.get("en").strings.keySet()) {
            String v = active().strings.get(k);
            if (v != null && !v.isBlank()) done++;
        }
        int table = T.size();
        if (!missing().isEmpty()) {
            Log.warn("missing translations in " + current + ": " + missing());
        }
        // one translatable sentence, not a number salad: counts and language name are arguments
        return T.fmt("{0}/{1} interface keys and {2} content strings in {3}, {4} missing",
                done, total, table, active().name, missing().size());
    }

    /**
     * Keys the active language cannot answer, in the order they were asked for. A language ships complete or
     * it does not ship, so this list is a defect report rather than something the interface relies on.
     */
    private static final java.util.LinkedHashSet<String> missingKeys = new java.util.LinkedHashSet<>();

    public static List<String> missing() { return new java.util.ArrayList<>(missingKeys); }

    public static void noteMissing(String key) {
        if (!"en".equals(current)) missingKeys.add(key);
    }
}
