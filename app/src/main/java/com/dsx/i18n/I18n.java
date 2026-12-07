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

    private static final Map<String, Lang> LANGS = new LinkedHashMap<>();
    private static final List<Consumer<Lang>> listeners = new CopyOnWriteArrayList<>();
    private static String current = "en";

    private static Map<String, String> en() {
        Map<String, String> m = new LinkedHashMap<>();
        m.put("app.title", "DESKTOP STUDIO X");
        m.put("app.edition", "INFINITY EDITION");
        m.put("nav.main", "MAIN");
        m.put("nav.system", "SYSTEM");
        m.put("nav.info", "INFO");
        m.put("nav.dashboard", "Dashboard");
        m.put("nav.themes", "Theme Engine");
        m.put("nav.studio", "Visual Studio");
        m.put("nav.desktop", "Desktop");
        m.put("nav.gaming", "Gaming Mode");
        m.put("nav.automation", "Automation");
        m.put("nav.plugins", "Plugins");
        m.put("nav.assistant", "AI Assistant");
        m.put("nav.systeminfo", "System Info");
        m.put("nav.settings", "Settings");
        m.put("nav.about", "About");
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
        m.put("page.studio.title", "Visual studio");
        m.put("page.desktop.title", "Desktop customisation");
        m.put("page.gaming.title", "Gaming mode");
        m.put("page.automation.title", "Automation and profiles");
        m.put("page.plugins.title", "Plugins");
        m.put("page.assistant.title", "AI assistant");
        m.put("page.system.title", "System information");
        m.put("page.settings.title", "Settings");
        m.put("page.about.title", "About");
        return m;
    }

    private static Map<String, String> ar() {
        Map<String, String> m = new LinkedHashMap<>();
        m.put("app.title", "ديسكتوب ستوديو إكس");
        m.put("app.edition", "إصدار إنفينيتي");
        m.put("nav.main", "الرئيسية");
        m.put("nav.system", "النظام");
        m.put("nav.info", "معلومات");
        m.put("nav.dashboard", "لوحة النظام");
        m.put("nav.themes", "محرك الثيمات");
        m.put("nav.studio", "الاستوديو المرئي");
        m.put("nav.desktop", "سطح المكتب");
        m.put("nav.gaming", "وضع الألعاب");
        m.put("nav.automation", "الأتمتة");
        m.put("nav.plugins", "الإضافات");
        m.put("nav.assistant", "المساعد الذكي");
        m.put("nav.systeminfo", "معلومات النظام");
        m.put("nav.settings", "الإعدادات");
        m.put("nav.about", "حول البرنامج");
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
        m.put("page.studio.title", "الاستوديو المرئي");
        m.put("page.desktop.title", "تخصيص سطح المكتب");
        m.put("page.gaming.title", "وضع الألعاب");
        m.put("page.automation.title", "الأتمتة والملفات الجاهزة");
        m.put("page.plugins.title", "الإضافات");
        m.put("page.assistant.title", "المساعد الذكي");
        m.put("page.system.title", "معلومات النظام");
        m.put("page.settings.title", "الإعدادات");
        m.put("page.about.title", "حول البرنامج");
        return m;
    }

    private static Map<String, String> fr() {
        Map<String, String> m = new LinkedHashMap<>();
        m.put("app.title", "DESKTOP STUDIO X");
        m.put("app.edition", "ÉDITION INFINITY");
        m.put("nav.main", "PRINCIPAL");
        m.put("nav.system", "SYSTÈME");
        m.put("nav.info", "INFOS");
        m.put("nav.dashboard", "Tableau de bord");
        m.put("nav.themes", "Moteur de thèmes");
        m.put("nav.studio", "Studio visuel");
        m.put("nav.desktop", "Bureau");
        m.put("nav.gaming", "Mode jeu");
        m.put("nav.automation", "Automatisation");
        m.put("nav.plugins", "Extensions");
        m.put("nav.assistant", "Assistant IA");
        m.put("nav.systeminfo", "Infos système");
        m.put("nav.settings", "Réglages");
        m.put("nav.about", "À propos");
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
        m.put("page.studio.title", "Studio visuel");
        m.put("page.desktop.title", "Personnalisation du bureau");
        m.put("page.gaming.title", "Mode jeu");
        m.put("page.automation.title", "Automatisation et profils");
        m.put("page.plugins.title", "Extensions");
        m.put("page.assistant.title", "Assistant IA");
        m.put("page.system.title", "Informations système");
        m.put("page.settings.title", "Réglages");
        m.put("page.about.title", "À propos");
        return m;
    }

    private static Map<String, String> de() {
        Map<String, String> m = new LinkedHashMap<>();
        m.put("app.title", "DESKTOP STUDIO X");
        m.put("app.edition", "INFINITY-AUSGABE");
        m.put("nav.main", "HAUPT");
        m.put("nav.system", "SYSTEM");
        m.put("nav.info", "INFO");
        m.put("nav.dashboard", "Übersicht");
        m.put("nav.themes", "Design-Engine");
        m.put("nav.studio", "Visuelles Studio");
        m.put("nav.desktop", "Schreibtisch");
        m.put("nav.gaming", "Spielmodus");
        m.put("nav.automation", "Automatisierung");
        m.put("nav.plugins", "Erweiterungen");
        m.put("nav.assistant", "KI-Assistent");
        m.put("nav.systeminfo", "Systeminfo");
        m.put("nav.settings", "Einstellungen");
        m.put("nav.about", "Über");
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
        m.put("page.studio.title", "Visuelles Studio");
        m.put("page.desktop.title", "Schreibtisch anpassen");
        m.put("page.gaming.title", "Spielmodus");
        m.put("page.automation.title", "Automatisierung und Profile");
        m.put("page.plugins.title", "Erweiterungen");
        m.put("page.assistant.title", "KI-Assistent");
        m.put("page.system.title", "Systeminformationen");
        m.put("page.settings.title", "Einstellungen");
        m.put("page.about.title", "Über das Programm");
        return m;
    }

    private static Map<String, String> es() {
        Map<String, String> m = new LinkedHashMap<>();
        m.put("app.title", "DESKTOP STUDIO X");
        m.put("app.edition", "EDICIÓN INFINITY");
        m.put("nav.main", "PRINCIPAL");
        m.put("nav.system", "SISTEMA");
        m.put("nav.info", "INFO");
        m.put("nav.dashboard", "Panel del sistema");
        m.put("nav.themes", "Motor de temas");
        m.put("nav.studio", "Estudio visual");
        m.put("nav.desktop", "Escritorio");
        m.put("nav.gaming", "Modo juego");
        m.put("nav.automation", "Automatización");
        m.put("nav.plugins", "Extensiones");
        m.put("nav.assistant", "Asistente IA");
        m.put("nav.systeminfo", "Info del sistema");
        m.put("nav.settings", "Ajustes");
        m.put("nav.about", "Acerca de");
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
        m.put("page.studio.title", "Estudio visual");
        m.put("page.desktop.title", "Personalización del escritorio");
        m.put("page.gaming.title", "Modo juego");
        m.put("page.automation.title", "Automatización y perfiles");
        m.put("page.plugins.title", "Extensiones");
        m.put("page.assistant.title", "Asistente IA");
        m.put("page.system.title", "Información del sistema");
        m.put("page.settings.title", "Ajustes");
        m.put("page.about.title", "Acerca del programa");
        return m;
    }

    private static Map<String, String> tr() {
        Map<String, String> m = new LinkedHashMap<>();
        m.put("app.title", "DESKTOP STUDIO X");
        m.put("app.edition", "INFINITY SÜRÜMÜ");
        m.put("nav.main", "ANA");
        m.put("nav.system", "SİSTEM");
        m.put("nav.info", "BİLGİ");
        m.put("nav.dashboard", "Sistem panosu");
        m.put("nav.themes", "Tema motoru");
        m.put("nav.studio", "Görsel stüdyo");
        m.put("nav.desktop", "Masaüstü");
        m.put("nav.gaming", "Oyun modu");
        m.put("nav.automation", "Otomasyon");
        m.put("nav.plugins", "Eklentiler");
        m.put("nav.assistant", "Yapay zekâ asistanı");
        m.put("nav.systeminfo", "Sistem bilgisi");
        m.put("nav.settings", "Ayarlar");
        m.put("nav.about", "Hakkında");
        m.put("action.changeTheme", "Tema değiştir");
        m.put("action.apply", "Uygula");
        m.put("action.edit", "Düzenle");
        m.put("action.save", "Kaydet");
        m.put("action.send", "Gönder");
        m.put("action.close", "Kapat");
        m.put("action.refresh", "Yenile");
        m.put("action.showMore", "Daha fazla göster");
        m.put("settings.language", "Dil");
        m.put("settings.language.hint", "Tüm arayüze hemen uygulanır. Arapça düzeni sağdan sola çevirir.");
        m.put("page.dashboard.title", "Sistem panosu");
        m.put("page.themes.title", "Tema motoru");
        m.put("page.studio.title", "Görsel stüdyo");
        m.put("page.desktop.title", "Masaüstü kişiselleştirme");
        m.put("page.gaming.title", "Oyun modu");
        m.put("page.automation.title", "Otomasyon ve profiller");
        m.put("page.plugins.title", "Eklentiler");
        m.put("page.assistant.title", "Yapay zekâ asistanı");
        m.put("page.system.title", "Sistem bilgileri");
        m.put("page.settings.title", "Ayarlar");
        m.put("page.about.title", "Program hakkında");
        return m;
    }

    private static Map<String, String> ru() {
        Map<String, String> m = new LinkedHashMap<>();
        m.put("app.title", "DESKTOP STUDIO X");
        m.put("app.edition", "ИЗДАНИЕ INFINITY");
        m.put("nav.main", "ГЛАВНОЕ");
        m.put("nav.system", "СИСТЕМА");
        m.put("nav.info", "СПРАВКА");
        m.put("nav.dashboard", "Панель системы");
        m.put("nav.themes", "Движок тем");
        m.put("nav.studio", "Визуальная студия");
        m.put("nav.desktop", "Рабочий стол");
        m.put("nav.gaming", "Игровой режим");
        m.put("nav.automation", "Автоматизация");
        m.put("nav.plugins", "Плагины");
        m.put("nav.assistant", "ИИ-помощник");
        m.put("nav.systeminfo", "О системе");
        m.put("nav.settings", "Настройки");
        m.put("nav.about", "О программе");
        m.put("action.changeTheme", "Сменить тему");
        m.put("action.apply", "Применить");
        m.put("action.edit", "Изменить");
        m.put("action.save", "Сохранить");
        m.put("action.send", "Отправить");
        m.put("action.close", "Закрыть");
        m.put("action.refresh", "Обновить");
        m.put("action.showMore", "Показать ещё");
        m.put("settings.language", "Язык");
        m.put("settings.language.hint", "Применяется ко всему интерфейсу сразу. Арабский переключает раскладку справа налево.");
        m.put("page.dashboard.title", "Панель системы");
        m.put("page.themes.title", "Движок тем");
        m.put("page.studio.title", "Визуальная студия");
        m.put("page.desktop.title", "Настройка рабочего стола");
        m.put("page.gaming.title", "Игровой режим");
        m.put("page.automation.title", "Автоматизация и профили");
        m.put("page.plugins.title", "Плагины");
        m.put("page.assistant.title", "ИИ-помощник");
        m.put("page.system.title", "Сведения о системе");
        m.put("page.settings.title", "Настройки");
        m.put("page.about.title", "О программе");
        return m;
    }

    private static Map<String, String> zh() {
        Map<String, String> m = new LinkedHashMap<>();
        m.put("app.title", "DESKTOP STUDIO X");
        m.put("app.edition", "无限版");
        m.put("nav.main", "主要");
        m.put("nav.system", "系统");
        m.put("nav.info", "信息");
        m.put("nav.dashboard", "系统面板");
        m.put("nav.themes", "主题引擎");
        m.put("nav.studio", "可视化工作室");
        m.put("nav.desktop", "桌面");
        m.put("nav.gaming", "游戏模式");
        m.put("nav.automation", "自动化");
        m.put("nav.plugins", "插件");
        m.put("nav.assistant", "智能助手");
        m.put("nav.systeminfo", "系统信息");
        m.put("nav.settings", "设置");
        m.put("nav.about", "关于");
        m.put("action.changeTheme", "切换主题");
        m.put("action.apply", "应用");
        m.put("action.edit", "编辑");
        m.put("action.save", "保存");
        m.put("action.send", "发送");
        m.put("action.close", "关闭");
        m.put("action.refresh", "刷新");
        m.put("action.showMore", "显示更多");
        m.put("settings.language", "语言");
        m.put("settings.language.hint", "立即应用到整个界面。阿拉伯语会将布局改为从右到左。");
        m.put("page.dashboard.title", "系统面板");
        m.put("page.themes.title", "主题引擎");
        m.put("page.studio.title", "可视化工作室");
        m.put("page.desktop.title", "桌面自定义");
        m.put("page.gaming.title", "游戏模式");
        m.put("page.automation.title", "自动化与配置文件");
        m.put("page.plugins.title", "插件");
        m.put("page.assistant.title", "智能助手");
        m.put("page.system.title", "系统信息");
        m.put("page.settings.title", "设置");
        m.put("page.about.title", "关于本程序");
        return m;
    }

    static {
        LANGS.put("en", new Lang("en", "English", false, en()));
        LANGS.put("ar", new Lang("ar", "العربية", true, ar()));
        LANGS.put("fr", new Lang("fr", "Français", false, fr()));
        LANGS.put("de", new Lang("de", "Deutsch", false, de()));
        LANGS.put("es", new Lang("es", "Español", false, es()));
        LANGS.put("tr", new Lang("tr", "Türkçe", false, tr()));
        LANGS.put("ru", new Lang("ru", "Русский", false, ru()));
        LANGS.put("zh", new Lang("zh", "中文", false, zh()));
    }

    private I18n() { }

    public static List<Lang> languages() { return new java.util.ArrayList<>(LANGS.values()); }

    public static Lang active() { return LANGS.getOrDefault(current, LANGS.get("en")); }

    public static String code() { return active().code; }

    public static boolean rtl() { return active().rtl; }

    public static void set(String code) {
        if (!LANGS.containsKey(code)) code = "en";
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
        return done + "/" + total + " interface strings translated";
    }
}
