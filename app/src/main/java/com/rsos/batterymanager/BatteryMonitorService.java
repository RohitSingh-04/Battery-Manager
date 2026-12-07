package com.rsos.batterymanager;

import android.Manifest;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.os.BatteryManager;
import android.os.Build;
import android.os.IBinder;
import android.util.Log;

import androidx.core.app.ActivityCompat;
import androidx.core.app.NotificationCompat;

import java.util.Locale;

public class BatteryMonitorService extends Service {
    private static final String TAG = "BatteryMonitorService";
    public static final String ACTION_BATTERY_UPDATED = "com.rsos.batterymanager.ACTION_BATTERY_UPDATED";
    private static final String CHANNEL_ID = "battery_monitor_channel";
    private static final int NOTIFICATION_ID = 1001;

    private BatteryManager batteryManager;
    private PreferencesManager preferencesManager;
    private BroadcastReceiver batteryReceiver;

    private static BatteryInfo latestBatteryInfo;
    private static boolean isServiceActive = false;

    // Hysteresis charging state (null = uninitialized, true = allowed to charge, false = charging disabled)
    private static Boolean isChargingAllowed = null;

    public interface BatteryUpdateListener {
        void onBatteryUpdate(BatteryInfo info);
    }

    private static BatteryUpdateListener updateListener;

    public static void setBatteryUpdateListener(BatteryUpdateListener listener) {
        updateListener = listener;
        if (listener != null && latestBatteryInfo != null) {
            listener.onBatteryUpdate(latestBatteryInfo);
        }
    }

    public static BatteryInfo getLatestBatteryInfo() {
        return latestBatteryInfo;
    }

    public static boolean isRunning() {
        return isServiceActive;
    }

    public static void resetChargingState() {
        isChargingAllowed = null;
        RootUtils.resetStateCache();
    }

    @Override
    public void onCreate() {
        super.onCreate();
        batteryManager = (BatteryManager) getSystemService(Context.BATTERY_SERVICE);
        preferencesManager = new PreferencesManager(this);
        createNotificationChannel();
        startForeground(NOTIFICATION_ID, buildNotification("Monitoring battery..."));
        registerBatteryReceiver();
        isServiceActive = true;
        resetChargingState();
        preferencesManager.setServiceRunning(true);
        RootUtils.startForceStopWatcher(android.os.Process.myPid());
        Log.d(TAG, "BatteryMonitorService created");
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        startForeground(NOTIFICATION_ID, buildNotification("Monitoring battery..."));
        if (latestBatteryInfo != null) {
            checkThresholdsAndControlCharging(latestBatteryInfo.getLevel());
        }
        return START_STICKY;
    }

    @Override
    public void onTaskRemoved(Intent rootIntent) {
        super.onTaskRemoved(rootIntent);
        Log.d(TAG, "onTaskRemoved: App removed from recents, keeping service running");
        if (isServiceActive) {
            startForeground(NOTIFICATION_ID, buildNotification(
                    latestBatteryInfo != null ?
                            String.format(Locale.getDefault(), "%d%% | %s | %.2f V | %d mA | Limits: %d%% - %d%%",
                                    latestBatteryInfo.getLevel(), latestBatteryInfo.getStatus(),
                                    latestBatteryInfo.getVoltageVolts(), latestBatteryInfo.getCurrentMilliAmperes(),
                                    preferencesManager.getStartThreshold(), preferencesManager.getStopThreshold())
                            : "Monitoring battery..."
            ));
        }
    }

    private void registerBatteryReceiver() {
        batteryReceiver = new BroadcastReceiver() {
            @Override
            public void onReceive(Context context, Intent intent) {
                if (Intent.ACTION_BATTERY_CHANGED.equals(intent.getAction())) {
                    processBatteryIntent(intent);
                }
            }
        };
        IntentFilter filter = new IntentFilter(Intent.ACTION_BATTERY_CHANGED);
        registerReceiver(batteryReceiver, filter);
    }

    private void processBatteryIntent(Intent intent) {
        int level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
        int scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1);
        int pct = (level >= 0 && scale > 0) ? (level * 100 / scale) : 0;

        int statusInt = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1);
        boolean isCharging = (statusInt == BatteryManager.BATTERY_STATUS_CHARGING);
        String statusStr;
        switch (statusInt) {
            case BatteryManager.BATTERY_STATUS_CHARGING:
                statusStr = "Charging";
                break;
            case BatteryManager.BATTERY_STATUS_DISCHARGING:
                statusStr = "Discharging";
                break;
            case BatteryManager.BATTERY_STATUS_FULL:
                statusStr = "Full";
                break;
            case BatteryManager.BATTERY_STATUS_NOT_CHARGING:
                statusStr = "Not Charging";
                break;
            default:
                statusStr = "Unknown";
                break;
        }

        int plugged = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, -1);
        String pluggedStr;
        if (plugged == BatteryManager.BATTERY_PLUGGED_AC) {
            pluggedStr = "AC Charger";
        } else if (plugged == BatteryManager.BATTERY_PLUGGED_USB) {
            pluggedStr = "USB";
        } else if (plugged == BatteryManager.BATTERY_PLUGGED_WIRELESS) {
            pluggedStr = "Wireless";
        } else {
            pluggedStr = "Battery";
        }

        int voltagemV = intent.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0);
        double voltageV = voltagemV / 1000.0;

        int currentmA = 0;
        if (batteryManager != null) {
            int currentMicroAmps = batteryManager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW);
            if (Math.abs(currentMicroAmps) > 10000) {
                currentmA = currentMicroAmps / 1000;
            } else {
                currentmA = currentMicroAmps;
            }
        }

        int tempTenths = intent.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0);
        double tempC = tempTenths / 10.0;

        int healthInt = intent.getIntExtra(BatteryManager.EXTRA_HEALTH, BatteryManager.BATTERY_HEALTH_UNKNOWN);
        String healthStr;
        switch (healthInt) {
            case BatteryManager.BATTERY_HEALTH_GOOD: healthStr = "Good"; break;
            case BatteryManager.BATTERY_HEALTH_OVERHEAT: healthStr = "Overheat"; break;
            case BatteryManager.BATTERY_HEALTH_DEAD: healthStr = "Dead"; break;
            case BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE: healthStr = "Over Voltage"; break;
            default: healthStr = "Normal"; break;
        }

        latestBatteryInfo = new BatteryInfo(pct, statusStr, isCharging, pluggedStr, voltageV, currentmA, tempC, healthStr);

        checkThresholdsAndControlCharging(pct);

        updateNotification(latestBatteryInfo);

        if (updateListener != null) {
            updateListener.onBatteryUpdate(latestBatteryInfo);
        }

        Intent broadcast = new Intent(ACTION_BATTERY_UPDATED);
        sendBroadcast(broadcast);
    }

    public void checkThresholdsAndControlCharging(int currentLevel) {
        int startLimit = preferencesManager.getStartThreshold();
        int stopLimit = preferencesManager.getStopThreshold();

        Boolean targetState = isChargingAllowed;

        if (currentLevel >= stopLimit) {
            // Reached or exceeded stop limit -> DISABLE charging
            targetState = false;
            Log.d(TAG, "Battery level (" + currentLevel + "%) >= stop threshold (" + stopLimit + "%). Disabling charging.");
        } else if (currentLevel <= startLimit) {
            // Reached or fell below start limit -> ENABLE charging
            targetState = true;
            Log.d(TAG, "Battery level (" + currentLevel + "%) <= start threshold (" + startLimit + "%). Enabling charging.");
        } else {
            // Inside range (e.g. 50%, between 20% and 80%)
            if (targetState == null) {
                // Initial state when starting service inside range:
                // Do NOT charge unless it drops to <= startLimit!
                targetState = false;
                Log.d(TAG, "Battery level (" + currentLevel + "%) is inside range without start trigger. Disabling charging.");
            }
        }

        if (isChargingAllowed == null || !isChargingAllowed.equals(targetState)) {
            isChargingAllowed = targetState;
            RootUtils.setChargingEnabledAsync(isChargingAllowed);
        }
    }

    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(
                    CHANNEL_ID,
                    "Battery Manager Service",
                    NotificationManager.IMPORTANCE_LOW
            );
            channel.setDescription("Background battery monitoring and charging control");
            NotificationManager manager = getSystemService(NotificationManager.class);
            if (manager != null) {
                manager.createNotificationChannel(channel);
            }
        }
    }

    private void updateNotification(BatteryInfo info) {
        NotificationManager manager = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        if (manager != null) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    ActivityCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                return;
            }
            int startLimit = preferencesManager.getStartThreshold();
            int stopLimit = preferencesManager.getStopThreshold();
            String msg = String.format(Locale.getDefault(), "%d%% | %s | %.2f V | %d mA | Limits: %d%% - %d%%",
                    info.getLevel(), info.getStatus(), info.getVoltageVolts(), info.getCurrentMilliAmperes(), startLimit, stopLimit);
            manager.notify(NOTIFICATION_ID, buildNotification(msg));
        }
    }

    private Notification buildNotification(String message) {
        Intent intent = new Intent(this, MainActivity.class);
        PendingIntent pendingIntent = PendingIntent.getActivity(
                this, 0, intent, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT
        );

        return new NotificationCompat.Builder(this, CHANNEL_ID)
                .setContentTitle("Battery Manager Active")
                .setContentText(message)
                .setSmallIcon(R.drawable.ic_bolt)
                .setContentIntent(pendingIntent)
                .setOngoing(true)
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .build();
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        if (batteryReceiver != null) {
            try {
                unregisterReceiver(batteryReceiver);
            } catch (Exception ignored) {}
        }
        isServiceActive = false;
        resetChargingState();
        preferencesManager.setServiceRunning(false);
        // Restore hardware charging when monitoring service is stopped
        RootUtils.setChargingEnabledAsync(true);
        Log.d(TAG, "BatteryMonitorService destroyed, charging restored");
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
