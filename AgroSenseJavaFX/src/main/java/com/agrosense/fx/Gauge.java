package com.agrosense.fx;

import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.Timeline;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.layout.Pane;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.Arc;
import javafx.scene.shape.ArcType;
import javafx.scene.shape.StrokeLineCap;
import javafx.util.Duration;

/** Jauge circulaire (arc de 240°) animée, avec valeur centrale et libellé. */
final class Gauge extends VBox {

    private static final double SWEEP = 240.0;

    private final Arc valueArc;
    private final Label valueLabel = new Label("--");
    private final double min;
    private final double max;
    private Timeline anim;

    Gauge(String name, String unit, double min, double max, double size) {
        super(4);
        this.min = min;
        this.max = max;
        setAlignment(Pos.CENTER);

        double r = size / 2.0 - 7;
        Arc track = makeArc(size, r, SWEEP);
        track.getStyleClass().add("gauge-track");
        valueArc = makeArc(size, r, 0);
        valueArc.getStyleClass().add("gauge-value");

        Pane arcs = new Pane(track, valueArc);
        arcs.setPrefSize(size, size);
        arcs.setMinSize(size, size);
        arcs.setMaxSize(size, size);

        valueLabel.getStyleClass().add("gauge-number");
        Label unitLabel = new Label(unit);
        unitLabel.getStyleClass().add("gauge-unit");
        VBox center = new VBox(0, valueLabel, unitLabel);
        center.setAlignment(Pos.CENTER);
        center.setMouseTransparent(true);

        StackPane stack = new StackPane(arcs, center);
        stack.setPrefSize(size, size);
        stack.setMaxSize(size, size);

        Label nameLabel = new Label(name);
        nameLabel.getStyleClass().add("gauge-name");
        VBox.setMargin(nameLabel, new javafx.geometry.Insets(-12, 0, 0, 0));
        getChildren().addAll(stack, nameLabel);
    }

    private static Arc makeArc(double size, double r, double sweepFraction) {
        Arc a = new Arc(size / 2.0, size / 2.0, r, r, 210, -sweepFraction);
        a.setType(ArcType.OPEN);
        a.setFill(Color.TRANSPARENT);
        a.setStrokeWidth(9);
        a.setStrokeLineCap(StrokeLineCap.ROUND);
        return a;
    }

    /** Met à jour la valeur affichée, avec animation et couleur d'état. */
    void set(double value, String text, String colorHex) {
        double frac = Math.max(0, Math.min(1, (value - min) / (max - min)));
        valueLabel.setText(text);
        valueArc.setStroke(Color.web(colorHex));
        if (anim != null) {
            anim.stop();
        }
        anim = new Timeline(new KeyFrame(Duration.millis(450),
                new KeyValue(valueArc.lengthProperty(), -SWEEP * frac)));
        anim.play();
    }
}
