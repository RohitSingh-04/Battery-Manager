package com.rsos.batterymanager;

import android.content.Context;
import android.content.SharedPreferences;

public class PreferencesManager {
    private static final String PREF_NAME = "battery_manager_prefs";
    private static final String KEY_START_THRESHOLD = "start_threshold";
    private static final String KEY_STOP_THRESHOLD = "stop_threshold";
    private static final String KEY_SERVICE_RUNNING = "service_running";
    private static final String KEY_CHARGING_MANUALLY_STOPPED = "charging_manually_stopped";

    private final SharedPreferences prefs;

    public PreferencesManager(Context context) {
        prefs = context.getApplicationContext().getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
    }

    public int getStartThreshold() {
        return prefs.getInt(KEY_START_THRESHOLD, 20);
    }

    public void setStartThreshold(int value) {
        prefs.edit().putInt(KEY_START_THRESHOLD, value).apply();
    }

    public int getStopThreshold() {
        return prefs.getInt(KEY_STOP_THRESHOLD, 80);
    }

    public void setStopThreshold(int value) {
        prefs.edit().putInt(KEY_STOP_THRESHOLD, value).apply();
    }

    public boolean isServiceRunning() {
        return prefs.getBoolean(KEY_SERVICE_RUNNING, false);
    }

    public void setServiceRunning(boolean running) {
        prefs.edit().putBoolean(KEY_SERVICE_RUNNING, running).apply();
    }

    public boolean isChargingManuallyStopped() {
        return prefs.getBoolean(KEY_CHARGING_MANUALLY_STOPPED, false);
    }

    public void setChargingManuallyStopped(boolean stopped) {
        prefs.edit().putBoolean(KEY_CHARGING_MANUALLY_STOPPED, stopped).apply();
    }

    public boolean isRebootProtectionEnabled() {
        return prefs.getBoolean("reboot_protection", false);
    }

    public void setRebootProtectionEnabled(boolean enabled) {
        prefs.edit().putBoolean("reboot_protection", enabled).apply();
    }
}
