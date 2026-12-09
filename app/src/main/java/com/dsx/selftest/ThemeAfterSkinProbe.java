package com.dsx.selftest;

import com.dsx.appskin.AppSkinEngine;
import com.dsx.appskin.AppSkins;
import com.dsx.theme.ThemeEngine;
import com.dsx.theme.Themes;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;

/**
 * Measures what the scene's stylesheet list holds when a theme is applied on top of an applied skin.
 *
 * <p>This is the second half of the ownership question: ThemeEngine.attach replaces the whole list with the app
 * stylesheet and the theme's, so a theme applied at runtime may drop the skin's sheet. The probe prints the list at
 * each step instead of arguing about it. Not part of the application: this class is a harness and the jar build leaves
 * the harness package out.
 */
public final class ThemeAfterSkinProbe extends Application {

    @Override
    public void start(Stage stage) {
        try {
            Scene scene = new Scene(new StackPane(), 400, 300);
            ThemeEngine themes = new ThemeEngine();
            AppSkinEngine skins = new AppSkinEngine();
            themes.register(scene);
            skins.register(scene);
            System.out.println("start      : " + scene.getStylesheets());
            skins.apply(AppSkins.defaultSkin(), true);
            System.out.println("after skin : " + scene.getStylesheets());
            themes.apply(Themes.byId("arctic-white"));
            System.out.println("theme      : arctic-white applied");
            System.out.println("after theme: " + scene.getStylesheets());
        } catch (Throwable t) {
            System.out.println("PROBE FAILED: " + t);
            t.printStackTrace(System.out);
        } finally {
            Platform.exit();
        }
    }

    public static void main(String[] args) {
        launch(args);
    }
}
