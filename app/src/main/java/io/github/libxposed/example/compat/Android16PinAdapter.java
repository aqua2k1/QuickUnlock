package io.github.libxposed.example.compat;

import android.graphics.Canvas;
import android.os.Build;
import android.view.View;
import android.view.ViewGroup;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

/** Reflective boundary for the inspected Android 16 / LineageOS legacy PIN bouncer. */
public final class Android16PinAdapter {
    public final Class<?> controllerClass;
    public final Method attached;
    public final Method detached;
    public final Method resumed;
    public final Method paused;
    public final Method userInput;
    public final Method resetInput;
    public final Method drawInput;
    public final Method updateUi;
    public final Method verify;

    private final Field entry;
    private final Field root;
    private final Field ok;
    private final Field backspace;
    private final Field text;
    private final Field drawColor;
    private final Field shape;
    private final Field lockUtils;
    private final Field selectedUser;
    private final Field isResumed;
    private final Field dismissing;
    private final Field lockedOut;
    private final Field pendingCheck;
    private final Method getSelectedUser;
    private final Method getPinLength;
    private final Method nativeAutoConfirm;
    private final Method failedAttempts;
    private final Method shapeView;

    public Android16PinAdapter(ClassLoader loader) throws ReflectiveOperationException {
        if (Build.VERSION.SDK_INT != 36) {
            throw new UnsupportedOperationException("unsupported SDK");
        }
        controllerClass = Class.forName("com.android.keyguard.KeyguardPinViewController", false, loader);
        Class<?> password = Class.forName("com.android.keyguard.PasswordTextView", false, loader);
        attached = method(controllerClass, "onViewAttached");
        detached = method(controllerClass, "onViewDetached");
        resumed = method(controllerClass, "onResume", int.class);
        paused = method(controllerClass, "onPause");
        userInput = method(controllerClass, "onUserInput");
        resetInput = method(password, "reset", boolean.class, boolean.class);
        drawInput = method(password, "onDraw", Canvas.class);
        updateUi = method(controllerClass, "updateAutoConfirmationState");
        verify = method(controllerClass, "verifyPasswordAndUnlock");
        for (Method hook : new Method[]{attached, detached, resumed, paused, userInput,
                resetInput, drawInput, updateUi, verify}) {
            if (hook.getReturnType() != void.class) {
                throw new UnsupportedOperationException("unexpected hook signature");
            }
        }
        entry = field(controllerClass, "mPasswordEntry", password);
        root = field(controllerClass, "mView", View.class);
        ok = field(controllerClass, "mOkButton", View.class);
        backspace = field(controllerClass, "mBackspaceKey", View.class);
        text = field(password, "mText", String.class);
        drawColor = field(password, "mDrawColor", int.class);
        shape = field(password, "mPinShapeInput", null);
        lockUtils = field(controllerClass, "mLockPatternUtils", null);
        selectedUser = field(controllerClass, "mSelectedUserInteractor", null);
        isResumed = field(controllerClass, "mResumed", boolean.class);
        dismissing = field(controllerClass, "mDismissing", boolean.class);
        lockedOut = field(controllerClass, "mLockedOut", boolean.class);
        pendingCheck = field(controllerClass, "mPendingLockCheck", null);
        getSelectedUser = method(selectedUser.getType(), "getSelectedUserId");
        getPinLength = method(lockUtils.getType(), "getPinLength", int.class);
        nativeAutoConfirm = method(lockUtils.getType(), "isAutoPinConfirmEnabled", int.class);
        failedAttempts = method(lockUtils.getType(), "getCurrentFailedPasswordAttempts", int.class);
        shapeView = method(shape.getType(), "getView");
        if (getPinLength.getReturnType() != int.class
                || getSelectedUser.getReturnType() != int.class
                || nativeAutoConfirm.getReturnType() != boolean.class
                || failedAttempts.getReturnType() != int.class
                || !View.class.isAssignableFrom(shapeView.getReturnType())) {
            throw new UnsupportedOperationException("unexpected capability signature");
        }
    }

    public boolean accepts(Object controller) {
        // In particular, never attach to SIM PIN/PUK controllers sharing the base class.
        return controller != null && controller.getClass() == controllerClass;
    }

    public BoundPin bind(Object controller) throws ReflectiveOperationException {
        if (!accepts(controller)) return null;
        ViewGroup input = (ViewGroup) entry.get(controller);
        View page = (View) root.get(controller);
        View confirm = (View) ok.get(controller);
        View delete = (View) backspace.get(controller);
        Object utils = lockUtils.get(controller);
        int user = (int) getSelectedUser.invoke(selectedUser.get(controller));
        int length = (int) getPinLength.invoke(utils, user);
        if (length < 4 || (boolean) nativeAutoConfirm.invoke(utils, user)
                || (int) failedAttempts.invoke(utils, user) >= 5) {
            return null;
        }
        if (input == null || page == null || confirm == null || delete == null
                || utils == null || !page.isAttachedToWindow()
                || !input.isAttachedToWindow() || !confirm.hasOnClickListeners()
                || !delete.hasOnClickListeners()) {
            return null;
        }
        Object nativeShape = shape.get(input);
        if (nativeShape == null) return null;
        View shapeChild = (View) shapeView.invoke(nativeShape);
        // Only take over the inspected rendering structure. No arbitrary child hiding.
        if (input.getChildCount() != 1 || input.getChildAt(0) != shapeChild
                || shapeChild.getParent() != input) {
            return null;
        }
        BoundPin bound = new BoundPin(controller, input, page, confirm, delete,
                shapeChild, user, length);
        if (bound.inputLength() != 0) return null; // Never submit a pre-existing buffer.
        return bound;
    }

    public final class BoundPin {
        public final Object controller;
        public final ViewGroup input;
        public final View page;
        public final View confirm;
        public final View delete;
        public final View nativeShape;
        public final int userId;
        public final int targetLength;

        private BoundPin(Object controller, ViewGroup input, View page, View confirm,
                View delete, View nativeShape, int userId, int targetLength) {
            this.controller = controller;
            this.input = input;
            this.page = page;
            this.confirm = confirm;
            this.delete = delete;
            this.nativeShape = nativeShape;
            this.userId = userId;
            this.targetLength = targetLength;
        }

        public int inputLength() throws IllegalAccessException {
            // No copying, logging or retaining the system's credential buffer.
            return ((String) text.get(input)).length();
        }

        public int color() throws IllegalAccessException {
            return drawColor.getInt(input);
        }

        public boolean environmentStillValid() throws ReflectiveOperationException {
            Object utils = lockUtils.get(controller);
            return userId == (int) getSelectedUser.invoke(selectedUser.get(controller))
                    && targetLength == (int) getPinLength.invoke(utils, userId)
                    && !(boolean) nativeAutoConfirm.invoke(utils, userId)
                    && (int) failedAttempts.invoke(utils, userId) < 5
                    && input.getChildCount() == 1 && input.getChildAt(0) == nativeShape;
        }

        public boolean canSubmit() throws IllegalAccessException {
            return input.isAttachedToWindow() && input.isShown() && page.isShown()
                    && input.isEnabled() && isResumed.getBoolean(controller)
                    && !dismissing.getBoolean(controller) && !lockedOut.getBoolean(controller)
                    && pendingCheck.get(controller) == null;
        }

        public void submitUsingSystem() throws ReflectiveOperationException {
            verify.invoke(controller);
        }
    }

    private static Field field(Class<?> type, String name, Class<?> expected)
            throws ReflectiveOperationException {
        for (Class<?> current = type; current != null; current = current.getSuperclass()) {
            try {
                Field result = current.getDeclaredField(name);
                if (expected != null && !expected.isAssignableFrom(result.getType())) {
                    throw new UnsupportedOperationException("unexpected field type: " + name);
                }
                result.setAccessible(true);
                return result;
            } catch (NoSuchFieldException ignored) {
                // AOSP controllers declare several capabilities in their base classes.
            }
        }
        throw new NoSuchFieldException(name);
    }

    private static Method method(Class<?> type, String name, Class<?>... parameters)
            throws ReflectiveOperationException {
        for (Class<?> current = type; current != null; current = current.getSuperclass()) {
            try {
                Method result = current.getDeclaredMethod(name, parameters);
                result.setAccessible(true);
                return result;
            } catch (NoSuchMethodException ignored) {
                // Resolve once during the read-only capability probe.
            }
        }
        throw new NoSuchMethodException(name);
    }
}
