package com.dsx.ui.views;

import com.dsx.i18n.T;
import com.dsx.launcher.AppEntry;
import com.dsx.launcher.LauncherIndex;
import com.dsx.ui.AppContext;
import com.dsx.ui.Shell;
import com.dsx.ui.View;
import com.dsx.ui.components.Card;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.*;

import java.util.ArrayList;
import java.util.List;

/** Launcher: the applications this machine already has, searchable, with favourites that stay put. */
public final class LauncherView implements View {
    private final AppContext ctx;
    private final Shell shell;
    private final ScrollPane root = new ScrollPane();
    private final VBox content = new VBox(14);
    private final VBox listBox = new VBox(4);
    private final TextField search = new TextField();
    private final Label counter = new Label();
    private final Label sourceNote = new Label();
    private List<AppEntry> all = new ArrayList<>();
    private boolean built;
    private boolean scanned;

    public LauncherView(AppContext ctx, Shell shell) {
        this.ctx = ctx;
        this.shell = shell;
        root.setFitToWidth(true);
        content.setPadding(new Insets(18, 20, 26, 20));
        root.setContent(content);
    }

    @Override public String id() { return "launcher"; }
    @Override public String title() { return "Launcher"; }
    @Override public Node node() { return root; }

    @Override
    public void onShow() {
        if (!built) build();
        if (!scanned) rescan();
        else refresh();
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
        Label t = new Label(T.t("Launcher"));
        t.getStyleClass().add("section-title");
        Label sub = new Label(T.t("Every application this machine already has, read from the system's own shortcuts. Nothing is downloaded and nothing is bundled."));
        sub.getStyleClass().add("section-sub");
        sub.setWrapText(true);
        titles.getChildren().addAll(t, sub);

        search.setPromptText(T.t("Search applications"));
        search.textProperty().addListener((o, a, b) -> refresh());
        Button rescan = new Button(T.t("Rescan"));
        rescan.getStyleClass().add("ghost-button");
        rescan.setOnAction(e -> rescan());

        HBox tools = new HBox(8, search, rescan);
        HBox.setHgrow(search, Priority.ALWAYS);
        tools.setAlignment(Pos.CENTER_LEFT);

        counter.getStyleClass().add("metric-note");
        sourceNote.getStyleClass().add("metric-note");
        sourceNote.setWrapText(true);

        Card c = new Card(T.t("APPLICATIONS")).withAccentBar();
        c.setBody(listBox);

        content.getChildren().addAll(titles, tools, counter, sourceNote, c);
    }

    private void rescan() {
        all = LauncherIndex.scan(LauncherIndex.defaultDirs());
        scanned = true;
        StringBuilder where = new StringBuilder();
        for (java.nio.file.Path p : LauncherIndex.defaultDirs()) {
            if (java.nio.file.Files.isDirectory(p)) {
                if (where.length() > 0) where.append(", ");
                where.append(p);
            }
        }
        sourceNote.setText(where.length() == 0
                ? T.t("None of the usual application folders exist on this machine, so the list is empty. Nothing is invented to fill it.")
                : T.fmt("Read from {0}.", where.toString()));
        refresh();
    }

    private List<String> favourites() {
        List<String> out = new ArrayList<>();
        String raw = ctx.settings.getString("launcher.favourites", "");
        for (String s : raw.split("\\n")) if (!s.isBlank()) out.add(s);
        return out;
    }

    private void toggleFavourite(AppEntry e) {
        List<String> f = favourites();
        if (!f.remove(e.key())) f.add(e.key());
        ctx.settings.set("launcher.favourites", String.join("\n", f));
        ctx.settings.save();
        refresh();
    }

    private void refresh() {
        if (!built) return;
        List<String> favs = favourites();
        List<AppEntry> shown = LauncherIndex.search(all, search.getText());
        List<AppEntry> ordered = new ArrayList<>();
        for (AppEntry e : shown) if (favs.contains(e.key())) ordered.add(e);
        for (AppEntry e : shown) if (!favs.contains(e.key())) ordered.add(e);

        counter.setText(T.fmt("{0} applications, {1} in favourites", String.valueOf(all.size()), String.valueOf(favs.size())));

        listBox.getChildren().clear();
        if (ordered.isEmpty()) {
            Label empty = new Label(all.isEmpty()
                    ? T.t("No applications were found on this machine.")
                    : T.t("No application matches that search."));
            empty.getStyleClass().add("metric-note");
            empty.setWrapText(true);
            listBox.getChildren().add(empty);
            return;
        }
        int limit = Math.min(ordered.size(), 200);
        for (int i = 0; i < limit; i++) listBox.getChildren().add(row(ordered.get(i), favs.contains(ordered.get(i).key())));
        if (ordered.size() > limit) {
            Label more = new Label(T.fmt("Showing the first {0} of {1}. Type to narrow the list.", String.valueOf(limit), String.valueOf(ordered.size())));
            more.getStyleClass().add("metric-note");
            listBox.getChildren().add(more);
        }
    }

    private Node row(AppEntry e, boolean favourite) {
        HBox row = new HBox(10);
        row.setAlignment(Pos.CENTER_LEFT);
        row.setPadding(new Insets(6, 8, 6, 8));
        row.getStyleClass().add("hero");

        VBox text = new VBox(1);
        Label name = new Label((favourite ? "\u2605 " : "") + e.name);
        name.getStyleClass().add("metric-small");
        Label meta = new Label(e.exec.isEmpty() ? e.path : e.exec);
        meta.getStyleClass().add("metric-note");
        text.getChildren().addAll(name, meta);
        HBox.setHgrow(text, Priority.ALWAYS);

        Button star = new Button(favourite ? T.t("Unpin") : T.t("Favourite"));
        star.setMinWidth(javafx.scene.layout.Region.USE_PREF_SIZE);
        star.getStyleClass().add("ghost-button");
        star.setOnAction(a -> toggleFavourite(e));

        Button open = new Button(T.t("Launch"));
        open.setMinWidth(javafx.scene.layout.Region.USE_PREF_SIZE);
        open.getStyleClass().add("ghost-button");
        open.setOnAction(a -> {
            String problem = LauncherIndex.launch(e);
            if (problem != null) ctx.notifications.warn(T.t("Launcher"), problem);
        });

        row.getChildren().addAll(text, star, open);
        return row;
    }
}
