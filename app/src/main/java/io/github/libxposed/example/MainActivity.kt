package io.github.libxposed.example

import android.app.Activity
import android.os.Bundle
import io.github.libxposed.example.databinding.ActivityMainBinding
import io.github.libxposed.service.XposedService

/** Framework connectivity only; this screen does not claim a PIN session is active. */
class MainActivity : Activity(), App.ServiceStateListener {
    companion object {
        const val PREFS_NAME = "quickunlock_prefs"
        const val KEY_SHOW_INDICATOR = "show_indicator"
    }

    private lateinit var binding: ActivityMainBinding
    private var updatingSwitch = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.switchShowIndicator.setOnCheckedChangeListener { _, isChecked ->
            if (updatingSwitch) return@setOnCheckedChangeListener
            val service = App.mService ?: return@setOnCheckedChangeListener
            try {
                service.getRemotePreferences(PREFS_NAME)
                    .edit()
                    .putBoolean(KEY_SHOW_INDICATOR, isChecked)
                    .apply()
            } catch (_: Throwable) {
            }
        }
    }

    override fun onStart() {
        super.onStart()
        App.addServiceStateListener(this, true)
    }

    override fun onStop() {
        App.removeServiceStateListener(this)
        super.onStop()
    }

    override fun onServiceStateChanged(service: XposedService?) {
        runOnUiThread {
            binding.status.text = if (service == null) {
                getString(R.string.framework_disconnected)
            } else {
                getString(R.string.framework_connected, service.frameworkName, service.apiVersion)
            }
            binding.scope.text = getString(
                R.string.module_scope,
                service?.scope?.joinToString() ?: getString(R.string.unavailable)
            )
            updatingSwitch = true
            if (service == null) {
                binding.switchShowIndicator.isEnabled = false
            } else {
                binding.switchShowIndicator.isEnabled = true
                val show = try {
                    service.getRemotePreferences(PREFS_NAME).getBoolean(KEY_SHOW_INDICATOR, true)
                } catch (_: Throwable) {
                    true
                }
                binding.switchShowIndicator.isChecked = show
            }
            updatingSwitch = false
        }
    }
}
