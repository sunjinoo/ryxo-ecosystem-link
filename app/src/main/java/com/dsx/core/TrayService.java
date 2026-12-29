package com.dsx.core;

import com.dsx.i18n.T;

import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.event.ActionListener;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.InputStream;

/**
 * Real system tray presence through AWT's SystemTray, which is the only tray API the JDK exposes and which is
 * backed by the native notification area on Windows and the StatusNotifier/AppIndicator host on Linux.
 *
 * The icon is the product's own: /branding/ryxo-32.png out of the jar, the same asset the window and the shortcuts
 * use, scaled by the shell. The drawn prism is only a fallback for a copy of the build whose branding folder is
 * missing, so the tray never shows an invented mark when the real one is there.
 *
 * One icon, registered once: install() returns the existing icon rather than adding a second, and the success line
 * names the pid and the asset, so a log can never again be read as "registered twice".
 *
 * When the desktop has no tray host, available() is false and the caller must say so instead of pretending.
 */
public final class TrayService {
    /** One entry the app wants in the tray menu: a label it has already translated, and what it does. */
    public static final class Item {
        public final String label;
        public final Runnable action;
        public Item(String label, Runnable action) { this.label = label; this.action = action; }
    }

    private static final java.util.List<Item> extraItems = new java.util.ArrayList<>();

    /** Adds a menu entry. Called before install(); the icon builds its menu from this list. */
    public static void addMenuItem(String label, Runnable action) {
        if (label == null || label.isBlank() || action == null) return;
        extraItems.add(new Item(label, action));
    }

    public static void clearMenuItems() { extraItems.clear(); }

    private SystemTray tray;
    private TrayIcon icon;
    private String status = "not installed";
    private String tooltipText = "";
    private String iconSource = "";

    public boolean available() {
        try {
            return SystemTray.isSupported();
        } catch (Throwable t) {
            return false;
        }
    }

    public String status() { return status; }

    /** The tooltip the icon was actually given, so it can be checked instead of assumed. */
    public String tooltip() { return tooltipText; }

    /** Where the icon image came from: the branding asset, or the drawn fallback. */
    public String iconSource() { return iconSource; }

    /** Installs the tray icon. Returns false when the platform has no tray host, with status() saying why. */
    public synchronized boolean install(String tooltip, Runnable onOpen, Runnable onQuit) {
        if (icon != null) return true;
        // A test switch, off by default and reachable only from the environment, so the path where the notification area
        // fails after the window has hidden can be produced on demand. Without it the only way to make the install fail
        // was to delete this class, which stopped the app before the window and tested nothing.
        String forceFail = System.getenv("RYXO_TRAY_FAIL");
        if (forceFail != null && !forceFail.isEmpty() && !"0".equals(forceFail)) {
            status = "tray install refused by RYXO_TRAY_FAIL=" + forceFail + " (test switch)";
            Log.warn("tray: " + status);
            return false;
        }
        if (!available()) {
            status = "no system tray on this desktop";
            Log.warn("tray: " + status + " (" + PlatformInfo.describe() + ")");
            return false;
        }
        try {
            tray = SystemTray.getSystemTray();
            Dimension d = tray.getTrayIconSize();
            int size = Math.max(16, Math.min(64, Math.max(d.width, d.height)));
            Image image = brandImage(size);
            tooltipText = tooltip;
            icon = new TrayIcon(image, tooltip, buildMenu(onOpen, onQuit));
            icon.setImageAutoSize(true);
            icon.setToolTip(tooltip);
            ActionListener open = e -> onOpen.run();
            icon.addActionListener(open);
            tray.add(icon);
            // The tooltip is applied again once the icon has a peer. The hover probe on Windows found the icon in the
            // notification area and no tooltip window over it, so the value the peer really holds is now read back and
            // written to the log rather than assumed from the constructor call.
            icon.setToolTip(tooltip);
            tooltipText = String.valueOf(icon.getToolTip());
            status = "active, " + size + " px icon, " + iconSource;
            // One line, and it names the process and the asset: two of these in a log now means two processes, and the
            // line no longer claims that a visible icon exists, only that this process registered one.
            Log.info("tray icon registered: pid " + ProcessHandle.current().pid() + ", " + size + " px from "
                    + iconSource + ", tooltip \"" + tooltipText + "\", read back from the icon");
            return true;
        } catch (Throwable t) {
            icon = null;
            status = "tray install failed: " + t.getClass().getSimpleName() + " " + String.valueOf(t.getMessage());
            Log.error("tray install failed", t);
            return false;
        }
    }

    /**
     * A real notification-area balloon, so a person who has just closed the window is told what happened on the desktop
     * rather than inside the window they just lost. The app's own notification list is not visible from there.
     *
     * @return whether the shell accepted it, so the caller can log the truth instead of assuming it was seen.
     */
    public synchronized boolean notify(String title, String text) {
        if (icon == null) {
            Log.info("tray: no icon, so no balloon was raised for: " + title);
            return false;
        }
        try {
            icon.displayMessage(title, text, TrayIcon.MessageType.INFO);
            Log.info("tray: balloon raised - " + title + " / " + text);
            return true;
        } catch (Throwable t) {
            Log.warn("tray: the balloon could not be raised: " + t.getClass().getSimpleName());
            return false;
        }
    }

    private PopupMenu buildMenu(Runnable onOpen, Runnable onQuit) {
        PopupMenu m = new PopupMenu();
        MenuItem open = new MenuItem(T.t("Open RYXO"));
        open.addActionListener(e -> onOpen.run());
        // The third item is the deliberate quit, and it says what happens to the machine: the wallpaper goes back and
        // the dock and the widgets come off the desktop. A quit that left the desktop themed would be a quit that did
        // not do what its name said.
        MenuItem quit = new MenuItem(T.t("Exit - restore the Windows desktop"));
        quit.addActionListener(e -> onQuit.run());
        m.add(open);
        if (!extraItems.isEmpty()) {
            m.addSeparator();
            for (Item it : extraItems) {
                MenuItem mi = new MenuItem(it.label);
                mi.addActionListener(e -> {
                    try {
                        it.action.run();
                    } catch (RuntimeException ex) {
                        Log.warn("tray: menu item '" + it.label + "' failed: " + Log.describe(ex));
                    }
                });
                m.add(mi);
            }
        }
        m.addSeparator();
        m.add(quit);
        return m;
    }

    public synchronized void remove() {
        try {
            if (tray != null && icon != null) tray.remove(icon);
        } catch (Throwable ignored) {
        }
        icon = null;
        tray = null;
        status = "removed";
        tooltipText = "";
    }

    /**
     * The product's own icon at (or above) the size the shell asks for, so the notification area shows the same mark
     * as the window, the shortcut and the installer. Falls back to the drawn prism only when the asset is absent.
     */
    private Image brandImage(int size) {
        int pick = size <= 16 ? 16 : size <= 24 ? 24 : size <= 32 ? 32 : size <= 48 ? 48 : 64;
        String path = "/branding/ryxo-" + pick + ".png";
        try (InputStream in = TrayService.class.getResourceAsStream(path)) {
            if (in != null) {
                BufferedImage b = ImageIO.read(in);
                if (b != null) {
                    iconSource = "branding/ryxo-" + pick + ".png";
                    return b;
                }
            }
        } catch (Throwable t) {
            Log.warn("tray: the branding icon could not be read (" + t.getClass().getSimpleName() + "), using the drawn mark");
        }
        iconSource = "drawn mark (branding asset missing)";
        Log.warn("tray: " + path + " is not in this copy of the build, using the drawn mark");
        return iconImage(size);
    }

    /** The prism mark from the icon set, drawn at the requested size with a transparent background. */
    public static BufferedImage iconImage(int size) {
        BufferedImage img = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        double s = size;
        double pad = s * 0.10;
        double top = pad + s * 0.04;
        double bottom = s - pad - s * 0.02;

        Path2D left = new Path2D.Double();
        left.moveTo(s / 2.0, top);
        left.lineTo(pad, bottom);
        left.lineTo(s / 2.0, bottom);
        left.closePath();
        Path2D right = new Path2D.Double();
        right.moveTo(s / 2.0, top);
        right.lineTo(s - pad, bottom);
        right.lineTo(s / 2.0, bottom);
        right.closePath();

        g.setPaint(new GradientPaint(0f, (float) top, new Color(0x7C, 0x5C, 0xFF), 0f, (float) bottom, new Color(0x3B, 0x27, 0xA8)));
        g.fill(left);
        g.setPaint(new GradientPaint(0f, (float) top, new Color(0xC9, 0xAE, 0xFF), 0f, (float) bottom, new Color(0x6E, 0x4B, 0xE0)));
        g.fill(right);
        // the bright internal edge is what keeps the shape readable when the shell scales it down
        g.setColor(new Color(0xF2, 0xEC, 0xFF));
        g.setStroke(new BasicStroke((float) Math.max(1.0, s * 0.055), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.drawLine((int) Math.round(s / 2.0), (int) Math.round(top), (int) Math.round(s / 2.0), (int) Math.round(bottom));
        g.dispose();
        return img;
    }

    /** Verification helper: writes the tray icon at the given size so it can be inspected as a real file. */
    public static void main(String[] args) throws Exception {
        int size = args.length > 1 ? Integer.parseInt(args[1]) : 32;
        File out = new File(args.length > 0 ? args[0] : "tray.png");
        ImageIO.write(iconImage(size), "png", out);
        System.out.println("wrote " + out.getAbsolutePath() + " " + size + "x" + size);
        System.out.println("tray supported on this JVM/desktop: " + SystemTray.isSupported());
    }
}
