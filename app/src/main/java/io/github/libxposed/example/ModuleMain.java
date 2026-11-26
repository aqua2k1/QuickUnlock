package io.github.libxposed.example;

import android.util.Log;

import io.github.libxposed.api.XposedModule;
import io.github.libxposed.example.compat.CompatibilityProbe;
import io.github.libxposed.example.hook.PinHookInstaller;

/** The only module entry point. Never injected into settings or system_server. */
public final class ModuleMain extends XposedModule {
    private boolean systemUiProcess;
    private boolean attempted;
    private PinHookInstaller installer;

    @Override
    public void onModuleLoaded(ModuleLoadedParam param) {
        systemUiProcess = "com.android.systemui".equals(param.getProcessName());
    }

    @Override
    public void onPackageReady(PackageReadyParam param) {
        if (!systemUiProcess || attempted
                || !"com.android.systemui".equals(param.getPackageName())) return;
        attempted = true;

        CompatibilityProbe.Result result =
                CompatibilityProbe.inspect(param.getClassLoader(), getApiVersion());
        if (!result.supported()) {
            log(Log.INFO, "QuickUnlock", "not enabled; " + result.reason());
            return;
        }
        installer = new PinHookInstaller(this, result.adapter());
        installer.install();
    }
}
