package com.dsx.components;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** What the person picked in the wizard, and the arithmetic the wizard must show for that choice. */
public final class ComponentSelection {

    private final Set<String> chosen = new LinkedHashSet<>();

    public static ComponentSelection defaults() {
        ComponentSelection s = new ComponentSelection();
        for (Component c : ComponentCatalogue.all()) if (c.required) s.chosen.add(c.id);
        return s;
    }

    /** Required components cannot be switched off, and the answer says whether the choice changed anything. */
    public boolean set(String id, boolean on) {
        Component c = ComponentCatalogue.byId(id);
        if (c == null) return false;
        if (c.required && !on) return false;
        if (on) chosen.add(id); else chosen.remove(id);
        return true;
    }

    public boolean isChosen(String id) {
        return chosen.contains(id);
    }

    public Set<String> ids() {
        return new LinkedHashSet<>(chosen);
    }

    /** Dependencies that the choice does not satisfy, named so the wizard can explain them. */
    public List<String> problems() {
        List<String> out = new ArrayList<>();
        for (String id : chosen) {
            Component c = ComponentCatalogue.byId(id);
            if (c == null) continue;
            for (String dep : c.dependsOn) {
                if (!chosen.contains(dep)) out.add(c.name + " needs " + dep);
            }
        }
        return out;
    }

    /** The real total of what is known, plus how many chosen components have no measured size yet. */
    public long totalBytes() {
        long t = 0;
        for (String id : chosen) {
            Component c = ComponentCatalogue.byId(id);
            if (c != null && c.sizeMeasured) t += c.bytes;
        }
        return t;
    }

    public int unmeasured() {
        int n = 0;
        for (String id : chosen) {
            Component c = ComponentCatalogue.byId(id);
            if (c != null && !c.sizeMeasured) n++;
        }
        return n;
    }

    /** One line for the wizard footer: what will be downloaded, and what is still unmeasured. */
    public String summary() {
        double mb = totalBytes() / (1024.0 * 1024.0);
        String size = mb >= 1024 ? String.format("%.2f GB", mb / 1024.0) : String.format("%.0f MB", mb);
        StringBuilder b = new StringBuilder(chosen.size() + " components, " + size + " measured");
        if (unmeasured() > 0) b.append(", ").append(unmeasured()).append(" with the size still to be measured");
        List<String> problems = problems();
        if (!problems.isEmpty()) b.append(" - ").append(String.join("; ", problems));
        return b.toString();
    }
}
