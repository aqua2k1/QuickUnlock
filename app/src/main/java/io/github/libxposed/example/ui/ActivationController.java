package io.github.libxposed.example.ui;

import android.view.View;

import io.github.libxposed.example.compat.Android16PinAdapter.BoundPin;

/** Owns only the native indicator's visibility; confirmation and keypad are untouched. */
public final class ActivationController {
    private final BoundPin pin;
    private final int originalShapeVisibility;
    private boolean applied;

    public ActivationController(BoundPin pin) {
        this.pin = pin;
        originalShapeVisibility = pin.nativeShape.getVisibility();
    }

    public void apply() {
        applied = true;
        pin.nativeShape.setVisibility(View.INVISIBLE);
        pin.input.invalidate();
    }

    public void restore() {
        if (!applied) return;
        applied = false;
        pin.nativeShape.setVisibility(originalShapeVisibility);
        pin.input.invalidate();
    }
}
