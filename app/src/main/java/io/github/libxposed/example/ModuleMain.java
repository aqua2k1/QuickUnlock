package io.github.libxposed.example;

import android.content.SharedPreferences;
import android.util.Log;

import io.github.libxposed.api.XposedModule;
import io.github.libxposed.example.compat.CompatibilityProbe;
import io.github.libxposed.example.hook.PinHookInstaller;

/** The only module entry point. Never injected into settings or system_server. */
public final class ModuleMain extends XposedModule {
    private static final String PREFS_NAME = "quickunlock_prefs";
    private static final String KEY_SHOW_INDICATOR = "show_indicator";

    private boolean systemUiProcess;
    private boolean attempted;
    private PinHookInstaller installer;
    private volatile boolean showIndicator = true;

    @Override
    public void onModuleLoaded(ModuleLoadedParam param) {
        systemUiProcess = "com.android.systemui".equals(param.getProcessName());
    }

    @Override
    public void onPackageReady(PackageReadyParam param) {
        if (!systemUiProcess || attempted
                || !"com.android.systemui".equals(param.getPackageName())) return;
        attempted = true;

        try {
            SharedPreferences prefs = getRemotePreferences(PREFS_NAME);
            showIndicator = prefs.getBoolean(KEY_SHOW_INDICATOR, true);
            prefs.registerOnSharedPreferenceChangeListener((sp, key) -> {
                if (KEY_SHOW_INDICATOR.equals(key)) {
                    showIndicator = sp.getBoolean(KEY_SHOW_INDICATOR, true);
                }
            });
        } catch (Throwable ignored) {
            showIndicator = true;
        }

        CompatibilityProbe.Result result =
                CompatibilityProbe.inspect(param.getClassLoader(), getApiVersion());
        if (!result.supported()) {
            log(Log.INFO, "QuickUnlock", "not enabled; " + result.reason());
            return;
        }
        installer = new PinHookInstaller(this, result.adapter(), () -> showIndicator);
        installer.install();
    }
}
