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

    private static final ExecutorService executor =
            Executors.newSingleThreadExecutor();

    // Redmi Y3 charging input control
    private static final String CHARGING_NODE =
            "/sys/class/power_supply/battery/input_suspend";

    // Cached charging state: true = enabled, false = suspended
    private static Boolean currentChargingState = null;

    public static synchronized void resetStateCache() {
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

    public static void startForceStopWatcher(int pid) {
        executor.execute(() -> {
            String cmd = "nohup sh -c 'PID=" + pid + "; while kill -0 $PID 2>/dev/null; do sleep 2; done; echo 0 > \"" + CHARGING_NODE + "\"' >/dev/null 2>&1 &";
            executeRootCommands(cmd);
            Log.d(TAG, "Force stop watcher started for PID " + pid);
        });
    }

    public static void setChargingEnabledAsync(boolean enable) {
        executor.execute(() -> setChargingEnabledSync(enable));
    }

    public static synchronized boolean setChargingEnabledSync(boolean enable) {

        if (currentChargingState != null && currentChargingState.equals(enable)) {
            Log.d(TAG, "Charging state is already " + (enable ? "ENABLED" : "SUSPENDED") + ". Skipping redundant root command.");
            return true;
        }

        // input_suspend: 0 = enabled, 1 = suspended
        String value = enable ? "0" : "1";

        // Always write and verify the actual kernel state.
        // Do not trust the cached state because another process
        // or Android's power management may change it.

        List<String> commands = new ArrayList<>();

        commands.add("if [ ! -e '" + CHARGING_NODE + "' ]; then " + "echo 'ERROR: input_suspend node not found'; exit 2; fi");

        commands.add("printf '%s\\n' '" + value + "' > '" + CHARGING_NODE + "' || exit 3");

        commands.add("actual=$(cat '" + CHARGING_NODE + "')");

        commands.add("if [ \"$actual\" != '" + value + "' ]; then " + "echo 'ERROR: charging state verification failed'; " + "exit 4; fi");

        boolean success = executeRootCommands(
                commands.toArray(new String[0])
        );

        if (success) {
            currentChargingState = enable;

            Log.i(TAG, "Charging " + (enable ? "ENABLED" : "SUSPENDED") + " successfully. input_suspend=" + value);
        } else {
            currentChargingState = null;

            Log.e(TAG, "Failed to set charging state: " + enable);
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
            os.close();
            os = null;

            // Capture shell output and errors
            BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream()));

            String line;

            while ((line = reader.readLine()) != null) {
                Log.d(TAG, "ROOT: " + line);
            }

            int exitCode = process.waitFor();

            if (exitCode != 0) {
                Log.e(TAG, "Root command failed. Exit code: " + exitCode);
                return false;
            }

            return true;

        } catch (Exception e) {
            Log.e(TAG, "Error executing root command", e);
            return false;

        } finally {
            try {
                if (os != null) {
                    os.close();
                }
            } catch (Exception ignored) {
            }

            if (process != null) {
                process.destroy();
            }
        }
    }
}
