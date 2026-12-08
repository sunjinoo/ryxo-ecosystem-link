package com.dsx.ai;

import com.dsx.metrics.Snapshot;
import com.dsx.ui.AppContext;

import java.time.LocalTime;
import java.util.Locale;

/**
 * The preset assistant: deterministic rules over this build's real capabilities and the live counters.
 * It is not a language model and it says so. It never invents a number: anything it quotes comes from the
 * running MetricsService snapshot or from a constant in this file that matches the shipped UI.
 */
final class Preset {

    private Preset() { }

    static Assistant.Reply answer(String raw, Assistant assistant) {
        String q = raw == null ? "" : raw.trim();
        String s = q.toLowerCase(Locale.ROOT);
        boolean arabic = q.codePoints().anyMatch(c -> c >= 0x0600 && c <= 0x06FF);
        AppContext ctx = AppContext.get();
        Snapshot snap = ctx == null ? null : ctx.metrics.latest();
        int hour = LocalTime.now().getHour();
        String night = hour >= 20 || hour < 6 ? "night" : (hour < 12 ? "morning" : "afternoon");

        if (s.isEmpty()) return reply(arabic
                ? "اكتب سؤالك، أو اختر أحد الاقتراحات الجاهزة. أنا مساعد بقواعد ثابتة، ولست نموذج لغة."
                : "Type a question, or pick one of the suggested prompts. I am a preset assistant, not a language model.");

        if (has(s, "theme", "look", "colour", "color", "dark", "ثيم", "مظهر", "لون")) {
            String pick = night.equals("night") ? "midnight-purple" : (s.contains("work") ? "minimal-professional" : "cyberpunk-neon");
            String body = arabic
                    ? "الثيمات المدمجة ثمانية، وكلها تعيد رسم التطبيق بالكامل لا لون النص فقط.\n"
                    + "الوقت الآن " + (night.equals("night") ? "ليل" : night.equals("morning") ? "صباح" : "بعد الظهر") + "، وأنسب اقتراح: " + pick + ".\n"
                    + "من صفحة Theme Engine يمكنك تعديل اللون والخط والزوايا وقوة التوهج ثم تصدير الثيم كملف JSON."
                    : "Eight themes ship in this build, and each one restyles the whole application, not just the text colour.\n"
                    + "It is " + night + " on this machine, so the closest fit is " + pick + ".\n"
                    + "Open Theme Engine to change colours, font, corner radius and glow strength, then export the result as a JSON theme file.";
            return new Assistant.Reply(body, false, pick, null);
        }

        if (has(s, "cpu", "ram", "memory", "slow", "speed", "performance", "counter", "metric", "معالج", "ذاكرة", "بطيء", "أداء", "عداد", "عدّاد")) {
            if (snap == null) return reply(arabic
                    ? "لم يصلني أي قياس بعد. لوحة المعلومات تقرأ العدادات الحقيقية كل ثانية."
                    : "No sample has arrived yet. The dashboard reads the real counters once a second.");
            double cpu = snap.cpuLoad * 100.0;
            long usedGb10 = Math.round(snap.ramUsed() / (1024.0 * 1024.0 * 1024.0) * 10);
            long totalGb10 = Math.round(snap.ramTotal / (1024.0 * 1024.0 * 1024.0) * 10);
            String verdict;
            if (cpu < 25 && snap.ramUsedPct() < 70) verdict = arabic ? "الجهاز مرتاح." : "The machine has headroom.";
            else if (cpu < 70) verdict = arabic ? "الحمل متوسط." : "Load is moderate.";
            else verdict = arabic ? "المعالج مشغول الآن." : "The CPU is busy right now.";
            String body = arabic
                    ? "قياسات حقيقية من هذه اللحظة:\n"
                    + "المعالج " + one(cpu) + "% (" + snap.cores + " أنوية، " + snap.cpuName + ")\n"
                    + "الذاكرة " + (usedGb10 / 10.0) + " من " + (totalGb10 / 10.0) + " جيجابايت (" + one(snap.ramUsedPct()) + "%)\n"
                    + "مدة التشغيل " + (snap.uptimeSec / 60) + " دقيقة، " + snap.processCount + " عملية\n" + verdict
                    : "Real counters from this moment:\n"
                    + "CPU " + one(cpu) + "% across " + snap.cores + " threads (" + snap.cpuName + ")\n"
                    + "Memory " + (usedGb10 / 10.0) + " of " + (totalGb10 / 10.0) + " GB (" + one(snap.ramUsedPct()) + "%)\n"
                    + "Uptime " + (snap.uptimeSec / 60) + " min, " + snap.processCount + " processes running\n" + verdict;
            if (snap.topProcesses != null && !snap.topProcesses.isEmpty()) {
                Snapshot.Proc p = snap.topProcesses.get(0);
                body += arabic
                        ? "\nأكثر عملية استهلاكاً: " + p.name + " (" + one(p.cpu) + "% من المعالج)"
                        : "\nHeaviest process: " + p.name + " at " + one(p.cpu) + "% CPU";
            }
            return reply(body);
        }

        if (has(s, "plugin", "extension", "إضافة", "اضافه", "بلجن")) {
            return reply(arabic
                    ? "الإضافات مجلدات فيها plugin.json وملفات jar.\n"
                    + "افتح صفحة Plugins ثم Rescan، وسيظهر ما تطلبه الإضافة من صلاحيات قبل أي تشغيل.\n"
                    + "لا شيء يعمل قبل موافقتك، ووضع الأمان يعطّل كل الإضافات بغض النظر عن الموافقة.\n"
                    + "مثال جاهز في sdk/samples/hello-panel داخل المشروع."
                    : "A plugin is a folder holding plugin.json and its jars.\n"
                    + "Open Plugins and press Rescan: the page lists the permissions it asks for before anything runs.\n"
                    + "Nothing executes before you approve it, and safe mode disables every plugin regardless of approval.\n"
                    + "A working sample lives in sdk/samples/hello-panel in the project.");
        }

        if (has(s, "rule", "automation", "trigger", "قاعدة", "أتمتة", "اتمتة")) {
            return reply(arabic
                    ? "المحرك يفحص القواعد كل 15 ثانية أثناء تشغيل التطبيق.\n"
                    + "المشغلات المدعومة الآن: الوقت، بدء تشغيل تطبيق، اكتشاف لعبة، تطبيق ملء الشاشة على ويندوز فقط.\n"
                    + "كل قاعدة تعرض جملة بلغة واضحة لما ستفعله قبل الحفظ، وتظهر في سجل النشاط عند تنفيذها."
                    : "The engine checks rules every 15 seconds while the app is open.\n"
                    + "Triggers this build supports: time of day, application launch, game detection, and fullscreen application on Windows.\n"
                    + "Every rule shows a plain-language sentence describing what it will change before you save it, and each fire is written to the activity log.");
        }

        if (has(s, "widget", "clock", "ساعة", "ويدجت", "أدوات")) {
            return reply(arabic
                    ? "الويدجتس نوافذ صغيرة بلا إطار تبقى فوق النوافذ الأخرى، وتقرأ نفس العدادات الحقيقية.\n"
                    + "من صفحة Desktop أضف: ساعة رقمية، تقويم، معالج، ذاكرة، شبكة، تخزين، ملاحظات.\n"
                    + "المواضع تُحفظ وتُستعاد عند التشغيل التالي."
                    : "Widgets are small frameless windows that stay above other windows and read the same real counters as the dashboard.\n"
                    + "Add them from the Desktop page: digital clock, calendar, CPU, memory, network, storage, notes.\n"
                    + "Positions are saved and restored on the next launch.");
        }

        if (has(s, "game", "gaming", "fps", "لعبة", "ألعاب")) {
            return reply(arabic
                    ? "وضع الألعاب يقلل المؤثرات ويوقف الويدجتس ويغلق العمليات في قائمة المنع التي تختارها.\n"
                    + "اكتشاف اللعبة وملء الشاشة يعتمدان على واجهات ويندوز، فالتطبيق يعرضهما كغير مدعومين على لينكس وماك.\n"
                    + "لا يعرض هذا البناء عدد إطارات: لا توجد قراءة موثوقة له على كل الأنظمة، ولن أخترع رقماً."
                    : "Gaming mode cuts effects, hides widgets and closes the processes you put on its deny list.\n"
                    + "Game detection and fullscreen detection use Windows APIs, so on Linux and macOS they are shown as unsupported rather than faked.\n"
                    + "This build shows no FPS counter: there is no reliable cross-platform reading, and I will not invent a number.");
        }

        if (has(s, "wallpaper", "desktop", "background", "خلفية", "سطح المكتب")) {
            return reply(arabic
                    ? "تغيير الخلفية يمر عبر واجهة النظام نفسها: SystemParametersInfo على ويندوز، gsettings على GNOME، osascript على ماك.\n"
                    + "صفحة Desktop تعرض ما يدعمه نظامك الآن، وتقول صراحة ما لا تدعمه."
                    : "Wallpaper changes go through the operating system's own interface: SystemParametersInfo on Windows, gsettings on GNOME, osascript on macOS.\n"
                    + "The Desktop page shows what your current system supports and states plainly what it does not.");
        }

        if (has(s, "key", "api", "openai", "model", "gpt", "مفتاح", "نموذج")) {
            String why = assistant.localModel().readiness();
            String id = com.dsx.ai.llm.LlmManifest.QWEN_05B_Q4KM.id;
            if (arabic) {
                return reply(why.isEmpty()
                        ? "أنا أعمل بموديل اللغة المنزّل على هذا الجهاز: " + id + ".\n"
                        + "كل شيء يُحسب هنا: لا مفتاح، ولا عنوان، ولا إنترنت."
                        : "موديل اللغة المنزّل لا يستطيع البدء الآن: " + why + "\n"
                        + "وفي هذه الأثناء أجيب من قواعد هذا البناء نفسها.");
            }
            return reply(why.isEmpty()
                    ? "I answer with the language model installed on this machine: " + id + ".\n"
                    + "Everything is computed here: no key, no endpoint and no network."
                    : "The installed language model cannot start right now: " + why + "\n"
                    + "Until it can, I answer from this build's own preset rules.");
        }

        if (has(s, "what can", "what does this", "what is this app", "help me", "capabilit", "features", "ماذا", "تقدر", "مساعدة", "ساعدني", "قدرات")) {
            return reply(arabic
                    ? "ما يفعله هذا البناء فعلاً: لوحة عدادات حقيقية، محرك سمات بـ" + com.dsx.desktop.DesktopThemes.ALL.size()
                    + " سمة سطح مكتب و" + com.dsx.appskin.AppSkins.all().size() + " سكين كاملة، ومحرر وتصدير، تغيير خلفية عبر واجهة النظام، "
                    + "ويدجتس فوق النوافذ، وضع ألعاب، محرك قواعد، مضيف إضافات بموافقة صريحة، وسجل نشاط واسترداد بعد الانهيار.\n"
                    + "أستطيع أن أشرح أي صفحة، وأقرأ لك العدادات الحالية، وأقترح ثيماً. لا أستطيع تنفيذ أوامر النظام من هنا."
                    : "What this build really does: live system counters, a theme engine with " + com.dsx.desktop.DesktopThemes.ALL.size()
                    + " desktop themes and " + com.dsx.appskin.AppSkins.all().size() + " full skins, plus an editor and export, wallpaper changes through the OS interface, "
                    + "always-on-top widgets, a gaming mode, a rules engine, a plugin host with explicit approval, and an activity log with crash recovery.\n"
                    + "I can explain any page, read you the current counters, and suggest themes. I cannot run system commands from here.");
        }

        return reply(arabic
                ? "لم أفهم السؤال كفاية. أنا مساعد بقواعد ثابتة ولست نموذج لغة، فالإجابات محدودة بما يعرفه هذا البناء.\n"
                + "جرّب: الثيمات، العدادات الحالية، الإضافات، القواعد، الويدجتس، وضع الألعاب، أو توصيل نموذج."
                : "I did not match that to anything I know. I am a preset assistant rather than a language model, so my answers are limited to what this build knows.\n"
                + "Try: themes, current counters, plugins, rules, widgets, gaming mode, or connecting a model.");
    }

    private static Assistant.Reply reply(String text) { return new Assistant.Reply(text, false, null, null); }

    private static boolean has(String haystack, String... needles) {
        for (String n : needles) if (haystack.contains(n)) return true;
        return false;
    }

    private static String one(double v) { return String.valueOf(Math.round(v * 10) / 10.0); }
}
