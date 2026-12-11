#!/usr/bin/env python3
"""Proves the screenshot converter reproduces the colours that were on screen.

The converter reads an X image and writes a PNG, and the evidence package is built from those PNGs. It used to read
four bytes per pixel where the server writes three, which rotated the channels one byte per pixel: a flat background
came out as red/green/blue stripes and a button looked broken when it was not. This check draws three known flat
colours in a real window, captures the screen, decodes it with the same converter, and prints the hex it produced next
to the hex that was asked for. Any mismatch is a failure, so the converter cannot quietly regress.
"""
import os
import subprocess
import sys
import tempfile

COLOURS = [("#EE2242", 50), ("#1E90FF", 250), ("#F2F2F2", 450)]
JAVA_SRC = """
import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.stage.Stage;

public final class CaptureColours {
    public static void main(String[] a) {
        Platform.startup(() -> {
            HBox row = new HBox();
            for (String c : new String[]{"%s", "%s", "%s"}) {
                Region r = new Region();
                r.setPrefSize(200, 200);
                r.setStyle("-fx-background-color: " + c + ";");
                row.getChildren().add(r);
            }
            Stage s = new Stage();
            s.setScene(new Scene(row, 600, 200));
            s.setX(0); s.setY(0);
            s.show();
        });
    }
}
""" % tuple(c for c, _ in COLOURS)


def main():
    jh = os.environ.get("JH", "")
    cp = os.environ.get("CP", "")
    jfx = os.environ.get("JFX", "")
    if not jh or not cp:
        print("SKIP  capture colour check needs JH and CP in the environment, as tools/selftest.sh sets them")
        return 0
    tmp = tempfile.mkdtemp(prefix="capture-colours-")
    src = os.path.join(tmp, "CaptureColours.java")
    open(src, "w").write(JAVA_SRC)
    r = subprocess.run([os.path.join(jh, "bin", "javac"), "-cp", cp, "-d", tmp, src],
                       capture_output=True, text=True)
    if r.returncode != 0:
        print("FAIL  the colour window did not compile: " + r.stderr.strip()[:200])
        return 1
    xwd = os.path.join(tmp, "shot.xwd")
    runner = ("%s/bin/java -cp %s:%s -Djava.library.path=%s CaptureColours > %s/run.log 2>&1 & "
              "sleep 10; xwd -root -silent -out %s; kill %%1") % (jh, tmp, cp, jfx, tmp, xwd)
    subprocess.run(["xvfb-run", "-a", "-s", "-screen 0 800x600x24", "bash", "-c", runner],
                   capture_output=True, text=True, timeout=120)
    if not os.path.exists(xwd):
        print("FAIL  the screen was not captured")
        return 1
    sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
    import importlib.util
    spec = importlib.util.spec_from_file_location("xwd2png", os.path.join(os.path.dirname(os.path.abspath(__file__)), "xwd2png.py"))
    conv = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(conv)
    w, h, rows = conv.read(xwd)
    fail = 0
    for expected, x in COLOURS:
        row = rows[100]
        got = "#%02x%02x%02x" % (row[x * 3], row[x * 3 + 1], row[x * 3 + 2])
        ok = got.lower() == expected.lower()
        print("%s  on screen %s, converter produced %s" % ("PASS" if ok else "FAIL", expected, got))
        if not ok:
            fail += 1
    print("CAPTURE COLOURS: " + ("every known colour survives the converter" if fail == 0 else "%d colour(s) wrong" % fail))
    return 0 if fail == 0 else 1


if __name__ == "__main__":
    sys.exit(main())
