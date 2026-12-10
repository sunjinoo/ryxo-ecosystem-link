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


    /** The official catalogue: what is on it, and whether its signature actually verifies. */
    private Card catalogueCard() {
        Card c = new Card(T.t("OFFICIAL CATALOGUE")).withAccentBar();
        com.dsx.pkg.OfficialCatalogue cat = com.dsx.pkg.OfficialCatalogue.loadInstalled();
        // The status enum was printed raw, so a machine with no catalogue showed "MISSING - no catalogue file at
        // /home/<user>/.local/share/official-catalogue.json" across the top of the page: a screaming word, an
        // absolute home path, and a sentence repeated by the line underneath it. The page now says what is true in
        // words a person reads, and the paths keep their own line at the bottom where they are useful.
        String statusWord;
        switch (cat.status) {
            case VERIFIED: statusWord = T.t("Signed and verified"); break;
            case UNSIGNED: statusWord = T.t("No signature"); break;
            case TAMPERED: statusWord = T.t("Signature does not match"); break;
            case NO_KEY: statusWord = T.t("No publisher key installed"); break;
            default: statusWord = T.t("No catalogue yet");
        }
        Label status = new Label(cat.status == com.dsx.pkg.OfficialCatalogue.Status.MISSING
                ? statusWord : statusWord + "  -  " + cat.detail);
        status.setWrapText(true);
        String why;
        switch (cat.status) {
            case VERIFIED:
                why = T.t("The publisher's signature over these entries is valid, so these packages are official.");
                break;
            case UNSIGNED:
                why = T.t("The catalogue carries no signature. Its packages are treated as third party until it is signed.");
                break;
            case TAMPERED:
                why = T.t("The entries do not match the signature. Do not install from this catalogue; it has been edited after signing.");
                break;
            case NO_KEY:
                why = T.t("No publisher public key is installed, so no catalogue can be verified. Nothing is official until the key is in place.");
                break;
            default:
                why = T.t("No catalogue is installed yet. Packages can still be added by hand, and they stay third party.");
        }
        Label detail = new Label(why);
        detail.getStyleClass().add("metric-note");
        detail.setWrapText(true);
        javafx.scene.layout.VBox list = new javafx.scene.layout.VBox(4);
        for (com.dsx.pkg.OfficialCatalogue.Entry e : cat.entries) {
            Label row = new Label("  " + e.name + "  " + e.version + "  (" + e.kind + ", " + (e.sizeBytes / 1024) + T.t(" KB)"));
            row.getStyleClass().add("metric-note");
            list.getChildren().add(row);
        }
        Label where = new Label(T.t("Catalogue") + ": " + com.dsx.pkg.OfficialCatalogue.catalogueFile()
                + "   " + T.t("key") + ": " + com.dsx.pkg.OfficialCatalogue.keyFile());
        where.getStyleClass().add("metric-note");
        where.setWrapText(true);
        c.setBody(new javafx.scene.layout.VBox(8, status, detail, list, where));
        return c;
    }

    @Override
    public void onLanguage() {
        // This page builds its labels once, so a language change has to throw them away and build them again.
        if (!built) return;
        content.getChildren().clear();
        built = false;
        build();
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

        content.getChildren().addAll(titles, catalogueCard(), host, sdk);
    }

    private void openFolder() {
        try {
            com.dsx.core.FileOpener.open(ctx.plugins.pluginsDir());
        } catch (Exception ex) {
            ctx.notifications.warn("Cannot open folder", ctx.plugins.pluginsDir().toString() + " - " + com.dsx.core.Log.describe(ex));
        }
    }

    private void refresh() {
        list.getChildren().clear();
        List<PluginManager.Installed> plugins = ctx.plugins.scan();
        if (plugins.isEmpty()) {
            Label l = new Label(T.fmt("No plugins installed. Drop a plugin folder into {0} and press Rescan.", ctx.plugins.pluginsDir()));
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
            Label state = new Label(p.loaded ? T.t("LOADED") : (p.approved(ctx.settings) ? T.t("APPROVED") : T.t("NEEDS APPROVAL")));
            state.getStyleClass().addAll("badge", p.loaded ? "badge-ok" : (p.approved(ctx.settings) ? "badge-info" : "badge-warn"));
            state.setMinWidth(Region.USE_PREF_SIZE);
            head.getChildren().addAll(name, state);

            Label desc = new Label(p.description);
            desc.getStyleClass().add("metric-note");
            desc.setWrapText(true);

            Label perms = new Label(T.t("Permissions: ") + (p.permissions.isEmpty() ? T.t("none declared") : String.join(", ", p.permissions)));
            perms.getStyleClass().add("metric-note");
            perms.setWrapText(true);

            HBox buttons = new HBox(8);
            if (!p.approved(ctx.settings)) {
                Button approve = new Button(T.t("Review and approve"));
                approve.getStyleClass().add("primary-button");
                approve.setOnAction(e -> {
                    Alert a = new Alert(Alert.AlertType.CONFIRMATION,
                            p.name + " " + p.version + T.t(" asks for:") + "\n\n"
                                    + (p.permissions.isEmpty() ? T.t("no permissions") : String.join("\n", p.permissions))
                                    + "\n\n" + T.t("Approving allows this code to run inside Ryxo. Only approve plugins you trust."),
                            ButtonType.CANCEL, ButtonType.OK);
                    a.initOwner(shell.stage());
                    a.setHeaderText(T.t("Approve plugin"));
                    a.showAndWait().ifPresent(bt -> {
                        if (bt != ButtonType.OK) return;
                        ctx.plugins.approve(p);
                        ctx.plugins.setEnabled(p, true);
                        ctx.notifications.success(T.t("Plugin approved"), p.name + (p.loaded ? T.t(" loaded") : " - " + p.error));
                        refresh();
                    });
                });
                buttons.getChildren().add(approve);
            } else {
                ToggleButton enable = new ToggleButton(p.enabled(ctx.settings) ? T.t("Enabled") : T.t("Disabled"));
                enable.setSelected(p.enabled(ctx.settings));
                enable.setOnAction(e -> {
                    ctx.plugins.setEnabled(p, enable.isSelected());
                    if (enable.isSelected() && !p.loaded) ctx.notifications.warn(T.t("Plugin not loaded"), p.name + ": " + p.error);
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
