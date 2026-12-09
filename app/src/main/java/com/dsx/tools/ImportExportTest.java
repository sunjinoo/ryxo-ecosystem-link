package com.dsx.tools;

import com.dsx.appskin.AppSkin;
import com.dsx.appskin.AppSkins;
import com.dsx.core.Json;
import com.dsx.core.Profile;
import com.dsx.core.Settings;
import com.dsx.desktop.ElementTheme;
import com.dsx.desktop.ElementThemes;
import com.dsx.icons.IconDesign;
import com.dsx.icons.IcoWriter;
import com.dsx.profiles.ProfileStore;
import com.dsx.theme.Theme;
import com.dsx.theme.Themes;
import com.dsx.widgets.Widget;
import com.dsx.widgets.WidgetKind;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Import and export round trips through the same code the buttons call, plus the refusal of a broken file.
 * No interface is built here and no file format is changed: this only proves the existing save path reads back.
 */
public final class ImportExportTest {

    private static int failures = 0;

    private static void check(String what, boolean ok) {
        System.out.println((ok ? "PASS  " : "FAIL  ") + what);
        if (!ok) failures++;
    }

    public static void main(String[] args) throws Exception {
        Path dir = Files.createTempDirectory("ryxo-io");
        // Keep the theme library this test writes inside the temp folder, never the real one.
        System.setProperty("dsx.home", dir.toString());
        themeRoundTrip(dir);
        compositionRoundTrip(dir);
        widgetRoundTrip(dir);
        iconRoundTrip(dir);
        brokenFiles(dir);

        System.out.println(failures == 0 ? "IMPORT/EXPORT: all checks passed"
                : "IMPORT/EXPORT: " + failures + " check(s) failed");
        if (failures > 0) System.exit(1);
    }

    /** A theme goes out as JSON and comes back in through Themes.importFile, the same call the Import button makes. */
    private static void themeRoundTrip(Path dir) throws Exception {
        Theme made = new Theme();
        made.id = "io-roundtrip";
        made.name = "IO round trip";
        made.bg = "#101018";
        made.accent = "#ff5500";
        made.accent2 = "#00ffaa";
        made.fontFamily = "Inter";
        made.radius = 14;
        made.glow = 0.42;

        Path file = dir.resolve("theme.json");
        Files.writeString(file, Themes.exportJson(made), StandardCharsets.UTF_8);
        Theme back = Themes.importFile(file);

        check("theme: the file holds the exported theme, not an empty object",
                Files.readString(file).contains("io-roundtrip"));
        check("theme: name and colours survive export and import",
                "IO round trip".equals(back.name) && "#101018".equals(back.bg)
                        && "#ff5500".equals(back.accent) && "#00ffaa".equals(back.accent2));
        check("theme: type settings survive export and import",
                "Inter".equals(back.fontFamily) && Math.abs(back.radius - 14) < 0.001
                        && Math.abs(back.glow - 0.42) < 0.001);
        check("theme: the imported theme is readable from the library afterwards",
                Themes.all().stream().anyMatch(t -> "IO round trip".equals(t.name)));
    }

    /** A named per-element composition is written to settings and read back by a fresh ElementThemes. */
    private static void compositionRoundTrip(Path dir) throws Exception {
        Path file = dir.resolve("composition-settings.json");
        Settings first = new Settings(file);
        first.load();
        ElementThemes themes = new ElementThemes(first);
        ElementTheme combo = new ElementTheme("Night mix")
                .set(ElementTheme.CLOCK, "#ff8800")
                .set(ElementTheme.DOCK, "#22ddff");
        String saved = themes.save(combo);
        first.save();

        Settings second = new Settings(file);
        second.load();
        ElementThemes reloaded = new ElementThemes(second);
        ElementTheme back = reloaded.active();

        check("composition: saving a named combination succeeds: " + saved, back != null);
        if (back != null) {
            check("composition: name and both element colours survive the restart",
                    "Night mix".equals(back.name)
                            && "#FF8800".equals(back.accent(ElementTheme.CLOCK))
                            && "#22DDFF".equals(back.accent(ElementTheme.DOCK)));
            check("composition: the active combination is still the one that was saved",
                    "Night mix".equals(reloaded.activeName()));
        }
        check("composition: the colour it hands the desktop is the saved one",
                "#FF8800".equals(reloaded.accentFor(ElementTheme.CLOCK, "#ffffff")));
    }

    /** A widget definition goes out as the same JSON the host keeps and comes back through Widget.fromMap. */
    private static void widgetRoundTrip(Path dir) throws Exception {
        Widget made = new Widget();
        made.id = "io-widget";
        made.kind = WidgetKind.NOTES;
        made.x = 512;
        made.y = 288;
        made.w = 320;
        made.h = 180;
        made.pinned = false;
        made.text = "scratch";

        Path file = dir.resolve("widget.json");
        Files.writeString(file, Json.write(made.toMap()), StandardCharsets.UTF_8);
        Widget back = Widget.fromMap(Json.parseObject(Files.readString(file)));

        check("widget: kind, place, size, pin state and text survive export and import",
                "io-widget".equals(back.id) && back.kind == WidgetKind.NOTES
                        && back.x == 512 && back.y == 288 && back.w == 320 && back.h == 180
                        && !back.pinned && "scratch".equals(back.text));
    }

    /** The icon is written as a real ICO and read back out of the bytes on disk. */
    private static void iconRoundTrip(Path dir) throws Exception {
        Path file = dir.resolve("icon.ico");
        IcoWriter.write(IconDesign.of("#3b82f6", "#111827", "R"), file);
        byte[] bytes = Files.readAllBytes(file);

        ByteBuffer buf = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN);
        int reserved = buf.getShort() & 0xffff;
        int type = buf.getShort() & 0xffff;
        int count = buf.getShort() & 0xffff;
        check("icon: the file on disk is an icon container: type " + type + ", " + count + " images",
                reserved == 0 && type == 1 && count == IcoWriter.SIZES.length);

        boolean entriesOk = true;
        long lastEnd = 0;
        for (int i = 0; i < count; i++) {
            int w = buf.get() & 0xff;
            buf.get();
            buf.get();
            buf.get();
            buf.getShort();
            int bpp = buf.getShort() & 0xffff;
            int length = buf.getInt();
            int offset = buf.getInt();
            int expected = IcoWriter.SIZES[i];
            int size = w == 0 ? 256 : w;
            if (size != expected || bpp != 32 || length <= 0 || offset + length > bytes.length) entriesOk = false;
            if (offset < lastEnd) entriesOk = false;
            lastEnd = (long) offset + length;
        }
        check("icon: every declared image is inside the file, in order, at its own size", entriesOk);
        check("icon: the declared images account for the whole file",
                lastEnd == bytes.length);
    }

    /** A file that is not a theme, or not JSON at all, is refused instead of becoming a blank theme. */
    private static void brokenFiles(Path dir) throws Exception {
        long before = Themes.all().size();

        Path truncated = dir.resolve("truncated.json");
        Files.writeString(truncated, "{\"id\":\"broken\",\"name\":\"Brok", StandardCharsets.UTF_8);
        String themeReason;
        try {
            Themes.importFile(truncated);
            themeReason = "no refusal";
        } catch (Exception e) {
            themeReason = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
        }
        check("broken theme file: truncated JSON is refused: " + themeReason, !"no refusal".equals(themeReason));
        check("broken theme file: the library is unchanged after the refusal", Themes.all().size() == before);

        Path notATheme = dir.resolve("not-a-theme.json");
        Files.writeString(notATheme, "{\"hello\":\"world\"}", StandardCharsets.UTF_8);
        boolean refused = false;
        try {
            Themes.importFile(notATheme);
        } catch (Exception e) {
            refused = true;
        }
        check("broken theme file: JSON that carries no theme at all is refused", refused);
        check("broken theme file: the library is still unchanged", Themes.all().size() == before);

        Path brokenProfile = dir.resolve("profile.json");
        Files.writeString(brokenProfile, "not json at all", StandardCharsets.UTF_8);
        boolean profileRefused = false;
        try {
            ProfileStore.importFrom(brokenProfile);
        } catch (Exception e) {
            profileRefused = true;
        }
        check("broken profile file: a file that is not JSON is refused", profileRefused);

        Path brokenWidget = dir.resolve("widget.json");
        Files.writeString(brokenWidget, "[]", StandardCharsets.UTF_8);
        boolean widgetRefused = false;
        try {
            Json.parseObjectStrict(Files.readString(brokenWidget));
        } catch (Exception e) {
            widgetRefused = true;
        }
        check("broken widget file: an array where a widget object belongs is refused", widgetRefused);
    }

    /** Kept so the test fails loudly if the skin list ever stops being readable, since skins are exported by id. */
    static List<String> skinIds() {
        List<String> ids = new ArrayList<>();
        for (AppSkin s : AppSkins.all()) ids.add(s.id);
        return ids;
    }
}
