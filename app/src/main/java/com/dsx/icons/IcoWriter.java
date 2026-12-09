package com.dsx.icons;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Writes a real multi-size Windows ICO file.
 *
 * <p>Small sizes are stored as uncompressed 32-bit DIB entries, which every Windows version and every shell
 * reads, and the largest size is stored as PNG, which Vista and later read and which keeps the file small.
 * This is the format a Windows shortcut actually uses, not a PNG renamed to .ico.
 */
public final class IcoWriter {

    /** The sizes an application icon should carry. */
    public static final int[] SIZES = {16, 24, 32, 48, 64, 128, 256};

    private IcoWriter() {
    }

    public static byte[] build(IconDesign design) throws IOException {
        List<byte[]> images = new ArrayList<>();
        List<Integer> sizes = new ArrayList<>();
        for (int size : SIZES) {
            BufferedImage img = design.render(size);
            boolean asPng = size >= 256;
            images.add(asPng ? png(img) : dib(img));
            sizes.add(size);
        }
        return assemble(sizes, images);
    }

    public static void write(IconDesign design, Path file) throws IOException {
        byte[] bytes = build(design);
        if (file.getParent() != null) Files.createDirectories(file.getParent());
        try (OutputStream out = Files.newOutputStream(file)) {
            out.write(bytes);
        }
    }

    private static byte[] assemble(List<Integer> sizes, List<byte[]> images) {
        int count = sizes.size();
        int header = 6 + count * 16;
        int total = header;
        for (byte[] b : images) total += b.length;

        ByteBuffer buf = ByteBuffer.allocate(total).order(ByteOrder.LITTLE_ENDIAN);
        buf.putShort((short) 0);   // reserved
        buf.putShort((short) 1);   // type: icon
        buf.putShort((short) count);

        int offset = header;
        for (int i = 0; i < count; i++) {
            int size = sizes.get(i);
            byte[] data = images.get(i);
            buf.put((byte) (size >= 256 ? 0 : size));  // 0 means 256 in this field
            buf.put((byte) (size >= 256 ? 0 : size));
            buf.put((byte) 0);      // palette entries
            buf.put((byte) 0);      // reserved
            buf.putShort((short) 1);   // colour planes
            buf.putShort((short) 32);  // bits per pixel
            buf.putInt(data.length);
            buf.putInt(offset);
            offset += data.length;
        }
        for (byte[] b : images) buf.put(b);
        return buf.array();
    }

    private static byte[] png(BufferedImage img) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(img, "png", out);
        return out.toByteArray();
    }

    /** 32-bit BGRA DIB with the 1-bit AND mask Windows expects after the colour data. */
    private static byte[] dib(BufferedImage img) {
        int w = img.getWidth();
        int h = img.getHeight();
        int xorBytes = w * h * 4;
        int maskRow = ((w + 31) / 32) * 4;
        int andBytes = maskRow * h;
        int size = 40 + xorBytes + andBytes;

        ByteBuffer buf = ByteBuffer.allocate(size).order(ByteOrder.LITTLE_ENDIAN);
        buf.putInt(40);              // header size
        buf.putInt(w);               // width
        buf.putInt(h * 2);           // height: colour + mask
        buf.putShort((short) 1);     // planes
        buf.putShort((short) 32);    // bits per pixel
        buf.putInt(0);               // no compression
        buf.putInt(xorBytes + andBytes);
        buf.putInt(0);               // x pixels per metre
        buf.putInt(0);               // y pixels per metre
        buf.putInt(0);               // colours used
        buf.putInt(0);               // important colours

        // bottom-up rows
        for (int y = h - 1; y >= 0; y--) {
            for (int x = 0; x < w; x++) {
                int argb = img.getRGB(x, y);
                int a = (argb >>> 24) & 0xFF;
                int r = (argb >> 16) & 0xFF;
                int g = (argb >> 8) & 0xFF;
                int b = argb & 0xFF;
                buf.put((byte) b);
                buf.put((byte) g);
                buf.put((byte) r);
                buf.put((byte) a);
            }
        }
        // AND mask: fully opaque; the alpha channel carries the transparency
        for (int i = 0; i < andBytes; i++) buf.put((byte) 0);
        return buf.array();
    }
}
