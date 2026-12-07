package com.rsos.batterymanager;

import android.util.Log;

import java.io.BufferedReader;
import java.io.DataOutputStream;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class RootUtils {
    private static final String TAG = "RootUtils";
    private static final ExecutorService executor = Executors.newSingleThreadExecutor();

    private static Boolean currentChargingState = null;

    private static final String[] CHARGING_NODES = {
            "/sys/class/power_supply/battery/charging_enabled",
            "/sys/class/power_supply/battery/battery_charging_enabled",
            "/sys/class/power_supply/main/charging_enabled"
    };

    public static void resetStateCache() {
        currentChargingState = null;
    }

    public static boolean isRootAvailable() {
        try {
            Process process = Runtime.getRuntime().exec(new String[]{"su", "-c", "id"});
            BufferedReader in = new BufferedReader(new InputStreamReader(process.getInputStream()));
            String line = in.readLine();
            int exitCode = process.waitFor();
            return exitCode == 0 && line != null && line.contains("uid=0");
        } catch (Exception e) {
            Log.e(TAG, "Root check failed", e);
            return false;
        }
    }

    public static void setChargingEnabledAsync(boolean enable) {
        executor.execute(() -> setChargingEnabledSync(enable));
    }

    public static boolean setChargingEnabledSync(boolean enable) {
        if (currentChargingState != null && currentChargingState == enable) {
            Log.d(TAG, "Charging state already " + (enable ? "ENABLED" : "DISABLED") + ". Skipping command.");
            return true;
        }

        List<String> commands = new ArrayList<>();
        String val = enable ? "1" : "0";

        for (String node : CHARGING_NODES) {
            commands.add("if [ -f " + node + " ]; then echo " + val + " > " + node + "; chmod 666 " + node + "; fi");
        }

        boolean success = executeRootCommands(commands.toArray(new String[0]));
        if (success) {
            currentChargingState = enable;
            Log.d(TAG, "Successfully set charging enabled = " + enable);
        }
        return success;
    }

    public static boolean executeRootCommands(String... commands) {
        Process process = null;
        DataOutputStream os = null;
        try {
            process = Runtime.getRuntime().exec("su");
            os = new DataOutputStream(process.getOutputStream());
            for (String cmd : commands) {
                os.writeBytes(cmd + "\n");
            }
            os.writeBytes("exit\n");
            os.flush();
            int exitCode = process.waitFor();
            return exitCode == 0;
        } catch (Exception e) {
            Log.e(TAG, "Error executing root command", e);
            return false;
        } finally {
            if (os != null) {
                try {
                    os.close();
                } catch (Exception ignored) {}
            }
            if (process != null) {
                process.destroy();
            }
        }
    }
}
