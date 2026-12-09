package com.dsx.tools;

import javafx.application.Platform;
import javafx.stage.Screen;

/** Prints the screens JavaFX sees: used to find out whether this machine can even show a second monitor. */
public final class ScreenInfo {
    public static void main(String[] args) {
        Platform.startup(() -> {
            int i = 0;
            for (Screen s : Screen.getScreens()) {
                System.out.println("screen " + (i++) + " visual=" + s.getVisualBounds() + " full=" + s.getBounds()
                        + " dpi=" + Math.round(s.getDpi()));
            }
            System.out.println("count=" + Screen.getScreens().size() + " primary=" + Screen.getPrimary().getVisualBounds());
            Platform.exit();
        });
    }
}
