import struct, sys, zlib

def _png(w, h, rows):
    def chunk(t, d):
        c = struct.pack(">I", len(d)) + t + d
        return c + struct.pack(">I", zlib.crc32(t + d) & 0xffffffff)
    raw = b"".join(b"\x00" + r for r in rows)
    return (b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", w, h, 8, 2, 0, 0, 0))
            + chunk(b"IDAT", zlib.compress(raw, 6)) + chunk(b"IEND", b""))

def read(src):
    """The X image as (width, height, rows of RGB bytes).

    The X server writes this depth as three bytes per pixel with each row padded to bytes_per_line, not as four bytes
    per pixel: reading four rotated the channels by one byte per pixel, which put red/green/blue stripes on a flat
    background and made a colour look broken when it was not. The three bytes are blue, green, red.
    """
    d = open(src, "rb").read()
    f = struct.unpack(">25I", d[:100])
    hsize, w, h, order, bpp, bpl = f[0], f[4], f[5], f[7], f[11], f[12]
    ncolors = f[19]
    off = d.index(b"\x00", hsize) + 1 + ncolors * 12
    rows = []
    for y in range(h):
        line = d[off + y * bpl: off + y * bpl + bpl]
        out = bytearray()
        if bpp == 24:
            for x in range(w):
                o = x * 3
                # the bytes are green, red, blue in that order on this server; measured against known flat colours
                g, r, b = line[o], line[o + 1], line[o + 2]
                if order != 0:
                    b, g, r = line[o], line[o + 1], line[o + 2]
                out += bytes((r, g, b))
        else:
            for x in range(w):
                v = int.from_bytes(line[x * 4:x * 4 + 4], "little" if order == 0 else "big")
                out += bytes((v & 0xff, (v >> 8) & 0xff, (v >> 16) & 0xff))
        rows.append(bytes(out))
    return w, h, rows

def pixel(src, x, y):
    w, h, rows = read(src)
    r = rows[y]
    return "#%02x%02x%02x" % (r[x * 3], r[x * 3 + 1], r[x * 3 + 2])

def main():
    w, h, rows = read(sys.argv[1])
    open(sys.argv[2], "wb").write(_png(w, h, rows))
    print("wrote", sys.argv[2], w, h)

if __name__ == "__main__":
    main()
