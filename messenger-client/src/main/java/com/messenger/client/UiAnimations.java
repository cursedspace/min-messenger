package com.messenger.client;

import javafx.animation.Interpolator;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.Timeline;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.ButtonBase;
import javafx.scene.control.TextInputControl;
import javafx.scene.effect.DropShadow;
import javafx.scene.paint.Color;
import javafx.util.Duration;

public final class UiAnimations {

    private static final Duration HOVER_DURATION = Duration.millis(150);
    private static final Duration PRESS_DURATION = Duration.millis(70);
    private static final Duration GLOW_DURATION = Duration.millis(180);
    private static final String INSTALLED = "ui-animations-installed";
    private static final String SCALE_TIMELINE = "ui-scale-timeline";
    private static final String GLOW_TIMELINE = "ui-glow-timeline";

    private UiAnimations() {
    }

    public static void install(Node root) {
        traverse(root);
    }

    private static void traverse(Node node) {
        if (node == null) {
            return;
        }
        if (!node.getProperties().containsKey(INSTALLED)) {
            node.getProperties().put(INSTALLED, Boolean.TRUE);
            if (node instanceof ButtonBase button) {
                installButton(button);
            } else if (node instanceof TextInputControl input) {
                installInput(input);
            }
        }
        if (node instanceof Parent parent) {
            for (Node child : parent.getChildrenUnmodifiable()) {
                traverse(child);
            }
        }
    }

    private static void installButton(ButtonBase button) {
        button.hoverProperty().addListener((obs, was, isHovered) -> {
            if (!button.isPressed()) {
                animateScale(button, isHovered ? 1.05 : 1.0, HOVER_DURATION);
            }
        });
        button.pressedProperty().addListener((obs, was, isPressed) -> {
            if (isPressed) {
                animateScale(button, 0.97, PRESS_DURATION);
            } else {
                animateScale(button, button.isHover() ? 1.05 : 1.0, HOVER_DURATION);
            }
        });
    }

    private static void animateScale(Node node, double target, Duration duration) {
        Object previous = node.getProperties().get(SCALE_TIMELINE);
        if (previous instanceof Timeline old) {
            old.stop();
        }
        Timeline timeline = new Timeline(new KeyFrame(
                duration,
                new KeyValue(node.scaleXProperty(), target, Interpolator.EASE_BOTH),
                new KeyValue(node.scaleYProperty(), target, Interpolator.EASE_BOTH)
        ));
        node.getProperties().put(SCALE_TIMELINE, timeline);
        timeline.play();
    }

    private static void installInput(TextInputControl input) {
        DropShadow glow = new DropShadow(0, 0, 0, Color.web("#21d4ad", 0.65));
        glow.setSpread(0.15);
        input.setEffect(glow);
        Runnable update = () -> animateGlow(
                input,
                glow,
                input.isFocused() ? 14 : (input.isHover() ? 7 : 0)
        );
        input.hoverProperty().addListener((obs, was, now) -> update.run());
        input.focusedProperty().addListener((obs, was, now) -> update.run());
    }

    private static void animateGlow(TextInputControl input, DropShadow glow, double targetRadius) {
        Object previous = input.getProperties().get(GLOW_TIMELINE);
        if (previous instanceof Timeline old) {
            old.stop();
        }
        Timeline timeline = new Timeline(new KeyFrame(
                GLOW_DURATION,
                new KeyValue(glow.radiusProperty(), targetRadius, Interpolator.EASE_BOTH)
        ));
        input.getProperties().put(GLOW_TIMELINE, timeline);
        timeline.play();
    }
}
