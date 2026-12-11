package com.dsx.tools;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import javafx.scene.image.PixelWriter;
import javafx.scene.image.WritableImage;

/**
 * The capture path copies a JavaFX snapshot into an AWT image. It used to move one pixel at a time, which is the same
 * picture but cost about seven seconds on a 4K frame on one core - and a 300-theme capture pays it 300 times per
 * resolution. This proves the block copy is pixel-for-pixel the old one, in both AWT types the capture writes, and that
 * the capture methods actually call it: a faster helper nothing calls would fix nothing.
 */
public final class BlockImageCopyTest {

    private static int failures = 0;

    public static void main(String[] args) throws Exception {
        WritableImage img = pattern(37, 23);

        failures += check("ARGB block copy equals the per-pixel copy",
                same(pixelByPixel(img, java.awt.image.BufferedImage.TYPE_INT_ARGB),
                        com.dsx.ui.DsxApp.toBufferedImage(img, java.awt.image.BufferedImage.TYPE_INT_ARGB)));
        failures += check("RGB block copy equals the per-pixel copy",
                same(pixelByPixel(img, java.awt.image.BufferedImage.TYPE_INT_RGB),
                        com.dsx.ui.DsxApp.toBufferedImage(img, java.awt.image.BufferedImage.TYPE_INT_RGB)));

        // A copy that returns an empty image is not equal to anything, so the equality above cannot be satisfied by
        // doing nothing. This says so out loud.
        java.awt.image.BufferedImage blank = new java.awt.image.BufferedImage(37, 23,
                java.awt.image.BufferedImage.TYPE_INT_ARGB);
        failures += check("an empty image is not accepted as equal",
                !same(blank, com.dsx.ui.DsxApp.toBufferedImage(img, java.awt.image.BufferedImage.TYPE_INT_ARGB)));

        // The call sites: both capture writers must go through the helper, and the per-pixel loop must be gone from
        // both of them.
        Path src = Path.of("app/src/main/java/com/dsx/ui/DsxApp.java");
        String body = Files.readString(src, StandardCharsets.UTF_8);
        failures += check("the PNG capture calls the block copy", between(body, "private static void writePng", "}")
                .contains("toBufferedImage("));
        failures += check("the JPEG capture calls the block copy", between(body, "testProperty(\"dsx.sweepJpg\"", "Files.deleteIfExists(png)")
                .contains("toBufferedImage("));
        failures += check("no per-pixel copy is left in the capture path", !body.contains("pr.getArgb("));
        String jpgBranch = between(body, "testProperty(\"dsx.sweepJpg\"", "Files.deleteIfExists(png)");
        failures += check("a render lands under its real name only after it is written",
                jpgBranch.contains(".jpg.part") && jpgBranch.contains("Files.move("));

        System.out.println(failures == 0 ? "ALL PASS" : failures + " FAILED");
        if (failures != 0) System.exit(1);
    }

    private static WritableImage pattern(int w, int h) {
        WritableImage img = new WritableImage(w, h);
        PixelWriter pw = img.getPixelWriter();
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int a = (x * 7 + y * 3) % 256;
                int r = (x * 11) % 256;
                int g = (y * 13) % 256;
                int b = (x * y) % 256;
                pw.setArgb(x, y, (a << 24) | (r << 16) | (g << 8) | b);
            }
        }
        return img;
    }

    private static java.awt.image.BufferedImage pixelByPixel(WritableImage img, int type) {
        int w = (int) img.getWidth();
        int h = (int) img.getHeight();
        java.awt.image.BufferedImage bi = new java.awt.image.BufferedImage(w, h, type);
        javafx.scene.image.PixelReader pr = img.getPixelReader();
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                bi.setRGB(x, y, pr.getArgb(x, y));
            }
        }
        return bi;
    }

    private static boolean same(java.awt.image.BufferedImage a, java.awt.image.BufferedImage b) {
        if (a.getWidth() != b.getWidth() || a.getHeight() != b.getHeight()) return false;
        for (int y = 0; y < a.getHeight(); y++) {
            for (int x = 0; x < a.getWidth(); x++) {
                if (a.getRGB(x, y) != b.getRGB(x, y)) return false;
            }
        }
        return true;
    }

    private static String between(String body, String from, String to) {
        int i = body.indexOf(from);
        if (i < 0) return "";
        int j = body.indexOf(to, i);
        return j < 0 ? body.substring(i) : body.substring(i, j);
    }

    private static int check(String what, boolean ok) {
        System.out.println((ok ? "PASS " : "FAIL ") + what);
        return ok ? 0 : 1;
    }
}
