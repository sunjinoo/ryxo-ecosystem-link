package com.dsx.tools;

import com.dsx.appskin.AppSkin;
import com.dsx.appskin.AppSkins;
import com.dsx.core.Json;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Build-time helper: prints the catalogue metadata of the twenty skins as JSON, read from the skins themselves. */
public final class SkinManifest {

    public static void main(String[] args) {
        List<Object> out = new ArrayList<>();
        for (AppSkin s : AppSkins.all()) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("number", s.number);
            m.put("id", s.id);
            m.put("name", s.name);
            m.put("nameAr", s.nameAr);
            m.put("tagline", s.tagline);
            m.put("description", s.description);
            m.put("cardStyle", s.cardStyle);
            m.put("navStyle", s.navStyle);
            m.put("headerStyle", s.headerStyle);
            m.put("heroStyle", s.heroStyle);
            m.put("visualIdentity", s.visualIdentity);
            m.put("appearanceModes", s.appearanceModes);
            m.put("requiredAssets", s.requiredAssets);
            m.put("optionalAssets", s.optionalAssets);
            m.put("dependencies", s.dependencies);
            m.put("compatibility", s.compatibility);
            m.put("installNote", s.installNote);
            m.put("packageBytes", s.packageBytes());
            m.put("packageSize", s.packageSize());
            m.put("darkByDefault", s.darkByDefault);
            m.put("hasVariant", s.hasVariant());
            m.put("accent", s.dark.accent);
            m.put("accent2", s.dark.accent2);
            m.put("bg", s.dark.bg);
            m.put("surface", s.dark.surface);
            m.put("text", s.dark.text);
            out.add(m);
        }
        System.out.println(Json.write(out));
    }

    private SkinManifest() { }
}
