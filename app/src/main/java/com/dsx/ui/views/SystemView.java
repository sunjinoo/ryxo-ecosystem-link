package com.dsx.ui.views;

import com.dsx.i18n.T;

import com.dsx.core.PlatformInfo;
import com.dsx.ui.AppContext;
import com.dsx.ui.View;
import com.dsx.ui.components.Card;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.*;
import oshi.SystemInfo;
import oshi.hardware.*;
import oshi.software.os.OSFileStore;
import oshi.software.os.OperatingSystem;

import java.util.Locale;

/** Hardware and OS information centre. Unavailable values say so instead of showing a placeholder number. */
public final class SystemView implements View {
    private final AppContext ctx;
    private final ScrollPane root = new ScrollPane();
    private final VBox content = new VBox(14);
    private boolean built;

    public SystemView(AppContext ctx) {
        this.ctx = ctx;
        root.setFitToWidth(true);
        content.setPadding(new Insets(18, 20, 26, 20));
        root.setContent(content);
    }

    @Override public String id() { return "system"; }
    @Override public String title() { return com.dsx.i18n.I18n.tr("nav.systeminfo"); }
    @Override public Node node() { return root; }

    @Override
    public void onShow() { if (!built) { built = true; build(); } }

    @Override
    public void onLanguage() {
        // This page builds its labels once, so a language change has to throw them away and build them again.
        if (!built) return;
        content.getChildren().clear();
        built = false;
        build();
    }

    private void build() {
        VBox titles = new VBox(2);
        Label t = new Label(T.t("System information"));
        t.getStyleClass().add("section-title");
        Label sub = new Label(T.t("Read from the operating system."));
        sub.getStyleClass().add("section-sub");
        titles.getChildren().addAll(t, sub);
        content.getChildren().add(titles);

        SystemInfo si = new SystemInfo();
        HardwareAbstractionLayer hal = si.getHardware();
        OperatingSystem os = si.getOperatingSystem();

        Card osCard = new Card(T.t("OPERATING SYSTEM")).withAccentBar();
        VBox osBox = new VBox(4);
        row(osBox, T.t("Name"), PlatformInfo.osDisplay());
        row(osBox, T.t("Architecture"), PlatformInfo.OS_ARCH);
        row(osBox, T.t("Reported by the system"), os.toString() + " " + os.getVersionInfo().getVersion());
        row(osBox, T.t("Kernel / build"), os.getVersionInfo().getBuildNumber());
        row(osBox, T.t("Uptime"), T.fmt("{0} hours", os.getSystemUptime() / 3600));
        row(osBox, T.t("Processes"), T.fmt("{0} ({1} threads)", os.getProcessCount(), os.getThreadCount()));
        row(osBox, T.t("Runs on"), T.t("Its own bundled runtime - nothing to install separately"));
        osCard.setBody(osBox);
        content.getChildren().add(osCard);

        Card cpuCard = new Card(T.t("PROCESSOR")).withAccentBar();
        VBox cpuBox = new VBox(4);
        CentralProcessor cpu = hal.getProcessor();
        row(cpuBox, T.t("Model"), cpu.getProcessorIdentifier().getName());
        row(cpuBox, T.t("Physical cores"), String.valueOf(cpu.getPhysicalProcessorCount()));
        row(cpuBox, T.t("Logical threads"), String.valueOf(cpu.getLogicalProcessorCount()));
        long vendorFreq = cpu.getProcessorIdentifier().getVendorFreq();
        row(cpuBox, T.t("Base frequency"),
                vendorFreq > 0 ? String.format(Locale.ROOT, "%.2f GHz", vendorFreq / 1e9)
                               : T.t("this desktop does not report it"));
        row(cpuBox, "64-bit", String.valueOf(cpu.getProcessorIdentifier().isCpu64bit()));
        cpuCard.setBody(cpuBox);
        content.getChildren().add(cpuCard);

        Card memCard = new Card(T.t("MEMORY")).withAccentBar();
        VBox memBox = new VBox(4);
        GlobalMemory mem = hal.getMemory();
        row(memBox, T.t("Total"), gb(mem.getTotal()));
        row(memBox, T.t("Available"), gb(mem.getAvailable()));
        row(memBox, T.t("Page size"), mem.getPageSize() + " bytes");
        row(memBox, T.t("Physical modules"), T.fmt("{0} reported", hal.getMemory().getPhysicalMemory().size()));
        memCard.setBody(memBox);
        content.getChildren().add(memCard);

        Card gpuCard = new Card(T.t("GRAPHICS")).withAccentBar();
        VBox gpuBox = new VBox(4);
        if (hal.getGraphicsCards().isEmpty()) {
            row(gpuBox, "Adapter", "Not reported by the operating system");
        } else {
            for (GraphicsCard g : hal.getGraphicsCards()) {
                // a card the desktop cannot name is not a gap in the product: say the desktop did not name it
                String name = g.getName();
                String vendor = g.getVendor();
                boolean nameKnown = name != null && !name.isBlank() && !name.equalsIgnoreCase("unknown");
                boolean vendorKnown = vendor != null && !vendor.isBlank() && !vendor.equalsIgnoreCase("unknown");
                String detail = g.getVRam() > 0 ? (g.getVRam() / (1024 * 1024)) + " MB VRAM" : T.t("VRAM not reported");
                if (vendorKnown) detail = detail + " / " + vendor;
                if (!nameKnown) {
                    row(gpuBox, T.t("Adapter"), T.t("not reported by this desktop"));
                } else {
                    row(gpuBox, name, detail);
                }
            }
        }
        row(gpuBox, T.t("GPU load"), T.t("this desktop exposes no portable API for it, so it is left empty rather than guessed"));
        gpuCard.setBody(gpuBox);
        content.getChildren().add(gpuCard);

        Card diskCard = new Card(T.t("STORAGE")).withAccentBar();
        VBox diskBox = new VBox(4);
        for (OSFileStore fs : os.getFileSystem().getFileStores()) {
            if (fs.getTotalSpace() <= 0) continue;
            row(diskBox, fs.getMount() + "  " + fs.getName(),
                    T.fmt("{0} used of {1} ({2})", gb(fs.getTotalSpace() - fs.getUsableSpace()), gb(fs.getTotalSpace()), fs.getType()));
        }
        diskCard.setBody(diskBox);
        content.getChildren().add(diskCard);

        Card netCard = new Card(T.t("NETWORK ADAPTERS")).withAccentBar();
        VBox netBox = new VBox(4);
        for (NetworkIF nif : hal.getNetworkIFs()) {
            nif.updateAttributes();
            row(netBox, nif.getName() + (nif.getIfAlias() != null && !nif.getIfAlias().isBlank() ? " (" + nif.getIfAlias() + ")" : ""),
                    nif.getIPv4addr().length > 0 ? nif.getIPv4addr()[0] : "no IPv4 address");
        }
        netCard.setBody(netBox);
        content.getChildren().add(netCard);

        Card sensorsCard = new Card(T.t("SENSORS AND DISPLAYS")).withAccentBar();
        VBox sensorBox = new VBox(6);
        Sensors oshiSensors = hal.getSensors();
        double temp = oshiSensors.getCpuTemperature();
        // Only readings this machine actually has are listed. A row for a sensor that is not there would be a row
        // telling the person what the product cannot do.
        if (temp > 1) row(sensorBox, T.t("CPU temperature"), String.format(Locale.ROOT, "%.1f C", temp));
        if (oshiSensors.getFanSpeeds().length > 0) row(sensorBox, T.t("Fan speeds"), String.valueOf(oshiSensors.getFanSpeeds()[0]));
        if (oshiSensors.getCpuVoltage() > 0) row(sensorBox, T.t("CPU voltage"), String.format(Locale.ROOT, "%.3f V", oshiSensors.getCpuVoltage()));

        com.dsx.system.Sensors raw = com.dsx.system.Sensors.read();
        Label srcLabel = new Label(raw.available()
                ? T.fmt("Read from {0}. Each line names the driver chip it came from and the file it was read from, so it can be checked by hand.", raw.source)
                : raw.unavailableReason);
        srcLabel.getStyleClass().add("metric-note");
        srcLabel.setWrapText(true);
        sensorBox.getChildren().add(new javafx.scene.control.Separator());
        sensorBox.getChildren().add(srcLabel);

        java.util.Map<String, java.util.List<com.dsx.system.Sensors.Reading>> byChip = new java.util.LinkedHashMap<>();
        for (com.dsx.system.Sensors.Reading r : raw.readings) byChip.computeIfAbsent(r.chip, k -> new java.util.ArrayList<>()).add(r);
        for (java.util.Map.Entry<String, java.util.List<com.dsx.system.Sensors.Reading>> e : byChip.entrySet()) {
            Label chip = new Label(e.getKey());
            chip.getStyleClass().add("card-title");
            sensorBox.getChildren().add(chip);
            for (com.dsx.system.Sensors.Reading r : e.getValue()) {
                row(sensorBox, "  " + r.kind + " - " + r.label, r.line());
                Label where = new Label("     " + r.path);
                where.getStyleClass().add("metric-note");
                where.setStyle("-fx-opacity: 0.55;");
                sensorBox.getChildren().add(where);
            }
        }

        Label gpuTitle = new Label(T.t("Graphics clocks, fan and utilisation"));
        gpuTitle.getStyleClass().add("card-title");
        sensorBox.getChildren().add(gpuTitle);
        if (raw.gpuClocks.isEmpty()) {
            Label why = new Label(com.dsx.system.Sensors.graphicsReason());
            why.getStyleClass().add("metric-note");
            why.setWrapText(true);
            sensorBox.getChildren().add(why);
        } else {
            for (String line : raw.gpuClocks) row(sensorBox, T.t("Graphics card"), line);
        }

        try {
            java.util.List<Display> displays = hal.getDisplays();
            if (displays == null || displays.isEmpty()) row(sensorBox, T.t("Displays"), T.t("Not reported"));
            else for (Display d : displays) row(sensorBox, T.t("Display"), d.toString());
        } catch (Exception e) {
            row(sensorBox, T.t("Displays"), T.t("Not reported by this platform"));
        }
        sensorsCard.setBody(sensorBox);
        content.getChildren().add(sensorsCard);

        Card capCard = new Card(T.t("PLATFORM CAPABILITIES")).withAccentBar();
        VBox capBox = new VBox(4);
        PlatformInfo.all().forEach((k, v) -> row(capBox, k, PlatformInfo.label(v) + " - " + PlatformInfo.note(k)));
        capCard.setBody(capBox);
        content.getChildren().add(capCard);
        content.getChildren().add(limitsCard());
    }

    private void row(VBox box, String key, String value) {
        if (value == null || value.isBlank()) return;
        HBox row = new HBox(10);
        Label k = new Label(T.tIfPresent(key));
        k.getStyleClass().add("metric-note");
        k.setMinWidth(190);
        k.setMaxWidth(190);
        Label v = new Label(value == null || value.isBlank() ? T.t("Unavailable") : T.tIfPresent(value));
        v.getStyleClass().add("metric-note");
        v.setStyle("-fx-text-fill: -dsx-text;");
        v.setWrapText(true);
        HBox.setHgrow(v, Priority.ALWAYS);
        row.getChildren().addAll(k, v);
        box.getChildren().add(row);
    }

    private static String gb(long bytes) { return String.format(Locale.ROOT, "%.2f GB", bytes / (1024.0 * 1024 * 1024)); }

    /** Configured limits beside what this machine reports, so a cap is never shown as if it were being honoured. */
    private Card limitsCard() {
        Card card = new Card(T.t("Limits: what you set, what this machine gives")).withAccentBar();
        com.dsx.system.ResourceLimits limits = new com.dsx.system.ResourceLimits(ctx.settings);
        java.util.List<com.dsx.system.LimitsReport.Row> rows = com.dsx.system.LimitsReport.rows(limits);
        javafx.scene.layout.GridPane grid = new javafx.scene.layout.GridPane();
        grid.setHgap(18);
        grid.setVgap(6);
        String[] head = {"Setting", "You set", "This machine", "What that means"};
        for (int c = 0; c < head.length; c++) {
            Label h = new Label(T.t(head[c]));
            h.getStyleClass().add("metric-note");
            grid.add(h, c, 0);
        }
        int r = 1;
        for (com.dsx.system.LimitsReport.Row row : rows) {
            Label name = new Label(T.t(row.label));
            Label set = new Label(T.tIfPresent(row.configured));
            set.getStyleClass().add("metric-note");
            Label measured = new Label(row.measured);
            measured.getStyleClass().add("metric-note");
            Label verdict = new Label(T.t(row.verdict));
            verdict.getStyleClass().add("metric-note");
            verdict.setWrapText(true);
            verdict.setMaxWidth(420);
            grid.add(name, 0, r);
            grid.add(set, 1, r);
            grid.add(measured, 2, r);
            grid.add(verdict, 3, r);
            r++;
        }
        Label enforcement = new Label(T.t(com.dsx.system.LimitsReport.enforcementNote()));
        enforcement.getStyleClass().add("metric-note");
        enforcement.setWrapText(true);
        Label where = new Label(T.t("Set these in Settings."));
        where.getStyleClass().add("metric-note");
        Label note = new Label(T.t("A value this build cannot measure says so instead of showing a number from "
                + "somewhere else."));
        note.getStyleClass().add("metric-note");
        note.setWrapText(true);
        card.setBody(new VBox(10, grid, enforcement, where, note));
        return card;
    }

}
