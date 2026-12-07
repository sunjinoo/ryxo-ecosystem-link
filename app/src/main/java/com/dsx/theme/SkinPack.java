package com.dsx.theme;

import com.dsx.core.Json;
import com.dsx.core.Log;

import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.zip.Deflater;
import java.util.zip.Inflater;

/**
 * The packed skin library: one binary file the application reads, instead of a folder of readable JSON.
 *
 * <p>Layout: the eight-byte magic "RYXSKIN\x01", a 32-bit format version, a 32-bit entry count, then one
 * length-prefixed record per entry, each record the entry's own fields deflated. The application is the only
 * thing that reads or writes it; a person who opens the file in an ordinary editor gets binary noise.
 *
 * <p>This is packaging, not protection. It is not encryption: there is no key, and anyone willing to reverse the
 * application can recover the entries. It stops casual reading and casual editing, which is what it is for.
 */
public final class SkinPack {

    private static final byte[] MAGIC = {'R', 'Y', 'X', 'S', 'K', 'I', 'N', 1};
    public static final int VERSION = 1;

    private SkinPack() { }

    /** Writes a library to the packed format. */
    public static byte[] pack(List<Theme> skins) {
        try {
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            DataOutputStream out = new DataOutputStream(bytes);
            out.write(MAGIC);
            out.writeInt(VERSION);
            out.writeInt(skins.size());
            for (Theme t : skins) {
                byte[] raw = Json.write(t.toMap()).getBytes(StandardCharsets.UTF_8);
                byte[] deflated = deflate(raw);
                out.writeInt(deflated.length);
                out.write(deflated);
            }
            out.flush();
            return bytes.toByteArray();
        } catch (Exception e) {
            throw new IllegalStateException("could not pack the skin library", e);
        }
    }

    /** Reads a packed library. Returns an empty list when the file is not a library this build understands. */
    public static List<Theme> unpack(byte[] data) {
        List<Theme> out = new ArrayList<>();
        if (data == null || data.length < MAGIC.length + 8) {
            Log.warn("skin library file is missing or too short");
            return out;
        }
        try (DataInputStream in = new DataInputStream(new ByteArrayInputStream(data))) {
            byte[] magic = new byte[MAGIC.length];
            in.readFully(magic);
            for (int i = 0; i < MAGIC.length; i++) {
                if (magic[i] != MAGIC[i]) {
                    Log.warn("skin library file is not in this build's format");
                    return out;
                }
            }
            int version = in.readInt();
            if (version != VERSION) {
                Log.warn("skin library format version " + version + " is not " + VERSION + "; this build cannot read it");
                return out;
            }
            int count = in.readInt();
            for (int i = 0; i < count; i++) {
                int len = in.readInt();
                byte[] deflated = new byte[len];
                in.readFully(deflated);
                String json = new String(inflate(deflated), StandardCharsets.UTF_8);
                Map<String, Object> m = Json.parseObject(json);
                out.add(Theme.fromMap(m));
            }
        } catch (Exception e) {
            Log.error("skin library could not be unpacked", e);
        }
        return out;
    }

    private static byte[] deflate(byte[] raw) {
        Deflater d = new Deflater(Deflater.BEST_COMPRESSION);
        d.setInput(raw);
        d.finish();
        ByteArrayOutputStream out = new ByteArrayOutputStream(Math.max(64, raw.length / 4));
        byte[] buf = new byte[8192];
        while (!d.finished()) {
            int n = d.deflate(buf);
            out.write(buf, 0, n);
        }
        d.end();
        return out.toByteArray();
    }

    private static byte[] inflate(byte[] packed) throws Exception {
        Inflater inf = new Inflater();
        inf.setInput(packed);
        ByteArrayOutputStream out = new ByteArrayOutputStream(Math.max(256, packed.length * 3));
        byte[] buf = new byte[8192];
        while (!inf.finished()) {
            int n = inf.inflate(buf);
            if (n == 0 && inf.needsInput()) break;
            out.write(buf, 0, n);
        }
        inf.end();
        return out.toByteArray();
    }
}
