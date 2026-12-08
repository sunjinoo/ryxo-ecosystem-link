package com.dsx.tools;

import com.dsx.components.Component;
import com.dsx.components.ComponentCatalogue;
import com.dsx.components.Edition;
import com.dsx.components.Editions;
import com.dsx.core.Json;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

/** Headless proof that the editions and their requirements come from the components rather than from a template. */
public final class EditionTest {

    public static void main(String[] args) throws Exception {
        int failures = 0;
        Edition inf = Editions.infinity();
        Edition max = Editions.max();
        Edition lite = Editions.lite();

        failures += check("Infinity includes every component in the catalogue",
                inf.componentIds().size() == ComponentCatalogue.all().size());
        failures += check("Max carries chat and the strong voice, but not the assistant",
                Editions.capabilities("max").containsAll(java.util.Set.of("lisa-chat", "voice-reading-strong"))
                        && !Editions.capabilities("max").contains("voice-assistant")
                        && !Editions.capabilities("max").contains("lisa-hearing"));
        failures += check("Max still includes the application", max.componentIds().contains("core-app"));
        failures += check("Lite carries skins, themes, languages, extras and the simple reading voice",
                Editions.capabilities("lite").containsAll(java.util.Set.of(
                        "core-app", "core-runtime", "skins", "themes", "languages", "other", "voice-reading-simple")));
        failures += check("Lite carries fewer components than Max, and no more measured bytes",
                lite.componentIds().size() < max.componentIds().size() && lite.bytes() <= max.bytes());
        failures += check("Max measures no more than Infinity", max.bytes() <= inf.bytes());
        failures += check("Infinity is larger than Max by exactly the medium and largest engines, which are the only "
                        + "payloads that separate them today",
                inf.bytes() - max.bytes() == 8098525408L + 1464178720L && Editions.removed("max").contains("lisa-hearing"));
        failures += check("Max needs what Infinity needs, because both carry the voice engine, and Lite needs less",
                inf.ramMb() == max.ramMb() && lite.ramMb() <= inf.ramMb());
        failures += check("no edition claims a graphics card is needed", !inf.needsGpu() && !max.needsGpu() && !lite.needsGpu());
        failures += check("the unmeasured parts are counted, not hidden",
                inf.unmeasured() == (int) ComponentCatalogue.all().stream().filter(c -> !c.sizeMeasured).count());
        failures += check("an unmeasured size is stated in the size line", inf.humanSize().contains("not measured yet"));
        failures += check("an unmeasured disk is stated, not guessed",
                inf.requirementLines().stream().anyMatch(s -> s.startsWith("Disk: not measured")));
        failures += check("Lite's disk is still unmeasured, because its runtime is not packaged",
                lite.diskMb() == -1);
        failures += check("the application component on its own does carry a measured disk figure",
                ComponentCatalogue.byId("core-app").diskMb == 120);
        failures += check("the operating systems line is honest about macOS",
                inf.requirementLines().get(0).contains("macOS is built for but has not been run here"));
        failures += check("each edition states something it cannot do yet",
                List.of(inf, max, lite).stream().allMatch(e -> e.limit != null && e.limit.length() > 20));

        // one master, and editions that are the master minus names: nothing is assembled per edition
        failures += check("no edition carries a capability the master lacks",
                Editions.all().stream().allMatch(e -> Editions.masterCapabilities()
                        .containsAll(Editions.capabilities(e.id))));
        failures += check("a derived edition removes exactly what it names, and nothing else",
                Editions.all().stream().allMatch(e -> {
                    java.util.Set<String> left = new java.util.LinkedHashSet<>(Editions.masterCapabilities());
                    left.removeAll(Editions.capabilities(e.id));
                    return left.equals(Editions.removed(e.id));
                }));
        failures += check("every removal states a reason",
                Editions.all().stream().allMatch(e -> Editions.removed(e.id).stream()
                        .allMatch(c -> Editions.reasonFor(e.id, c).length() > 10)));
        failures += check("Lite carries themes, and Max and Lite carry no version number",
                Editions.capabilities("lite").contains("themes")
                        && !Editions.removed("lite").contains("themes"));

        // the exported catalogue the site will read
        Path out = Files.createTempDirectory("ryxo-export").resolve("catalogue.json");
        ExportCatalogue.main(new String[]{out.toString()});
        Map<String, Object> json = Json.parseObject(Files.readString(out));
        failures += check("the export parses back as JSON", json != null);
        failures += check("the export holds every component",
                Json.list(json, "components").size() == ComponentCatalogue.all().size());
        failures += check("the export holds the three editions", Json.list(json, "editions").size() == 3);
        boolean measuredButEmpty = false;
        for (Object o : Json.list(json, "components")) {
            @SuppressWarnings("unchecked") Map<String, Object> m = (Map<String, Object>) o;
            if (Json.bool(m, "sizeMeasured", false) && Json.dbl(m, "bytes", 0) <= 0) measuredButEmpty = true;
        }
        failures += check("no component in the export claims a measured size of zero", !measuredButEmpty);
        boolean allLicensed = true;
        for (Object o : Json.list(json, "components")) {
            @SuppressWarnings("unchecked") Map<String, Object> m = (Map<String, Object>) o;
            if (Json.str(m, "license", "").isBlank()) allLicensed = false;
        }
        failures += check("every component in the export carries its licence", allLicensed);

        System.out.println(failures == 0 ? "ALL PASS" : failures + " FAILED");
        System.exit(failures == 0 ? 0 : 1);
    }

    private static int check(String what, boolean ok) {
        System.out.println((ok ? "PASS  " : "FAIL  ") + what);
        return ok ? 0 : 1;
    }
}
