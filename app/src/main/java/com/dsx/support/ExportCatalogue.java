package com.dsx.support;

import com.dsx.components.Component;
import com.dsx.components.ComponentCatalogue;
import com.dsx.components.Edition;
import com.dsx.components.Editions;
import com.dsx.core.Json;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Writes the component catalogue and the editions as one JSON file, so the download site, the installer and the app
 * all describe a component the same way instead of each keeping its own copy.
 */
public final class ExportCatalogue {

    public static void main(String[] args) throws Exception {
        Path out = Path.of(args.length > 0 ? args[0] : "/tmp/ryxo-catalogue.json");
        Map<String, Object> root = new LinkedHashMap<>();
        root.put("format", "ryxo-catalogue");
        root.put("formatVersion", 1);

        List<Object> comps = new ArrayList<>();
        for (Component c : ComponentCatalogue.all()) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", c.id);
            m.put("group", c.group.name());
            m.put("groupLabel", c.group.label);
            m.put("name", c.name);
            m.put("purpose", c.purpose);
            m.put("bytes", c.bytes);
            m.put("sizeMeasured", c.sizeMeasured);
            m.put("humanSize", c.humanSize());
            m.put("license", c.license);
            m.put("licenseUrl", c.licenseUrl);
            m.put("sourceUrl", c.sourceUrl);
            m.put("sha256", c.sha256);
            m.put("required", c.required);
            m.put("readiness", c.readiness.name());
            m.put("dependsOn", new ArrayList<Object>(c.dependsOn));
            m.put("note", c.note);
            m.put("minRamMb", c.minRamMb);
            m.put("diskMb", c.diskMb);
            m.put("needsGpu", c.needsGpu);
            comps.add(m);
        }
        root.put("components", comps);

        List<Object> eds = new ArrayList<>();
        for (Edition e : Editions.all()) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", e.id);
            m.put("name", e.name);
            m.put("tagline", e.tagline);
            m.put("description", e.description);
            m.put("features", new ArrayList<Object>(e.features));
            m.put("limit", e.limit);
            m.put("components", new ArrayList<Object>(e.componentIds()));
            m.put("bytes", e.bytes());
            m.put("sizeMeasured", e.unmeasured() == 0);
            m.put("humanSize", e.humanSize());
            m.put("unmeasuredComponents", e.unmeasured());
            m.put("requirements", new ArrayList<Object>(e.requirementLines()));
            m.put("ramMb", e.ramMb());
            m.put("diskMb", e.diskMb());
            m.put("needsGpu", e.needsGpu());
            eds.add(m);
        }
        root.put("editions", eds);

        Files.createDirectories(out.getParent());
        Files.writeString(out, Json.write(root), StandardCharsets.UTF_8);
        System.out.println("wrote " + out + " (" + comps.size() + " components, " + eds.size() + " editions)");
    }
}
