package com.dsx.core;

/**
 * The one place this build's version is written down.
 *
 * <p>Everything that names a version - the window, the package installer, the build record check and the audit tag -
 * reads this constant. It used to be two literals, {@code DsxApp.VERSION} "2.0.0" and {@code BundleInstaller.APP_VERSION}
 * "2.0.0.1", so a package and the record cut from the app could disagree about which build this is.
 */
public final class AppVersion {

    public static final String VERSION = "2.0.0";

    private AppVersion() {
    }
}
