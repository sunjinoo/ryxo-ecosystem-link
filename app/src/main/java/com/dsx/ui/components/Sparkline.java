package com.dsx.ui.components;

import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.layout.Region;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.LinearGradient;
import javafx.scene.paint.Stop;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Iterator;

/** A real-time line chart drawn on a canvas. No fake data: it plots what it is given. */
public class Sparkline extends Region {
    private final Canvas canvas = new Canvas();
    private final Deque<Double> data = new ArrayDeque<>();
    private final int capacity;
    private double max = 100;
    private Color line = Color.web("#2f81f7");
    private boolean fill = true;
    private boolean percent = true;

    public Sparkline(int capacity) {
        this.capacity = capacity;
        getChildren().add(canvas);
        canvas.widthProperty().addListener((o, a, b) -> draw());
        canvas.heightProperty().addListener((o, a, b) -> draw());
        setMinHeight(48);
        setPrefHeight(56);
    }

    public void setLineColor(Color c) { this.line = c; draw(); }
    public void setPercent(boolean p) { this.percent = p; }
    public void setMax(double m) { this.max = m <= 0 ? 100 : m; }
    public void setFill(boolean f) { this.fill = f; }

    /** The newest sample as a fraction of this series' own maximum, or NaN when it has no sample yet. */
    public double fraction() {
        Double v = data.peekLast();
        if (v == null || max <= 0) return Double.NaN;
        return Math.max(0, Math.min(1, v / max));
    }

    public void push(double v) {
        if (Double.isNaN(v) || Double.isInfinite(v)) v = 0;
        data.addLast(v);
        while (data.size() > capacity) data.removeFirst();
        if (percent) max = 100;
        else {
            double m = 1;
            for (double d : data) m = Math.max(m, d);
            max = m * 1.15;
        }
        draw();
    }

    @Override
    protected void layoutChildren() {
        canvas.setWidth(getWidth());
        canvas.setHeight(getHeight());
        draw();
    }

    private void draw() {
        double w = canvas.getWidth(), h = canvas.getHeight();
        GraphicsContext g = canvas.getGraphicsContext2D();
        g.clearRect(0, 0, w, h);
        if (w <= 1 || h <= 1) return;

        g.setStroke(Color.web("#ffffff", 0.05));
        g.setLineWidth(1);
        for (int i = 1; i < 4; i++) {
            double y = h * i / 4.0;
            g.strokeLine(0, y, w, y);
        }
        if (data.size() < 2) return;

        int n = data.size();
        double stepX = w / Math.max(1, capacity - 1);
        double startX = w - (n - 1) * stepX;
        double[] xs = new double[n];
        double[] ys = new double[n];
        int k = 0;
        for (Iterator<Double> it = data.iterator(); it.hasNext(); ) {
            double v = it.next();
            double norm = Math.min(1, Math.max(0, v / max));
            xs[k] = startX + k * stepX;
            ys[k] = h - norm * (h - 4) - 2;
            k++;
        }

        if (fill) {
            g.beginPath();
            g.moveTo(xs[0], h);
            for (int i = 0; i < n; i++) g.lineTo(xs[i], ys[i]);
            g.lineTo(xs[n - 1], h);
            g.closePath();
            g.setFill(new LinearGradient(0, 0, 0, 1, true, CycleMethod.NO_CYCLE,
                    new Stop(0, Color.color(line.getRed(), line.getGreen(), line.getBlue(), 0.35)),
                    new Stop(1, Color.color(line.getRed(), line.getGreen(), line.getBlue(), 0.02))));
            g.fill();
        }

        g.setStroke(line);
        g.setLineWidth(1.8);
        g.beginPath();
        for (int i = 0; i < n; i++) {
            if (i == 0) g.moveTo(xs[i], ys[i]); else g.lineTo(xs[i], ys[i]);
        }
        g.stroke();
    }
}
