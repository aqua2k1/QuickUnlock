package io.github.libxposed.example.core;

import static org.junit.Assert.*;

import org.junit.Test;

public class AutoSubmitStateTest {
    @Test public void usesConfiguredLength() {
        for (int target : new int[]{4, 6, 8}) {
            AutoSubmitState state = new AutoSubmitState(target, 0);
            for (int length = 1; length < target; length++) {
                assertEquals(-1, state.onInputChanged(length));
            }
            long ticket = state.onInputChanged(target);
            assertTrue(state.claim(ticket, target));
            assertFalse(state.claim(ticket, target));
        }
    }

    @Test public void duplicateInputDoesNotInvalidateQueuedSubmission() {
        AutoSubmitState state = new AutoSubmitState(4, 3);
        long ticket = state.onInputChanged(4);
        assertEquals(-1, state.onInputChanged(4));
        assertTrue(state.claim(ticket, 4));
    }

    @Test public void shortAndOverlongInputDoNotSubmit() {
        AutoSubmitState state = new AutoSubmitState(4, 0);
        assertEquals(-1, state.onInputChanged(3));
        assertEquals(-1, state.onInputChanged(5));
        assertFalse(state.claim(-1, 5));
    }

    @Test public void deletingBackToTargetDoesNotSubmit() {
        AutoSubmitState state = new AutoSubmitState(4, 5);
        assertEquals(-1, state.onInputChanged(4));
    }

    @Test public void deletionInvalidatesTicket() {
        AutoSubmitState state = new AutoSubmitState(4, 3);
        long ticket = state.onInputChanged(4);
        state.onInputChanged(3);
        assertFalse(state.claim(ticket, 4));
        long next = state.onInputChanged(4);
        assertFalse(state.claim(ticket, 4));
        assertTrue(state.claim(next, 4));
    }

    @Test public void clearAndRetypeInvalidateOldTicket() {
        AutoSubmitState state = new AutoSubmitState(4, 0);
        long first = state.onInputChanged(4);
        state.onInputChanged(0);
        long second = state.onInputChanged(4);
        assertFalse(state.claim(first, 4));
        assertTrue(state.claim(second, 4));
    }

    @Test public void actualLengthIsCheckedAgainAtSubmission() {
        AutoSubmitState state = new AutoSubmitState(6, 0);
        long ticket = state.onInputChanged(6);
        assertFalse(state.claim(ticket, 5));
        assertTrue(state.claim(ticket, 6));
    }

    @Test public void manualSubmissionCancelsPendingAutoSubmission() {
        AutoSubmitState state = new AutoSubmitState(4, 0);
        long ticket = state.onInputChanged(4);
        state.cancelPending();
        assertFalse(state.claim(ticket, 4));
        assertEquals(-1, state.onInputChanged(4));
    }

    @Test public void deactivatedSessionCannotSubmit() {
        AutoSubmitState state = new AutoSubmitState(4, 0);
        long ticket = state.onInputChanged(4);
        state.deactivate();
        assertFalse(state.claim(ticket, 4));
        assertEquals(-1, state.onInputChanged(0));
        assertEquals(-1, state.onInputChanged(4));
    }

    @Test public void preexistingFullBufferDoesNotTriggerSubmission() {
        AutoSubmitState state = new AutoSubmitState(4, 4);
        assertEquals(-1, state.onInputChanged(4));
        assertFalse(state.claim(-1, 4));
        assertFalse(state.claim(0, 4));
    }

    @Test public void invalidLengthsAreRejected() {
        assertThrows(IllegalArgumentException.class, () -> new AutoSubmitState(3, 0));
        assertThrows(IllegalArgumentException.class, () -> new AutoSubmitState(4, -1));
        assertThrows(IllegalArgumentException.class,
                () -> new AutoSubmitState(4, 0).onInputChanged(-1));
    }
}
