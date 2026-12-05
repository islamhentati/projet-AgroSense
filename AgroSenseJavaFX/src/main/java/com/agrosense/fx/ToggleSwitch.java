package com.agrosense.fx;

import javafx.animation.TranslateTransition;
import javafx.scene.Cursor;
import javafx.scene.layout.StackPane;
import javafx.scene.shape.Circle;
import javafx.scene.shape.Rectangle;
import javafx.util.Duration;

import java.util.function.Consumer;

/** Interrupteur animé de type « iOS ». */
final class ToggleSwitch extends StackPane {

    private final Circle thumb = new Circle(9);
    private boolean selected;
    private Consumer<Boolean> onUserToggle = b -> { };

    ToggleSwitch() {
        Rectangle track = new Rectangle(44, 24);
        track.setArcWidth(24);
        track.setArcHeight(24);
        track.getStyleClass().add("switch-track");
        thumb.getStyleClass().add("switch-thumb");
        thumb.setTranslateX(-10);
        getChildren().addAll(track, thumb);
        setPrefSize(44, 24);
        setMaxSize(44, 24);
        setMinSize(44, 24);
        setCursor(Cursor.HAND);
        getStyleClass().add("switch");
        setOnMouseClicked(e -> {
            apply(!selected, true);
            onUserToggle.accept(selected);
        });
    }

    void setOnUserToggle(Consumer<Boolean> c) {
        this.onUserToggle = c;
    }

    boolean isSelected() {
        return selected;
    }

    /** Change l'état sans déclencher le callback (synchronisation avec le serveur). */
    void setSelectedSilently(boolean value) {
        if (value != selected) {
            apply(value, true);
        }
    }

    private void apply(boolean value, boolean animate) {
        selected = value;
        if (value) {
            if (!getStyleClass().contains("switch-on")) {
                getStyleClass().add("switch-on");
            }
        } else {
            getStyleClass().remove("switch-on");
        }
        TranslateTransition tt = new TranslateTransition(Duration.millis(animate ? 160 : 1), thumb);
        tt.setToX(value ? 10 : -10);
        tt.play();
    }
}
