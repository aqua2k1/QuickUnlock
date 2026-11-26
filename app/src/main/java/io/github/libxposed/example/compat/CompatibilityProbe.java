package io.github.libxposed.example.compat;

/** Discovery has no hooks and never changes a SystemUI view. */
public final class CompatibilityProbe {
    private CompatibilityProbe() {}

    public record Result(Android16PinAdapter adapter, String reason) {
        public boolean supported() {
            return adapter != null;
        }
    }

    public static Result inspect(ClassLoader loader, int frameworkApi) {
        if (frameworkApi < 102) return new Result(null, "framework API below 102");
        try {
            return new Result(new Android16PinAdapter(loader), "supported");
        } catch (ReflectiveOperationException | RuntimeException | LinkageError failure) {
            // Exception messages/objects are deliberately not logged.
            return new Result(null, failure.getClass().getSimpleName());
        }
    }
}
