package com.dsx.ui.components;

import com.dsx.core.BundleAssets;
import javafx.geometry.Rectangle2D;
import javafx.scene.Node;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;

import java.net.URL;
import java.nio.file.Path;

/**
 * A real capture of the running application with a skin applied, shown at a given size.
 *
 * <p>Two sets of captures ship with this build and this is the one place both are read. The twenty built-in
 * application skins carry seven views each, stored in the jar as {@code /previews/<id>-<view>.jpg}. The Theme engine
 * library carries one whole-window capture for the skins that have one, stored in the package's own assets folder as
 * {@code skins/<id>.jpg} and resolved through {@link BundleAssets} like every other bundled asset.
 *
 * <p>Every capture is a 1280x800 frame of the real window. The box asked for is filled by cropping the top of that
 * frame, which is where the interface is: a 370 px wide card would otherwise squash a whole window into a strip. When
 * the box has the frame's own shape nothing is cropped, so a 940x587.5 box shows the whole window unchanged.
 *
 * <p>A skin with no capture returns null, and the caller draws nothing. That is deliberate: no placeholder, no empty
 * frame, nothing that reads as a failure.
 */
public final class SkinCapture {

    private static final int FRAME_W = 1280;
    private static final int FRAME_H = 800;

    private SkinCapture() {
    }

    /** A built-in application skin's capture for one of its seven views, or null when this build has none. */
    public static Node builtIn(String id, String view, double w, double h) {
        if (id == null || id.isEmpty() || view == null || view.isEmpty()) return null;
        if (w <= 0 || h <= 0) return null;
        try {
            URL url = SkinCapture.class.getResource("/previews/" + id + "-" + view + ".jpg");
            if (url == null) return null;
            return crop(new Image(url.toExternalForm(), FRAME_W, FRAME_H, true, true, false), w, h);
        } catch (Throwable t) {
            return null;
        }
    }

    /** A Theme engine library skin's whole-window capture, or null when this package carries none for it. */
    public static Node library(String id, double w, double h) {
        if (id == null || id.isEmpty()) return null;
        if (w <= 0 || h <= 0) return null;
        try {
            Path path = BundleAssets.file("skins/" + id + ".jpg");
            if (path == null) return null;
            Image image = new Image(path.toUri().toString(), FRAME_W, FRAME_H, true, true, false);
            if (image.isError() || image.getWidth() <= 0) return null;
            return crop(image, w, h);
        } catch (Throwable t) {
            return null;
        }
    }

    /** The top of the frame, sized to the box: no crop at all when the box already has the frame's shape. */
    private static Node crop(Image image, double w, double h) {
        ImageView view = new ImageView(image);
        double viewH = Math.min(FRAME_H, FRAME_W * h / w);
        view.setViewport(new Rectangle2D(0, 0, FRAME_W, viewH));
        view.setFitWidth(w);
        view.setFitHeight(h);
        view.setPreserveRatio(false);
        view.setSmooth(true);
        return view;
    }
}
