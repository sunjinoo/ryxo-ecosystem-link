package com.dsx.automation;

import com.dsx.core.Json;
import com.dsx.core.Log;
import com.dsx.core.Notifications;
import com.dsx.core.Settings;
import com.dsx.gaming.GamingMode;
import com.dsx.theme.ThemeEngine;
import com.dsx.widgets.WidgetHost;
import javafx.application.Platform;

import java.time.LocalTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Evaluates automation rules on a timer and applies their actions, logging every change it makes. */
public final class AutomationEngine {
    private final Settings settings;
    private final ThemeEngine themes;
    private final WidgetHost widgets;
    private final GamingMode gaming;
    private final Notifications notifications;
    private final List<Rule> rules = new ArrayList<>();
    private final Set<String> firedToday = new HashSet<>();
    private String lastAppSeen = "";

    public AutomationEngine(Settings settings, ThemeEngine themes, WidgetHost widgets, GamingMode gaming) {
        this(settings, themes, widgets, gaming, null);
    }

    public AutomationEngine(Settings settings, ThemeEngine themes, WidgetHost widgets, GamingMode gaming,
                            Notifications notifications) {
        this.settings = settings;
        this.themes = themes;
        this.widgets = widgets;
        this.gaming = gaming;
        this.notifications = notifications;
        load();
    }

    public List<Rule> rules() { return rules; }

    public void load() {
        rules.clear();
        for (Object o : settings.getList("automation.rules")) {
            if (o instanceof Map) {
                @SuppressWarnings("unchecked") Map<String, Object> m = (Map<String, Object>) o;
                rules.add(Rule.fromMap(m));
            }
        }
    }

    public void save() {
        List<Object> list = new ArrayList<>();
        for (Rule r : rules) list.add(r.toMap());
        settings.set("automation.rules", list);
        settings.save();
    }

    public void add(Rule r) { rules.add(r); save(); }

    public void remove(Rule r) { rules.remove(r); save(); }

    public void tick() {
        LocalTime now = LocalTime.now();
        String hhmm = String.format("%02d:%02d", now.getHour(), now.getMinute());
        if ("00:00".equals(hhmm)) firedToday.clear();

        String app = gaming.detect().process;
        for (Rule r : rules) {
            if (!r.enabled) continue;
            boolean fire = false;
            switch (r.trigger) {
                case "TIME_OF_DAY":
                    if (hhmm.equals(r.triggerValue) && !firedToday.contains(r.id + hhmm)) fire = true;
                    break;
                case "APP_LAUNCHED":
                    fire = !r.triggerProcess.isEmpty() && app != null && app.toLowerCase().contains(r.triggerProcess.toLowerCase())
                            && !app.equals(lastAppSeen);
                    break;
                case "GAME_DETECTED":
                    fire = gaming.active();
                    break;
                case "FULLSCREEN":
                    fire = gaming.detect().fullscreen;
                    break;
                case "SYSTEM_STATE":
                    fire = false;
                    break;
                default:
                    break;
            }
            if (fire) apply(r, hhmm);
        }
        lastAppSeen = app == null ? "" : app;
    }

    private void apply(Rule r, String hhmm) {
        firedToday.add(r.id + hhmm);
        Log.info("automation fired: " + r.name + " - " + r.explain());
        Platform.runLater(() -> {
            if (!r.actionTheme.isEmpty() && !themes.apply(r.actionTheme)) {
                String why = String.join(" ", themes.lastNotes());
                Log.warn("automation rule " + r.name + " could not change the theme: " + why);
                if (notifications != null) notifications.warn("Rule could not change the theme", r.name + ": " + why);
            }
            if (r.actionReduceEffects != null) themes.setReduceEffects(r.actionReduceEffects);
            if (r.actionHideWidgets != null) {
                for (com.dsx.widgets.Widget w : widgets.widgets()) {
                    if (w.visible == r.actionHideWidgets) widgets.toggle(w);
                }
            }
            if (!r.actionProfile.isEmpty()) {
                if ("Gaming".equalsIgnoreCase(r.actionProfile)) gaming.activate("automation rule " + r.name, "");
            }
        });
    }
}
