package com.dsx.components;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * A named edition: which components it includes, and the requirements those components add up to.
 *
 * <p>Nothing here is copied from a template. The size is the sum of the included components' measured sizes, the
 * memory figure is the largest requirement among the included components, the disk figure is their sum, and a
 * requirement that cannot be measured yet is reported as unmeasured rather than filled with a plausible number.
 */
public final class Edition {

    public final String id;
    public final String name;
    public final String tagline;
    public final String description;
    public final List<String> features;
    /** Something this edition cannot do yet, stated plainly rather than left for the buyer to discover. */
    public final String limit;
    private final Set<String> includes = new LinkedHashSet<>();

    public Edition(String id, String name, String tagline, String description, List<String> features, String limit,
                   List<String> componentIds) {
        this.id = id;
        this.name = name;
        this.tagline = tagline;
        this.description = description;
        this.features = features;
        this.limit = limit;
        this.includes.addAll(componentIds);
    }

    public Set<String> componentIds() {
        return new LinkedHashSet<>(includes);
    }

    public List<Component> components() {
        List<Component> out = new ArrayList<>();
        for (String id : includes) {
            Component c = ComponentCatalogue.byId(id);
            if (c != null) out.add(c);
        }
        return out;
    }

    /** The download total for what is measured, and how many included components have no measured size yet. */
    public long bytes() {
        long t = 0;
        for (Component c : components()) if (c.sizeMeasured) t += c.bytes;
        return t;
    }

    public int unmeasured() {
        int n = 0;
        for (Component c : components()) if (!c.sizeMeasured) n++;
        return n;
    }

    public String humanSize() {
        double mb = bytes() / (1024.0 * 1024.0);
        String base = mb >= 1024 ? String.format("%.2f GB", mb / 1024.0) : String.format("%.0f MB", mb);
        return unmeasured() == 0 ? base
                : base + " measured, " + (unmeasured() == 1 ? "1 part" : unmeasured() + " parts") + " not measured yet";
    }

    /** Memory the edition needs to run: the largest single requirement among its components. */
    public int ramMb() {
        int max = 0;
        for (Component c : components()) max = Math.max(max, c.minRamMb);
        return max;
    }

    /** Disk the edition occupies: the sum of what each component reports, or -1 when any of them is unmeasured. */
    public int diskMb() {
        int sum = 0;
        for (Component c : components()) {
            if (c.diskMb <= 0 && (!c.sizeMeasured || c.bytes > 0)) {
                if (!c.sizeMeasured) return -1;
            }
            sum += Math.max(0, c.diskMb);
        }
        return sum;
    }

    public boolean needsGpu() {
        for (Component c : components()) if (c.needsGpu) return true;
        return false;
    }

    /** The lines a page or a wizard shows for this edition's system requirements. */
    public List<String> requirementLines() {
        List<String> out = new ArrayList<>();
        out.add("Operating systems: Windows 10 and 11, and Linux. macOS is built for but has not been run here.");
        out.add(ramMb() > 0 ? "Memory: " + ramMb() + " MB or more, set by the largest component in this edition."
                : "Memory: no component in this edition states a requirement yet.");
        int disk = diskMb();
        out.add(disk >= 0 ? "Disk: about " + disk + " MB for this edition's own components."
                : "Disk: not measured yet - at least one component in this edition has no measured size.");
        out.add(needsGpu() ? "Graphics: a GPU is required by at least one component in this edition."
                : "Graphics: no component in this edition needs a graphics card.");
        return out;
    }
}
