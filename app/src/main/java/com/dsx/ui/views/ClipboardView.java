package com.dsx.ui.views;

import com.dsx.support.ClipboardStore;

import com.dsx.i18n.T;
import com.dsx.support.ClipboardWatcher;
import com.dsx.ui.AppContext;
import com.dsx.ui.Shell;
import com.dsx.ui.View;
import com.dsx.ui.components.Card;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javafx.scene.layout.*;

import java.util.List;

/** Clipboard centre: everything copied while the app runs, searchable, pinnable, and put back with one click. */
public final class ClipboardView implements View {
    private final AppContext ctx;
    private final Shell shell;
    private final ScrollPane root = new ScrollPane();
    private final VBox content = new VBox(14);
    private final VBox listBox = new VBox(6);
    private final TextField search = new TextField();
    private final Label counter = new Label();
    private final Label watcherNote = new Label();
    private boolean built;

    public ClipboardView(AppContext ctx, Shell shell) {
        this.ctx = ctx;
        this.shell = shell;
        root.setFitToWidth(true);
        content.setPadding(new Insets(18, 20, 26, 20));
        root.setContent(content);
        ctx.clipboard.onChange(() -> javafx.application.Platform.runLater(this::refresh));
    }

    @Override public String id() { return "clipboard"; }
    @Override public String title() { return "Clipboard Center"; }
    @Override public Node node() { return root; }

    @Override
    public void onShow() {
        if (!built) build();
        refresh();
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
        Label t = new Label(T.t("Clipboard history"));
        t.getStyleClass().add("section-title");
        Label sub = new Label(T.t("Text copied while the app is open is kept here, newest first, and stays after a restart. Pinned items are never dropped."));
        sub.getStyleClass().add("section-sub");
        sub.setWrapText(true);
        titles.getChildren().addAll(t, sub);

        search.setPromptText(T.t("Search the history"));
        search.textProperty().addListener((o, a, b) -> refresh());

        Button clear = new Button(T.t("Clear unpinned"));
        clear.getStyleClass().add("ghost-button");
        clear.setOnAction(e -> {
            int n = ctx.clipboard.clearUnpinned();
            if (n == 0) ctx.notifications.info(T.t("Nothing to clear"), T.t("Every saved item is pinned."));
            refresh();
        });
        Button now = new Button(T.t("Read clipboard now"));
        now.getStyleClass().add("ghost-button");
        now.setOnAction(e -> {
            String got = ctx.clipboardWatcher.pollOnce();
            if (got == null) ctx.notifications.info(T.t("Clipboard"), T.t("Nothing new on the clipboard."));
            refresh();
        });

        HBox tools = new HBox(8, search, now, clear);
        HBox.setHgrow(search, Priority.ALWAYS);
        tools.setAlignment(Pos.CENTER_LEFT);

        counter.getStyleClass().add("metric-note");
        watcherNote.getStyleClass().add("metric-note");
        watcherNote.setWrapText(true);

        Card c = new Card(T.t("HISTORY")).withAccentBar();
        c.setBody(listBox);

        content.getChildren().addAll(titles, tools, counter, watcherNote, c);
    }

    private void refresh() {
        if (!built) return;
        ClipboardStore store = ctx.clipboard;
        List<ClipboardStore.Entry> items = store.search(search.getText());
        counter.setText(T.fmt("{0} items, {1} pinned, {2} seen since launch",
                String.valueOf(store.size()), String.valueOf(store.pinnedCount()),
                String.valueOf(ctx.clipboardWatcher.seen())));
        String why = ctx.clipboardWatcher.unavailable();
        watcherNote.setText(why == null
                ? T.t("Watching the clipboard while the app is open.")
                : T.t(why));

        listBox.getChildren().clear();
        if (items.isEmpty()) {
            Label empty = new Label(store.size() == 0
                    ? T.t("Nothing copied yet. Copy text anywhere and it appears here.")
                    : T.t("No saved item matches that search."));
            empty.getStyleClass().add("metric-note");
            empty.setWrapText(true);
            listBox.getChildren().add(empty);
            return;
        }
        for (ClipboardStore.Entry e : items) listBox.getChildren().add(row(e));
    }

    private Node row(ClipboardStore.Entry e) {
        VBox box = new VBox(6);
        box.getStyleClass().add("hero");
        box.setPadding(new Insets(10, 12, 10, 12));

        Label text = new Label(e.text.length() > 400 ? e.text.substring(0, 400) + "..." : e.text);
        text.setWrapText(true);
        text.getStyleClass().add("metric-small");
        text.setMaxWidth(Double.MAX_VALUE);

        Label meta = new Label((e.pinned ? T.t("Pinned") + " · " : "") + when(e.at));
        meta.getStyleClass().add("metric-note");

        Button pin = new Button(e.pinned ? T.t("Unpin") : T.t("Pin"));
        pin.getStyleClass().add("ghost-button");
        pin.setOnAction(a -> { ctx.clipboard.togglePin(e); refresh(); });

        Button copy = new Button(T.t("Copy"));
        copy.getStyleClass().add("ghost-button");
        copy.setOnAction(a -> {
            ClipboardContent cc = new ClipboardContent();
            cc.putString(e.text);
            Clipboard.getSystemClipboard().setContent(cc);
            ctx.notifications.info(T.t("Copied"), T.t("The item is back on the clipboard."));
        });

        Button del = new Button(T.t("Delete"));
        del.getStyleClass().add("ghost-button");
        del.setOnAction(a -> { ctx.clipboard.remove(e); refresh(); });

        HBox actions = new HBox(6, pin, copy, del);
        actions.setAlignment(Pos.CENTER_LEFT);
        box.getChildren().addAll(text, meta, actions);
        return box;
    }

    private String when(long at) {
        long secs = Math.max(0, (System.currentTimeMillis() - at) / 1000);
        if (secs < 60) return T.t("just now");
        long mins = secs / 60;
        if (mins < 60) return T.fmt("{0} min ago", String.valueOf(mins));
        long hours = mins / 60;
        if (hours < 24) return T.fmt("{0} h ago", String.valueOf(hours));
        return T.fmt("{0} d ago", String.valueOf(hours / 24));
    }
}
