package com.dsx.tools;

import com.dsx.icons.IconDesign;
import com.dsx.icons.IcoWriter;

import java.nio.file.Path;

/** Headless icon export: renders a design and writes a real multi-size ICO. Used for verification and by scripts. */
public final class MakeIcon {

    public static void main(String[] args) throws Exception {
        String out = args.length > 0 ? args[0] : "icon.ico";
        String glyph = args.length > 1 ? args[1] : "R";
        String top = args.length > 2 ? args[2] : "#4C6FFF";
        String bottom = args.length > 3 ? args[3] : "#8B3DFF";
        IconDesign d = IconDesign.of(top, bottom, glyph);
        IcoWriter.write(d, Path.of(out));
        System.out.println("wrote " + out + " (" + java.nio.file.Files.size(Path.of(out)) + " bytes, "
                + IcoWriter.SIZES.length + " sizes)");
    }
}
