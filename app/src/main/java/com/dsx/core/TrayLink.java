package com.dsx.core;

import java.lang.reflect.Method;

/**
 * The notification-area service, reached by name instead of by type.
 *
 * <p>A copy of this build whose {@code com/dsx/core/TrayService.class} is missing used to stop before the window: the
 * app held the class in a field initialiser, so loading the window class itself failed, no log was written and the
 * launcher could only report that the app had exited. That is the same family of defect as the missing optional page
 * class. The tray is optional: when the class is absent or unusable, this link says so, the window opens, and closing
 * it ends the app exactly as the honest wording in Settings describes.</p>
 *
 * <p>Every call swallows what it cannot do and returns a value that describes it, so a tray fault can never reach the
 * startup path or the close path as an exception.</p>
 */
public final class TrayLink {

    private static final String CLASS = "com.dsx.core.TrayService";

    private final Object service;
    private final Method install, remove, status, tooltip, available, iconSource, notify;
    private final String problem;

    private TrayLink(Object service, Method install, Method remove, Method status, Method tooltip,
                     Method available, Method iconSource, Method notify, String problem) {
        this.service = service;
        this.install = install;
        this.remove = remove;
        this.status = status;
        this.tooltip = tooltip;
        this.available = available;
        this.iconSource = iconSource;
        this.notify = notify;
        this.problem = problem;
    }

    /** A link to the service, or a link that carries the reason it could not be made. Never throws, never returns null. */
    public static TrayLink create() {
        try {
            Class<?> c = Class.forName(CLASS);
            Object o = c.getDeclaredConstructor().newInstance();
            return new TrayLink(o,
                    c.getMethod("install", String.class, Runnable.class, Runnable.class),
                    c.getMethod("remove"),
                    c.getMethod("status"),
                    c.getMethod("tooltip"),
                    c.getMethod("available"),
                    c.getMethod("iconSource"),
                    c.getMethod("notify", String.class, String.class),
                    "");
        } catch (Throwable t) {
            String why = t.getClass().getSimpleName() + (t.getMessage() == null ? "" : " " + t.getMessage());
            Log.warn("tray: the notification-area class is not usable in this copy (" + why + "); "
                    + "the window opens and closing it ends the app");
            return new TrayLink(null, null, null, null, null, null, null, null, why);
        }
    }

    /** Whether this desktop has a notification area at all. False when the service is missing. */
    public static boolean availableHere() {
        TrayLink link = create();
        return link.available();
    }

    public boolean available() {
        if (service == null) return false;
        try {
            return Boolean.TRUE.equals(available.invoke(service));
        } catch (Throwable t) {
            return false;
        }
    }

    public String status() {
        if (service == null) return "no notification area service in this copy: " + problem;
        try {
            return String.valueOf(status.invoke(service));
        } catch (Throwable t) {
            return "tray status failed: " + t.getClass().getSimpleName();
        }
    }

    public String tooltip() {
        if (service == null) return "";
        try {
            return String.valueOf(tooltip.invoke(service));
        } catch (Throwable t) {
            return "";
        }
    }

    public String iconSource() {
        if (service == null) return "";
        try {
            return String.valueOf(iconSource.invoke(service));
        } catch (Throwable t) {
            return "";
        }
    }

    /** Installs the icon. False, with status() saying why, when the service is missing or the install failed. */
    public boolean install(String tooltipText, Runnable onOpen, Runnable onQuit) {
        if (service == null) return false;
        try {
            return Boolean.TRUE.equals(install.invoke(service, tooltipText, onOpen, onQuit));
        } catch (Throwable t) {
            Log.warn("tray: the icon could not be installed (" + t.getClass().getSimpleName() + ")");
            return false;
        }
    }

    /** A real notification-area balloon. False, with a line in the log, when there is no icon to raise it from. */
    public boolean notify(String title, String text) {
        if (service == null || notify == null) return false;
        try {
            return Boolean.TRUE.equals(notify.invoke(service, title, text));
        } catch (Throwable t) {
            Log.warn("tray: the balloon could not be raised (" + t.getClass().getSimpleName() + ")");
            return false;
        }
    }

    public void remove() {
        if (service == null) return;
        try {
            remove.invoke(service);
        } catch (Throwable t) {
            Log.warn("tray: the icon could not be removed (" + t.getClass().getSimpleName() + ")");
        }
    }
}
