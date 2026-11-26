package io.github.libxposed.example.core;

/** Length-only, main-thread policy. A ticket belongs to one specific input revision. */
public final class AutoSubmitState {
    private final int targetLength;
    private int length;
    private long revision;
    private long claimedRevision = -1;
    private long eligibleRevision = -1;
    private boolean active = true;

    public AutoSubmitState(int targetLength, int initialLength) {
        if (targetLength < 4 || initialLength < 0) {
            throw new IllegalArgumentException("invalid length");
        }
        this.targetLength = targetLength;
        length = initialLength;
    }

    public long onInputChanged(int currentLength) {
        if (currentLength < 0) throw new IllegalArgumentException("invalid length");
        if (!active || currentLength == length) return -1;
        int previous = length;
        length = currentLength;
        ++revision;
        eligibleRevision = currentLength > previous && currentLength == targetLength
                ? revision : -1;
        return eligibleRevision;
    }

    public boolean claim(long ticket, int currentLength) {
        if (!active || ticket < 0 || ticket != revision || ticket != eligibleRevision
                || claimedRevision == revision
                || length != targetLength || currentLength != length) return false;
        claimedRevision = revision;
        return true;
    }

    public void cancelPending() {
        ++revision;
    }

    public void deactivate() {
        active = false;
        cancelPending();
    }
}
