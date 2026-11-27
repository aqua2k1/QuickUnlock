package io.github.libxposed.example.core;

import android.graphics.Canvas;

import io.github.libxposed.example.compat.Android16PinAdapter.BoundPin;
import io.github.libxposed.example.ui.ActivationController;
import io.github.libxposed.example.ui.PinIndicator;

/** Main-thread, per-page state. Owns no PIN string and schedules at most one submission. */
public final class PinSession {
    public interface FailureHandler {
        void failed(PinSession session, Throwable failure);
    }

    public interface IndicatorPolicy {
        boolean showIndicator();
    }

    public final BoundPin pin;
    private final AutoSubmitState state;
    private final ActivationController activation;
    private final PinIndicator indicator = new PinIndicator();
    private final FailureHandler failureHandler;
    private final IndicatorPolicy indicatorPolicy;
    private Runnable pending;
    private boolean active;
    private int lastLength;

    public PinSession(BoundPin pin, FailureHandler failureHandler)
            throws ReflectiveOperationException {
        this(pin, failureHandler, () -> true);
    }

    public PinSession(BoundPin pin, FailureHandler failureHandler, IndicatorPolicy indicatorPolicy)
            throws ReflectiveOperationException {
        this.pin = pin;
        this.failureHandler = failureHandler;
        this.indicatorPolicy = indicatorPolicy;
        lastLength = pin.inputLength();
        state = new AutoSubmitState(pin.targetLength, lastLength);
        activation = new ActivationController(pin);
    }

    public void activate() {
        active = true;
        syncIndicatorVisibility();
    }

    public void onInputChanged() throws ReflectiveOperationException {
        if (!active) return;
        requireValidEnvironment();
        int length = pin.inputLength();
        long ticket = state.onInputChanged(length);
        boolean changed = length != lastLength;
        lastLength = length;
        pin.input.invalidate();
        if (changed) removePending();
        if (ticket < 0) return;

        pending = () -> {
            pending = null;
            if (!active) return;
            try {
                requireValidEnvironment();
                int currentLength = pin.inputLength();
                if (pin.canSubmit() && state.claim(ticket, currentLength)) {
                    pin.submitUsingSystem();
                } else {
                    state.cancelPending();
                }
            } catch (ReflectiveOperationException | RuntimeException | LinkageError failure) {
                failureHandler.failed(this, failure);
            }
        };
        if (!pin.input.post(pending)) {
            removePending();
            throw new IllegalStateException("submission queue unavailable");
        }
    }

    public void onReset() throws ReflectiveOperationException {
        cancelPending();
        onInputChanged();
    }

    public void cancelPending() {
        removePending();
        state.cancelPending();
    }

    public void reapplyUi() throws ReflectiveOperationException {
        if (!active) return;
        requireValidEnvironment();
        syncIndicatorVisibility();
    }

    public boolean draw(Canvas canvas) throws ReflectiveOperationException {
        if (!active || !indicatorPolicy.showIndicator()) return false;
        indicator.draw(canvas, pin.input, pin.targetLength, pin.inputLength(), pin.color());
        return true;
    }

    private void syncIndicatorVisibility() {
        if (indicatorPolicy.showIndicator()) {
            activation.apply();
        } else {
            activation.restore();
        }
    }

    public void deactivate() {
        active = false;
        removePending();
        state.deactivate();
        activation.restore();
    }

    private void requireValidEnvironment() throws ReflectiveOperationException {
        if (!pin.environmentStillValid()) {
            throw new IllegalStateException("session capabilities changed");
        }
    }

    private void removePending() {
        if (pending != null) {
            pin.input.removeCallbacks(pending);
            pending = null;
        }
    }
}
