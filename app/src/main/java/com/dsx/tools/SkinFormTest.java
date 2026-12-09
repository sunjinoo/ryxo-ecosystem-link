package com.dsx.tools;

import com.dsx.appskin.AppSkin;
import com.dsx.appskin.AppSkins;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/** The twenty skins must be twenty different interfaces, not one interface in twenty palettes. */
public final class SkinFormTest {

    public static void main(String[] args) {
        int failures = 0;
        var skins = AppSkins.all();
        failures += check("twenty skins are in this build", skins.size() == 20);

        Set<String> keys = new HashSet<>();
        Map<String, Integer> cardUse = new HashMap<>(), metricUse = new HashMap<>();
        for (AppSkin s : skins) {
            boolean complete = s.cardForm != null && s.metricForm != null && s.controlForm != null
                    && s.typeForm != null && s.layoutForm != null;
            failures += check(s.id + " carries all five forms", complete);
            if (!complete) continue;
            keys.add(s.structureKey());
            cardUse.merge(s.cardForm.name(), 1, Integer::sum);
            metricUse.merge(s.metricForm.name(), 1, Integer::sum);
        }
        failures += check("no two skins share the same five-axis structure", keys.size() == skins.size());
        for (var e : cardUse.entrySet()) {
            failures += check("the card form " + e.getKey() + " is used by more than one skin", e.getValue() >= 2);
        }
        for (var e : metricUse.entrySet()) {
            failures += check("the metric form " + e.getKey() + " is used by more than one skin", e.getValue() >= 2);
        }
        System.out.println(failures == 0 ? "ALL PASS" : failures + " FAILED");
        System.exit(failures == 0 ? 0 : 1);
    }

    private static int check(String what, boolean ok) {
        System.out.println((ok ? "PASS  " : "FAIL  ") + what);
        return ok ? 0 : 1;
    }
}
