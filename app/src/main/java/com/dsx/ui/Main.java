package com.dsx.ui;

/** Plain launcher: keeps JavaFX off the module path requirement so a fat jar or a classpath runtime works. */
public final class Main {
    public static void main(String[] args) {
        DsxApp.main(args);
    }
}
