package com.rsos.batterymanager;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.util.Log;

import androidx.core.content.ContextCompat;

public class BootReceiver extends BroadcastReceiver {
    private static final String TAG = "BootReceiver";

    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent == null) return;
        String action = intent.getAction();
        Log.d(TAG, "onReceive: action=" + action);

        if (Intent.ACTION_BOOT_COMPLETED.equals(action) ||
                Intent.ACTION_MY_PACKAGE_REPLACED.equals(action) ||
                "android.intent.action.QUICKBOOT_POWERON".equals(action)) {

            PreferencesManager prefs = new PreferencesManager(context);
            boolean rebootProtection = prefs.isRebootProtectionEnabled();
            boolean wasServiceRunning = prefs.isServiceRunning();

            Log.d(TAG, "Boot event processed. rebootProtection=" + rebootProtection + ", wasServiceRunning=" + wasServiceRunning);

            if (rebootProtection && wasServiceRunning) {
                Log.d(TAG, "Reboot protection is ENABLED. Starting BatteryMonitorService on boot.");
                Intent serviceIntent = new Intent(context, BatteryMonitorService.class);
                try {
                    ContextCompat.startForegroundService(context, serviceIntent);
                } catch (Exception e) {
                    Log.e(TAG, "Failed to start BatteryMonitorService on boot", e);
                }
            } else {
                Log.d(TAG, "Reboot protection is DISABLED or service was not active. Resetting service state.");
                prefs.setServiceRunning(false);
                RootUtils.setChargingEnabledAsync(true);
            }
        }
    }
}
