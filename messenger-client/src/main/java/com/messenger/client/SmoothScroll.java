package com.messenger.client;

import javafx.animation.Interpolator;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.Timeline;
import javafx.geometry.Orientation;
import javafx.scene.Node;
import javafx.scene.control.ListView;
import javafx.scene.control.ScrollBar;
import javafx.scene.control.ScrollPane;
import javafx.scene.input.ScrollEvent;
import javafx.util.Duration;

public final class SmoothScroll {
    private static final double PIXELS_PER_UNIT = 2.2;
    private static final double DURATION_MS = 240;

    private SmoothScroll() {
    }

    public static void install(ScrollPane pane) {
        Timeline[] animation = {null};
        double[] target = {Double.NaN};
        pane.addEventFilter(ScrollEvent.SCROLL, event -> {
            if (event.getDeltaY() == 0) {
                return;
            }
            Node content = pane.getContent();
            double viewport = pane.getViewportBounds().getHeight();
            double scrollable = content == null ? 0 : content.getBoundsInLocal().getHeight() - viewport;
            if (scrollable <= 0) {
                return;
            }
            event.consume();
            double start = (animation[0] != null && animation[0].getStatus() == javafx.animation.Animation.Status.RUNNING)
                    ? target[0]
                    : pane.getVvalue();
            double next = clamp(start - event.getDeltaY() * PIXELS_PER_UNIT / scrollable,
                    pane.getVmin(), pane.getVmax());
            target[0] = next;
            if (animation[0] != null) {
                animation[0].stop();
            }
            Timeline timeline = new Timeline(new KeyFrame(
                    Duration.millis(DURATION_MS),
                    new KeyValue(pane.vvalueProperty(), next, Interpolator.EASE_OUT)
            ));
            animation[0] = timeline;
            timeline.play();
        });
    }

    public static void install(ListView<?> listView) {
        Timeline[] animation = {null};
        double[] target = {Double.NaN};
        listView.addEventFilter(ScrollEvent.SCROLL, event -> {
            if (event.getDeltaY() == 0) {
                return;
            }
            ScrollBar bar = findVerticalBar(listView);
            if (bar == null || bar.getMax() - bar.getMin() <= 0) {
                return;
            }
            event.consume();
            double start = (animation[0] != null && animation[0].getStatus() == javafx.animation.Animation.Status.RUNNING)
                    ? target[0]
                    : bar.getValue();
            double next = clamp(start - event.getDeltaY() * PIXELS_PER_UNIT,
                    bar.getMin(), bar.getMax());
            target[0] = next;
            if (animation[0] != null) {
                animation[0].stop();
            }
            final ScrollBar targetBar = bar;
            Timeline timeline = new Timeline(new KeyFrame(
                    Duration.millis(DURATION_MS),
                    new KeyValue(targetBar.valueProperty(), next, Interpolator.EASE_OUT)
            ));
            animation[0] = timeline;
            timeline.play();
        });
    }

    private static ScrollBar findVerticalBar(ListView<?> listView) {
        if (listView.getSkin() == null) {
            return null;
        }
        for (Node node : listView.lookupAll(".scroll-bar")) {
            if (node instanceof ScrollBar bar && bar.getOrientation() == Orientation.VERTICAL) {
                return bar;
            }
        }
        return null;
    }

    private static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }
}
