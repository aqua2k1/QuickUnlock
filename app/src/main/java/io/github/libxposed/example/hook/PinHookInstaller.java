package io.github.libxposed.example.hook;

import android.graphics.Canvas;
import android.os.Looper;
import android.util.Log;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

import io.github.libxposed.api.XposedInterface.HookHandle;
import io.github.libxposed.api.XposedModule;
import io.github.libxposed.example.compat.Android16PinAdapter;
import io.github.libxposed.example.core.PinSession;

/** Installs atomically, delegates policy, and contains failures outside original system calls. */
public final class PinHookInstaller {
    private static final String TAG = "QuickUnlock";
    private final XposedModule module;
    private final Android16PinAdapter adapter;
    private final PinSession.IndicatorPolicy indicatorPolicy;
    private final List<HookHandle> hooks = new ArrayList<>();
    private final Map<Object, PinSession> controllers = new IdentityHashMap<>();
    private final Map<Object, PinSession> inputs = new IdentityHashMap<>();
    private boolean ready;

    private interface Callback {
        void run(Object receiver) throws ReflectiveOperationException;
    }

    public PinHookInstaller(XposedModule module, Android16PinAdapter adapter) {
        this(module, adapter, () -> true);
    }

    public PinHookInstaller(
            XposedModule module,
            Android16PinAdapter adapter,
            PinSession.IndicatorPolicy indicatorPolicy) {
        this.module = module;
        this.adapter = adapter;
        this.indicatorPolicy = indicatorPolicy;
    }

    public void install() {
        try {
            after(adapter.attached, this::bind);
            after(adapter.resumed, this::bind);
            before(adapter.paused, this::unbind);
            before(adapter.detached, this::unbind);
            after(adapter.userInput, receiver -> {
                PinSession session = controllers.get(receiver);
                if (session != null) session.onInputChanged();
            });
            after(adapter.resetInput, receiver -> {
                PinSession session = inputs.get(receiver);
                if (session != null) session.onReset();
            });
            after(adapter.updateUi, receiver -> {
                PinSession session = controllers.get(receiver);
                if (session != null) session.reapplyUi();
            });
            before(adapter.verify, receiver -> {
                PinSession session = controllers.get(receiver);
                // Includes hardware/manual confirmation and our own call. No duplicate task.
                if (session != null) session.cancelPending();
            });
            hooks.add(module.hook(adapter.drawInput).intercept(chain -> {
                PinSession session = ready ? inputs.get(chain.getThisObject()) : null;
                if (session != null) {
                    try {
                        requireMainThread();
                        if (session.draw((Canvas) chain.getArg(0))) return null;
                    } catch (ReflectiveOperationException | RuntimeException | LinkageError failure) {
                        failAll(failure);
                    }
                }
                return chain.proceed();
            }));
            ready = true;
            module.log(Log.INFO, TAG, "compatibility probe passed; hooks installed");
        } catch (RuntimeException | LinkageError failure) {
            failAll(failure);
        }
    }

    private void before(Method method, Callback callback) {
        hooks.add(module.hook(method).intercept(chain -> {
            safely(callback, chain.getThisObject());
            return chain.proceed();
        }));
    }

    private void after(Method method, Callback callback) {
        hooks.add(module.hook(method).intercept(chain -> {
            Object result = chain.proceed(); // Never swallow/retry the original operation.
            safely(callback, chain.getThisObject());
            return result;
        }));
    }

    private void safely(Callback callback, Object receiver) {
        if (!ready) return;
        try {
            requireMainThread();
            callback.run(receiver);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError failure) {
            failAll(failure);
        }
    }

    private void bind(Object controller) throws ReflectiveOperationException {
        if (!adapter.accepts(controller)) return;
        unbind(controller);
        Android16PinAdapter.BoundPin bound = adapter.bind(controller);
        if (bound == null) {
            module.log(Log.INFO, TAG, "session not eligible; original UI retained");
            return;
        }
        PinSession session = new PinSession(bound, (ignored, failure) -> failAll(failure), indicatorPolicy);
        // Register before mutating UI, so a partial activation is also recoverable.
        controllers.put(controller, session);
        inputs.put(bound.input, session);
        session.activate();
        module.log(Log.INFO, TAG, "PIN session activated");
    }

    private void unbind(Object controller) {
        PinSession session = controllers.remove(controller);
        if (session != null) {
            inputs.remove(session.pin.input);
            session.deactivate();
        }
    }

    private void failAll(Throwable failure) {
        ready = false;
        for (PinSession session : new ArrayList<>(controllers.values())) {
            try {
                unbind(session.pin.controller);
            } catch (RuntimeException | LinkageError ignored) {
                // Continue restoring the other sessions and removing hooks.
            }
        }
        controllers.clear();
        inputs.clear();
        for (HookHandle hook : hooks) {
            try {
                hook.unhook();
            } catch (RuntimeException | LinkageError ignored) {
                // Best effort; ready=false also makes surviving hooks transparent.
            }
        }
        hooks.clear();
        module.log(Log.ERROR, TAG, "disabled; " + failure.getClass().getSimpleName());
    }

    private static void requireMainThread() {
        if (Looper.myLooper() != Looper.getMainLooper()) {
            throw new IllegalStateException("unexpected callback thread");
        }
    }
}
