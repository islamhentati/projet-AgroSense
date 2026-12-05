package com.agrosense.fx;

import javafx.scene.layout.Pane;
import javafx.scene.paint.Color;
import javafx.scene.shape.Polygon;
import javafx.scene.shape.Polyline;
import javafx.scene.shape.StrokeLineJoin;

import java.util.List;

/** Mini-courbe de tendance avec remplissage dégradé léger. */
final class Sparkline extends Pane {

    private final Polyline line = new Polyline();
    private final Polygon area = new Polygon();
    private final double w;
    private final double h;

    Sparkline(double w, double h) {
        this.w = w;
        this.h = h;
        setPrefSize(w, h);
        setMinSize(w, h);
        setMaxSize(w, h);
        line.setStrokeWidth(2);
        line.setStrokeLineJoin(StrokeLineJoin.ROUND);
        line.setFill(null);
        getChildren().addAll(area, line);
    }

    void set(List<Double> values, String colorHex) {
        line.getPoints().clear();
        area.getPoints().clear();
        Color c = Color.web(colorHex);
        line.setStroke(c);
        area.setFill(new Color(c.getRed(), c.getGreen(), c.getBlue(), 0.16));
        if (values.size() < 2) {
            return;
        }
        double lo = Double.MAX_VALUE;
        double hi = -Double.MAX_VALUE;
        for (double v : values) {
            lo = Math.min(lo, v);
            hi = Math.max(hi, v);
        }
        double span = Math.max(hi - lo, 1.0);
        double pad = 3;
        int n = values.size();
        area.getPoints().addAll(0.0, h);
        for (int i = 0; i < n; i++) {
            double x = i * (w / (n - 1));
            double y = h - pad - (values.get(i) - lo) / span * (h - 2 * pad);
            line.getPoints().addAll(x, y);
            area.getPoints().addAll(x, y);
        }
        area.getPoints().addAll(w, h);
    }
}
