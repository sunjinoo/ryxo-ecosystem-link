package com.dsx.components;

import com.dsx.support.EditionTest;

import com.dsx.core.Json;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * One master build, and editions that are the master with capabilities removed.
 *
 * <p>The master's capability list is written once, in editions.json. An edition is that list minus the names it
 * removes, computed here and nowhere else, so nothing can add a capability to a lower edition: a capability the
 * master does not carry cannot appear in Max or Lite, and the check in EditionTest proves it every run.
 */
public final class Editions {

    private Editions() {
    }

    private static Map<String, Object> root;
    private static List<Object> raw;
    private static Map<String, Object> master;
    private static Map<String, Object> capComponents;

    private static synchronized void load() {
        if (root != null) return;
        try (InputStream in = Editions.class.getResourceAsStream("/editions.json")) {
            if (in == null) throw new IllegalStateException("editions.json is not in this build");
            root = Json.parseObject(new String(in.readAllBytes(), StandardCharsets.UTF_8));
        } catch (java.io.IOException e) {
            throw new IllegalStateException("could not read editions.json", e);
        }
        raw = Json.list(root, "editions");
        capComponents = Json.obj(root, "capability_components");
        for (Object o : raw) {
            Map<String, Object> m = asMap(o);
            if (Json.bool(m, "master", false)) master = m;
        }
        if (master == null) throw new IllegalStateException("editions.json names no master edition");
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> asMap(Object o) {
        return (Map<String, Object>) o;
    }

    private static Map<String, Object> raw(String id) {
        load();
        for (Object o : raw) {
            Map<String, Object> m = asMap(o);
            if (id != null && id.equals(Json.str(m, "id", ""))) return m;
        }
        return null;
    }

    private static List<Object> strings(Map<String, Object> m, String key) {
        List<Object> l = m == null ? null : Json.list(m, key);
        return l == null ? List.of() : l;
    }

    public static String masterId() {
        load();
        return Json.str(master, "id", "infinity");
    }

    /** Every capability the build can carry. This is the only place the list is written. */
    public static Set<String> masterCapabilities() {
        load();
        Set<String> out = new LinkedHashSet<>();
        for (Object o : strings(master, "includes")) out.add(String.valueOf(o));
        return out;
    }

    /** What an edition carries: the master's list minus the names that edition removes. Nothing is ever added. */
    public static Set<String> capabilities(String editionId) {
        Map<String, Object> m = raw(editionId);
        Set<String> out = new LinkedHashSet<>(masterCapabilities());
        for (Object o : strings(m, "removes")) out.remove(String.valueOf(o));
        return out;
    }

    public static Set<String> removed(String editionId) {
        Set<String> out = new LinkedHashSet<>();
        for (Object o : strings(raw(editionId), "removes")) out.add(String.valueOf(o));
        return out;
    }

    public static String reasonFor(String editionId, String capability) {
        Map<String, Object> r = Json.obj(raw(editionId), "reasons");
        return r == null ? "" : Json.str(r, capability, "");
    }

    /** The edition this build runs as. One build ships, so it runs as the master until an edition build is cut. */
    private static volatile String active;

    public static String activeId() {
        if (active != null) return active;
        String baked = bakedEdition();
        return baked.isEmpty() ? masterId() : baked;
    }

    /** The edition this build was cut as, baked into the jar by build.sh. Empty for a master build. */
    public static String bakedEdition() {
        try (InputStream in = Editions.class.getResourceAsStream("/edition.txt")) {
            if (in == null) return "";
            String id = new String(in.readAllBytes(), StandardCharsets.UTF_8).trim();
            return raw(id) == null ? "" : id;
        } catch (java.io.IOException e) {
            return "";
        }
    }

    public static void setActive(String id) {
        if (raw(id) != null) active = id;
    }

    /** The name of the edition this build runs as, for the sidebar and the about page. */
    public static String activeName() {
        Map<String, Object> m = raw(activeId());
        return m == null ? "RYXO" : Json.str(m, "name", activeId());
    }

    public static boolean has(String capability) {
        return capabilities(activeId()).contains(capability);
    }

    private static Edition build(Map<String, Object> m) {
        String id = Json.str(m, "id", "");
        Set<String> comps = new LinkedHashSet<>();
        for (String cap : capabilities(id)) {
            if (ComponentCatalogue.byId(cap) != null) comps.add(cap);
            String mapped = capComponents == null ? null : Json.str(capComponents, cap, "");
            if (mapped != null && !mapped.isEmpty()) comps.add(mapped);
        }
        List<String> features = new ArrayList<>();
        for (Object o : strings(m, "features")) features.add(String.valueOf(o));
        return new Edition(id, Json.str(m, "name", id), Json.str(m, "tagline", ""),
                Json.str(m, "description", ""), features, Json.str(m, "limit", ""), new ArrayList<>(comps));
    }

    public static Edition infinity() {
        return build(raw(masterId()));
    }

    public static Edition max() {
        return build(raw("max"));
    }

    public static Edition lite() {
        return build(raw("lite"));
    }

    /** Presentation order, as the owner set it: Infinity first, then Max, then Lite. */
    public static List<Edition> all() {
        load();
        List<Edition> out = new ArrayList<>();
        for (Object o : raw) out.add(build(asMap(o)));
        return out;
    }

    public static Edition byId(String id) {
        Map<String, Object> m = raw(id);
        return m == null ? null : build(m);
    }
}
