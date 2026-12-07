package com.dsx.theme;

import com.dsx.core.Json;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Build-time tool: turns the authored library JSON into the packed library the application reads. */
public final class SkinPackMain {

    private SkinPackMain() { }

    public static void main(String[] args) throws Exception {
        if (args.length < 2) {
            System.out.println("usage: SkinPackMain <library.json> <library.rsk>");
            return;
        }
        String json = new String(Files.readAllBytes(Path.of(args[0])), StandardCharsets.UTF_8);
        Map<String, Object> root = Json.parseObject(json);
        List<Theme> skins = new ArrayList<>();
        for (Object o : Json.list(root, "skins")) {
            @SuppressWarnings("unchecked") Map<String, Object> m = (Map<String, Object>) o;
            skins.add(Theme.fromMap(m));
        }
        byte[] packed = SkinPack.pack(skins);
        Files.write(Path.of(args[1]), packed);
        List<Theme> back = SkinPack.unpack(packed);
        System.out.println("packed " + skins.size() + " entries into " + packed.length + " bytes; "
                + back.size() + " read back");
        if (back.size() != skins.size()) throw new IllegalStateException("round trip lost entries");
        for (int i = 0; i < skins.size(); i++) {
            if (!skins.get(i).id.equals(back.get(i).id) || !skins.get(i).name.equals(back.get(i).name)) {
                throw new IllegalStateException("round trip mismatch at " + i);
            }
        }
        System.out.println("round trip verified: ids and names identical for all entries");
    }
}
