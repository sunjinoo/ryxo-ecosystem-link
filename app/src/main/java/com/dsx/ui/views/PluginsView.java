package com.dsx.ui.views;

import com.dsx.i18n.T;

import com.dsx.plugins.PluginManager;
import com.dsx.ui.AppContext;
import com.dsx.ui.Shell;
import com.dsx.ui.View;
import com.dsx.ui.components.Card;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.*;

import java.util.List;

/** Plugin manager: scan, review permissions, approve, enable, remove. Nothing runs before approval. */
public final class PluginsView implements View {
    private final AppContext ctx;
    private final Shell shell;
    private final ScrollPane root = new ScrollPane();
    private final VBox content = new VBox(14);
    private final VBox list = new VBox(8);
    private boolean built;

    public PluginsView(AppContext ctx, Shell shell) {
        this.ctx = ctx;
        this.shell = shell;
        root.setFitToWidth(true);
        content.setPadding(new Insets(18, 20, 26, 20));
        root.setContent(content);
    }

    @Override public String id() { return "plugins"; }
    @Override public String title() { return "Plugins"; }
    @Override public Node node() { return root; }

    @Override
    public void onShow() {
        if (!built) build();
        refresh();
    }

    private void build() {
        built = true;
        VBox titles = new VBox(2);
        Label t = new Label(T.t("Plugins"));
        t.getStyleClass().add("section-title");
        Label sub = new Label(T.t("A plugin is a folder with plugin.json and its jars. Nothing executes until you have seen what it asks for and approved it."));
        sub.getStyleClass().add("section-sub");
        sub.setWrapText(true);
        titles.getChildren().addAll(t, sub);

        Card host = new Card(T.t("INSTALLED PLUGINS")).withAccentBar();
        Button rescan = new Button(T.t("Rescan folder"));
        rescan.getStyleClass().add("ghost-button");
        rescan.setOnAction(e -> refresh());
        Button open = new Button(T.t("Open plugins folder"));
        open.getStyleClass().add("ghost-button");
        open.setOnAction(e -> openFolder());
        HBox actions = new HBox(8, rescan, open);
        host.headerRight(actions);
        host.setBody(list);

        Card sdk = new Card(T.t("DEVELOPER NOTES")).withAccentBar();
        VBox sdkBox = new VBox(5);
        for (String line : new String[]{
                "Implement com.dsx.plugins.PluginApi: id, name, version, description, permissions, init, panel.",
                "plugin.json keys: id, name, version, description, mainClass, permissions, jars.",
                "Permissions a plugin can declare today: metrics.read, notifications.write, settings.write, files.read.",
                "A plugin runs in its own class loader. The host gives it no elevation and no extra process or network rights.",
                "Safe mode disables every plugin regardless of approval.",
                "Sample plugins live in sdk/samples in the project."
        }) {
            Label l = new Label("- " + line);
            l.getStyleClass().add("metric-note");
            l.setWrapText(true);
            sdkBox.getChildren().add(l);
        }
        sdk.setBody(sdkBox);

        content.getChildren().addAll(titles, host, sdk);
    }

    private void openFolder() {
        try {
            if (java.awt.Desktop.isDesktopSupported()) java.awt.Desktop.getDesktop().open(ctx.plugins.pluginsDir().toFile());
            else ctx.notifications.warn("Cannot open folder", ctx.plugins.pluginsDir().toString());
        } catch (Exception ex) {
            ctx.notifications.warn("Cannot open folder", ctx.plugins.pluginsDir().toString());
        }
    }

    private void refresh() {
        list.getChildren().clear();
        List<PluginManager.Installed> plugins = ctx.plugins.scan();
        if (plugins.isEmpty()) {
            Label l = new Label("No plugins installed. Drop a plugin folder into " + ctx.plugins.pluginsDir() + " and press Rescan.");
            l.getStyleClass().add("metric-note");
            l.setWrapText(true);
            list.getChildren().add(l);
            return;
        }
        for (PluginManager.Installed p : plugins) {
            VBox box = new VBox(6);
            box.getStyleClass().add("hero");
            box.setPadding(new Insets(12));

            HBox head = new HBox(10);
            head.setAlignment(Pos.CENTER_LEFT);
            Label name = new Label(p.name + "  " + p.version);
            name.getStyleClass().add("metric-small");
            Label state = new Label(p.loaded ? "LOADED" : (p.approved(ctx.settings) ? "APPROVED" : "NEEDS APPROVAL"));
            state.getStyleClass().addAll("badge", p.loaded ? "badge-ok" : (p.approved(ctx.settings) ? "badge-info" : "badge-warn"));
            state.setMinWidth(Region.USE_PREF_SIZE);
            head.getChildren().addAll(name, state);

            Label desc = new Label(p.description);
            desc.getStyleClass().add("metric-note");
            desc.setWrapText(true);

            Label perms = new Label(T.t("Permissions: ") + (p.permissions.isEmpty() ? "none declared" : String.join(", ", p.permissions)));
            perms.getStyleClass().add("metric-note");
            perms.setWrapText(true);

            HBox buttons = new HBox(8);
            if (!p.approved(ctx.settings)) {
                Button approve = new Button(T.t("Review and approve"));
                approve.getStyleClass().add("primary-button");
                approve.setOnAction(e -> {
                    Alert a = new Alert(Alert.AlertType.CONFIRMATION,
                            p.name + " " + p.version + " asks for:\n\n"
                                    + (p.permissions.isEmpty() ? "no permissions" : String.join("\n", p.permissions))
                                    + "\n\nApproving allows this code to run inside DESKTOP STUDIO X. Only approve plugins you trust.",
                            ButtonType.CANCEL, ButtonType.OK);
                    a.initOwner(shell.stage());
                    a.setHeaderText("Approve plugin");
                    a.showAndWait().ifPresent(bt -> {
                        if (bt != ButtonType.OK) return;
                        ctx.plugins.approve(p);
                        ctx.plugins.setEnabled(p, true);
                        ctx.notifications.success("Plugin approved", p.name + (p.loaded ? " loaded" : " - " + p.error));
                        refresh();
                    });
                });
                buttons.getChildren().add(approve);
            } else {
                ToggleButton enable = new ToggleButton(p.enabled(ctx.settings) ? "Enabled" : "Disabled");
                enable.setSelected(p.enabled(ctx.settings));
                enable.setOnAction(e -> {
                    ctx.plugins.setEnabled(p, enable.isSelected());
                    if (enable.isSelected() && !p.loaded) ctx.notifications.warn("Plugin not loaded", p.name + ": " + p.error);
                    refresh();
                });
                buttons.getChildren().add(enable);
            }
            Button remove = new Button(T.t("Remove"));
            remove.getStyleClass().addAll("ghost-button", "danger-button");
            remove.setOnAction(e -> {
                Alert a = new Alert(Alert.AlertType.CONFIRMATION, "Delete " + p.name + " from disk?", ButtonType.CANCEL, ButtonType.OK);
                a.initOwner(shell.stage());
                a.setHeaderText("Remove plugin");
                a.showAndWait().ifPresent(bt -> {
                    if (bt != ButtonType.OK) return;
                    ctx.plugins.remove(p);
                    refresh();
                });
            });
            buttons.getChildren().add(remove);

            box.getChildren().addAll(head, desc, perms, buttons);
            if (!p.error.isEmpty()) {
                Label err = new Label(T.t("Last error: ") + p.error);
                err.getStyleClass().add("bad");
                err.setWrapText(true);
                box.getChildren().add(err);
            }
            if (p.loaded && p.instance != null) {
                try {
                    Node panel = p.instance.panel();
                    if (panel != null) box.getChildren().add(panel);
                } catch (Exception ex) {
                    Label err = new Label(T.t("Plugin panel failed: ") + ex);
                    err.getStyleClass().add("bad");
                    box.getChildren().add(err);
                }
            }
            list.getChildren().add(box);
        }
    }
}
