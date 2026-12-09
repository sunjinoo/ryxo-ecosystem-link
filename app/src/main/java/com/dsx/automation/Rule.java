package com.dsx.automation;

import com.dsx.core.Json;

import java.util.LinkedHashMap;
import java.util.Map;

/** One automation rule: a trigger plus the settings it changes, with a human explanation. */
public final class Rule {
    public String id = "rule-" + (System.currentTimeMillis() % 100000);
    public String name = "New rule";
    public boolean enabled = true;

    /** TIME_OF_DAY, APP_LAUNCHED, GAME_DETECTED, FULLSCREEN, SYSTEM_STATE, MANUAL */
    public String trigger = "TIME_OF_DAY";
    public String triggerValue = "20:00";
    public String triggerProcess = "";

    public String actionTheme = "";
    public Boolean actionReduceEffects = null;
    public Boolean actionHideWidgets = null;
    public String actionProfile = "";

    public Map<String, Object> toMap() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", id);
        m.put("name", name);
        m.put("enabled", enabled);
        m.put("trigger", trigger);
        m.put("triggerValue", triggerValue);
        m.put("triggerProcess", triggerProcess);
        m.put("actionTheme", actionTheme);
        if (actionReduceEffects != null) m.put("actionReduceEffects", actionReduceEffects);
        if (actionHideWidgets != null) m.put("actionHideWidgets", actionHideWidgets);
        m.put("actionProfile", actionProfile);
        return m;
    }

    public static Rule fromMap(Map<String, Object> m) {
        Rule r = new Rule();
        r.id = Json.str(m, "id", r.id);
        r.name = Json.str(m, "name", r.name);
        r.enabled = Json.bool(m, "enabled", true);
        r.trigger = Json.str(m, "trigger", r.trigger);
        r.triggerValue = Json.str(m, "triggerValue", r.triggerValue);
        r.triggerProcess = Json.str(m, "triggerProcess", r.triggerProcess);
        r.actionTheme = Json.str(m, "actionTheme", "");
        if (m.containsKey("actionReduceEffects")) r.actionReduceEffects = Json.bool(m, "actionReduceEffects", false);
        if (m.containsKey("actionHideWidgets")) r.actionHideWidgets = Json.bool(m, "actionHideWidgets", false);
        r.actionProfile = Json.str(m, "actionProfile", "");
        return r;
    }

    /** Plain-language description shown next to the rule, so nothing changes silently. */
    public String explain() {
        StringBuilder b = new StringBuilder();
        switch (trigger) {
            case "TIME_OF_DAY": b.append("Every day at ").append(triggerValue); break;
            case "APP_LAUNCHED": b.append("When ").append(triggerProcess.isEmpty() ? "a chosen application" : triggerProcess).append(" is running"); break;
            case "GAME_DETECTED": b.append("When a game is detected"); break;
            case "FULLSCREEN": b.append("When a fullscreen application is in front"); break;
            case "SYSTEM_STATE": b.append("When the system is ").append(triggerValue.isEmpty() ? "busy" : triggerValue); break;
            default: b.append("When you activate it manually"); break;
        }
        b.append(": ");
        boolean first = true;
        if (!actionTheme.isEmpty()) { b.append("switch theme to ").append(actionTheme); first = false; }
        if (actionReduceEffects != null) { if (!first) b.append(", "); b.append(actionReduceEffects ? "reduce effects" : "turn effects back on"); first = false; }
        if (actionHideWidgets != null) { if (!first) b.append(", "); b.append(actionHideWidgets ? "hide desktop widgets" : "show desktop widgets"); first = false; }
        if (!actionProfile.isEmpty()) { if (!first) b.append(", "); b.append("apply the ").append(actionProfile).append(" profile"); }
        return b.toString();
    }
}
