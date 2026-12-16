package com.dsx.ui.views;

import com.dsx.i18n.T;
import com.dsx.system.LimitsReport;
import com.dsx.system.ResourceLimits;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.VBox;

/**
 * Each limit beside what this machine actually gives, built in one place.
 *
 * <p>It lives on the page where the limits are set, because a person who sets a number is the one who needs to know
 * whether the machine can honour it. The System page points here rather than repeating the table, so there is one
 * copy of these figures and no way for the two pages to disagree.
 */
public final class LimitsTable {

    private LimitsTable() { }

    /** The table, its enforcement note, and the line about values this build cannot measure. */
    public static Node of(ResourceLimits limits) {
        java.util.List<LimitsReport.Row> rows = LimitsReport.rows(limits);
        GridPane grid = new GridPane();
        grid.setHgap(14);
        grid.setVgap(6);
        // The four columns share the card's width instead of each asking for its own: a verdict column allowed to be
        // as wide as its sentence made the card wider than the page in Arabic, where the same words take more room.
        javafx.scene.layout.ColumnConstraints nameCol = new javafx.scene.layout.ColumnConstraints();
        nameCol.setPercentWidth(26);
        javafx.scene.layout.ColumnConstraints setCol = new javafx.scene.layout.ColumnConstraints();
        setCol.setPercentWidth(16);
        javafx.scene.layout.ColumnConstraints machineCol = new javafx.scene.layout.ColumnConstraints();
        machineCol.setPercentWidth(20);
        javafx.scene.layout.ColumnConstraints verdictCol = new javafx.scene.layout.ColumnConstraints();
        verdictCol.setPercentWidth(38);
        grid.getColumnConstraints().addAll(nameCol, setCol, machineCol, verdictCol);
        // The grid is bounded, not its children: a percentage column still asks for the width of the longest sentence
        // in it, and in Arabic that is what pushed the card past the page.
        grid.setMaxWidth(940);
        String[] head = {"Setting", "You set", "This machine", "What that means"};
        for (int c = 0; c < head.length; c++) {
            Label h = new Label(T.t(head[c]));
            h.getStyleClass().add("metric-note");
            grid.add(h, c, 0);
        }
        int r = 1;
        for (LimitsReport.Row row : rows) {
            Label name = new Label(T.t(row.label));
            Label set = new Label(T.tIfPresent(row.configured));
            set.getStyleClass().add("metric-note");
            Label measured = new Label(row.measured);
            measured.getStyleClass().add("metric-note");
            Label verdict = new Label(T.t(row.verdict));
            verdict.getStyleClass().add("metric-note");
            verdict.setWrapText(true);
            verdict.setMaxWidth(340);
            grid.add(name, 0, r);
            grid.add(set, 1, r);
            grid.add(measured, 2, r);
            grid.add(verdict, 3, r);
            r++;
        }
        Label enforcement = new Label(T.t(LimitsReport.enforcementNote()));
        enforcement.getStyleClass().add("metric-note");
        enforcement.setWrapText(true);
        enforcement.setMaxWidth(940);
        Label note = new Label(T.t("A value this build cannot measure says so instead of showing a number from "
                + "somewhere else."));
        note.getStyleClass().add("metric-note");
        note.setWrapText(true);
        note.setMaxWidth(940);
        return new VBox(10, grid, enforcement, note);
    }
}
