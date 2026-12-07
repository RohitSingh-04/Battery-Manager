package com.rsos.batterymanager;

import android.Manifest;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Bundle;
import android.widget.ProgressBar;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.chip.Chip;

import java.util.Locale;
import java.util.concurrent.Executors;

public class MainActivity extends AppCompatActivity implements BatteryMonitorService.BatteryUpdateListener {

    private Chip chipRootStatus;
    private TextView tvBatteryPercentage;
    private TextView tvBatteryStatus;
    private ProgressBar progressBarBattery;
    private TextView tvVoltage;
    private TextView tvCurrent;
    private TextView tvPower;
    private TextView tvHealthTemp;

    private TextView tvStartValue;
    private MaterialButton btnStartMinus;
    private MaterialButton btnStartPlus;
    private SeekBar seekBarStartThreshold;

    private TextView tvStopValue;
    private MaterialButton btnStopMinus;
    private MaterialButton btnStopPlus;
    private SeekBar seekBarStopThreshold;

    private MaterialButton btnPreset2080;
    private MaterialButton btnPreset1585;
    private MaterialButton btnPreset1090;

    private com.google.android.material.materialswitch.MaterialSwitch switchRebootProtection;

    private MaterialButton btnToggleService;
    private TextView tvServiceStatusDescription;

    private PreferencesManager preferencesManager;
    private BroadcastReceiver backupBatteryReceiver;

    private final ActivityResultLauncher<String> requestPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), isGranted -> {
                if (isGranted) {
                    startBatteryService();
                } else {
                    Toast.makeText(this, "Notification permission required for background monitoring", Toast.LENGTH_SHORT).show();
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.enableEdgeToEdge(getWindow());
        setContentView(R.layout.activity_main);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        preferencesManager = new PreferencesManager(this);

        initViews();
        setupThresholdSeekBars();
        setupPlusMinusButtons();
        setupPresetButtons();
        setupRebootProtectionSwitch();
        setupToggleButton();

        checkRootAccess();
    }

    private void initViews() {
        chipRootStatus = findViewById(R.id.chipRootStatus);
        tvBatteryPercentage = findViewById(R.id.tvBatteryPercentage);
        tvBatteryStatus = findViewById(R.id.tvBatteryStatus);
        progressBarBattery = findViewById(R.id.progressBarBattery);
        tvVoltage = findViewById(R.id.tvVoltage);
        tvCurrent = findViewById(R.id.tvCurrent);
        tvPower = findViewById(R.id.tvPower);
        tvHealthTemp = findViewById(R.id.tvHealthTemp);

        tvStartValue = findViewById(R.id.tvStartValue);
        btnStartMinus = findViewById(R.id.btnStartMinus);
        btnStartPlus = findViewById(R.id.btnStartPlus);
        seekBarStartThreshold = findViewById(R.id.seekBarStartThreshold);

        tvStopValue = findViewById(R.id.tvStopValue);
        btnStopMinus = findViewById(R.id.btnStopMinus);
        btnStopPlus = findViewById(R.id.btnStopPlus);
        seekBarStopThreshold = findViewById(R.id.seekBarStopThreshold);

        btnPreset2080 = findViewById(R.id.btnPreset2080);
        btnPreset1585 = findViewById(R.id.btnPreset1585);
        btnPreset1090 = findViewById(R.id.btnPreset1090);

        switchRebootProtection = findViewById(R.id.switchRebootProtection);

        btnToggleService = findViewById(R.id.btnToggleService);
        tvServiceStatusDescription = findViewById(R.id.tvServiceStatusDescription);
    }

    private void checkRootAccess() {
        Executors.newSingleThreadExecutor().execute(() -> {
            boolean root = RootUtils.isRootAvailable();
            runOnUiThread(() -> {
                if (root) {
                    chipRootStatus.setText(R.string.root_granted);
                    chipRootStatus.setChipBackgroundColor(ColorStateList.valueOf(ContextCompat.getColor(this, R.color.root_granted)));
                } else {
                    chipRootStatus.setText(R.string.root_not_granted);
                    chipRootStatus.setChipBackgroundColor(ColorStateList.valueOf(ContextCompat.getColor(this, R.color.root_missing)));
                }
            });
        });
    }

    private void setupThresholdSeekBars() {
        int startVal = preferencesManager.getStartThreshold();
        int stopVal = preferencesManager.getStopThreshold();

        seekBarStartThreshold.setProgress(startVal);
        seekBarStopThreshold.setProgress(stopVal);

        updateStartValueText(startVal);
        updateStopValueText(stopVal);

        seekBarStartThreshold.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (fromUser) {
                    int currentStop = seekBarStopThreshold.getProgress();
                    if (progress >= currentStop) {
                        progress = Math.max(0, currentStop - 1);
                        seekBar.setProgress(progress);
                    }
                    preferencesManager.setStartThreshold(progress);
                    updateStartValueText(progress);
                }
            }

            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {
                triggerThresholdReevaluation();
            }
        });

        seekBarStopThreshold.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (fromUser) {
                    int currentStart = seekBarStartThreshold.getProgress();
                    if (progress <= currentStart) {
                        progress = Math.min(100, currentStart + 1);
                        seekBar.setProgress(progress);
                    }
                    preferencesManager.setStopThreshold(progress);
                    updateStopValueText(progress);
                }
            }

            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {
                triggerThresholdReevaluation();
            }
        });
    }

    private void setupPlusMinusButtons() {
        btnStartMinus.setOnClickListener(v -> {
            int currentStart = seekBarStartThreshold.getProgress();
            int newStart = Math.max(0, currentStart - 1);
            seekBarStartThreshold.setProgress(newStart);
            preferencesManager.setStartThreshold(newStart);
            updateStartValueText(newStart);
            triggerThresholdReevaluation();
        });

        btnStartPlus.setOnClickListener(v -> {
            int currentStart = seekBarStartThreshold.getProgress();
            int currentStop = seekBarStopThreshold.getProgress();
            int newStart = Math.min(currentStop - 1, currentStart + 1);
            seekBarStartThreshold.setProgress(newStart);
            preferencesManager.setStartThreshold(newStart);
            updateStartValueText(newStart);
            triggerThresholdReevaluation();
        });

        btnStopMinus.setOnClickListener(v -> {
            int currentStart = seekBarStartThreshold.getProgress();
            int currentStop = seekBarStopThreshold.getProgress();
            int newStop = Math.max(currentStart + 1, currentStop - 1);
            seekBarStopThreshold.setProgress(newStop);
            preferencesManager.setStopThreshold(newStop);
            updateStopValueText(newStop);
            triggerThresholdReevaluation();
        });

        btnStopPlus.setOnClickListener(v -> {
            int currentStop = seekBarStopThreshold.getProgress();
            int newStop = Math.min(100, currentStop + 1);
            seekBarStopThreshold.setProgress(newStop);
            preferencesManager.setStopThreshold(newStop);
            updateStopValueText(newStop);
            triggerThresholdReevaluation();
        });
    }

    private void setupPresetButtons() {
        btnPreset2080.setOnClickListener(v -> setThresholds(20, 80));
        btnPreset1585.setOnClickListener(v -> setThresholds(15, 85));
        btnPreset1090.setOnClickListener(v -> setThresholds(10, 90));
    }

    private void setThresholds(int start, int stop) {
        seekBarStartThreshold.setProgress(start);
        seekBarStopThreshold.setProgress(stop);
        preferencesManager.setStartThreshold(start);
        preferencesManager.setStopThreshold(stop);
        updateStartValueText(start);
        updateStopValueText(stop);
        triggerThresholdReevaluation();
    }

    private void triggerThresholdReevaluation() {
        if (BatteryMonitorService.isRunning() && BatteryMonitorService.getLatestBatteryInfo() != null) {
            BatteryMonitorService.resetChargingState();
            int level = BatteryMonitorService.getLatestBatteryInfo().getLevel();
            int startLimit = preferencesManager.getStartThreshold();
            boolean shouldEnable = (level <= startLimit);
            RootUtils.setChargingEnabledAsync(shouldEnable);
        }
    }

    private void updateStartValueText(int value) {
        tvStartValue.setText(String.format(Locale.getDefault(), "%d%%", value));
    }

    private void updateStopValueText(int value) {
        tvStopValue.setText(String.format(Locale.getDefault(), "%d%%", value));
    }

    private void setupRebootProtectionSwitch() {
        if (switchRebootProtection != null) {
            switchRebootProtection.setChecked(preferencesManager.isRebootProtectionEnabled());
            switchRebootProtection.setOnCheckedChangeListener((buttonView, isChecked) -> {
                preferencesManager.setRebootProtectionEnabled(isChecked);
                Toast.makeText(this, isChecked ? "Reboot protection enabled" : "Reboot protection disabled", Toast.LENGTH_SHORT).show();
            });
        }
    }

    private boolean checkAndEvaluateServiceState() {
        boolean isRunning = BatteryMonitorService.isRunning();
        if (!isRunning) {
            if (preferencesManager.isRebootProtectionEnabled() && preferencesManager.isServiceRunning()) {
                startBatteryService();
                return true;
            } else {
                preferencesManager.setServiceRunning(false);
                RootUtils.setChargingEnabledAsync(true);
            }
        }
        return isRunning;
    }

    private void setupToggleButton() {
        boolean isRunning = checkAndEvaluateServiceState();
        updateButtonState(isRunning);

        btnToggleService.setOnClickListener(v -> {
            boolean running = BatteryMonitorService.isRunning();
            if (running) {
                stopBatteryService();
            } else {
                checkPermissionAndStartService();
            }
        });
    }

    private void updateButtonState(boolean isRunning) {
        if (isRunning) {
            btnToggleService.setText(R.string.stop_service);
            btnToggleService.setBackgroundTintList(ColorStateList.valueOf(ContextCompat.getColor(this, R.color.red_stop)));
            btnToggleService.setIconResource(R.drawable.ic_pause);
            tvServiceStatusDescription.setText("Service active: Automatically controls charging between selected limits.");
        } else {
            btnToggleService.setText(R.string.start_service);
            btnToggleService.setBackgroundTintList(ColorStateList.valueOf(ContextCompat.getColor(this, R.color.green_start)));
            btnToggleService.setIconResource(R.drawable.ic_play);
            tvServiceStatusDescription.setText("Tap to start automated battery charging control service.");
        }
    }

    private void checkPermissionAndStartService() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                    != PackageManager.PERMISSION_GRANTED) {
                requestPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS);
                return;
            }
        }
        startBatteryService();
    }

    private void startBatteryService() {
        Intent serviceIntent = new Intent(this, BatteryMonitorService.class);
        ContextCompat.startForegroundService(this, serviceIntent);
        updateButtonState(true);
        Toast.makeText(this, "Battery Monitor Service Started", Toast.LENGTH_SHORT).show();
    }

    private void stopBatteryService() {
        Intent serviceIntent = new Intent(this, BatteryMonitorService.class);
        stopService(serviceIntent);
        updateButtonState(false);
        Toast.makeText(this, "Battery Monitor Service Stopped", Toast.LENGTH_SHORT).show();
    }

    @Override
    protected void onStart() {
        super.onStart();
        BatteryMonitorService.setBatteryUpdateListener(this);
        registerBackupReceiver();
        boolean isRunning = checkAndEvaluateServiceState();
        updateButtonState(isRunning);
    }

    @Override
    protected void onStop() {
        super.onStop();
        BatteryMonitorService.setBatteryUpdateListener(null);
        unregisterBackupReceiver();
    }

    private void registerBackupReceiver() {
        backupBatteryReceiver = new BroadcastReceiver() {
            @Override
            public void onReceive(Context context, Intent intent) {
                if (Intent.ACTION_BATTERY_CHANGED.equals(intent.getAction())) {
                    readBatteryDirectly(intent);
                }
            }
        };
        registerReceiver(backupBatteryReceiver, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
    }

    private void unregisterBackupReceiver() {
        if (backupBatteryReceiver != null) {
            try {
                unregisterReceiver(backupBatteryReceiver);
            } catch (Exception ignored) {}
        }
    }

    private void readBatteryDirectly(Intent intent) {
        if (BatteryMonitorService.isRunning() && BatteryMonitorService.getLatestBatteryInfo() != null) {
            onBatteryUpdate(BatteryMonitorService.getLatestBatteryInfo());
            return;
        }

        int level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
        int scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1);
        int pct = (level >= 0 && scale > 0) ? (level * 100 / scale) : 0;

        int statusInt = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1);
        boolean isCharging = (statusInt == BatteryManager.BATTERY_STATUS_CHARGING);
        String statusStr;
        switch (statusInt) {
            case BatteryManager.BATTERY_STATUS_CHARGING: statusStr = "Charging"; break;
            case BatteryManager.BATTERY_STATUS_DISCHARGING: statusStr = "Discharging"; break;
            case BatteryManager.BATTERY_STATUS_FULL: statusStr = "Full"; break;
            case BatteryManager.BATTERY_STATUS_NOT_CHARGING: statusStr = "Not Charging"; break;
            default: statusStr = "Unknown"; break;
        }

        int plugged = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, -1);
        String pluggedStr = (plugged > 0) ? "Charging" : "Battery";

        int voltagemV = intent.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0);
        double voltageV = voltagemV / 1000.0;

        BatteryManager bm = (BatteryManager) getSystemService(Context.BATTERY_SERVICE);
        int currentmA = 0;
        if (bm != null) {
            int uA = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW);
            currentmA = Math.abs(uA) > 10000 ? uA / 1000 : uA;
        }

        int tempTenths = intent.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0);
        double tempC = tempTenths / 10.0;

        BatteryInfo info = new BatteryInfo(pct, statusStr, isCharging, pluggedStr, voltageV, currentmA, tempC, "Good");
        onBatteryUpdate(info);
    }

    @Override
    public void onBatteryUpdate(BatteryInfo info) {
        if (info == null) return;
        runOnUiThread(() -> {
            tvBatteryPercentage.setText(String.format(Locale.getDefault(), "%d%%", info.getLevel()));
            progressBarBattery.setProgress(info.getLevel());

            tvBatteryStatus.setText(info.getStatus());
            if (info.isCharging()) {
                tvBatteryStatus.setTextColor(ContextCompat.getColor(this, R.color.status_charging));
            } else if ("Full".equalsIgnoreCase(info.getStatus())) {
                tvBatteryStatus.setTextColor(ContextCompat.getColor(this, R.color.status_full));
            } else {
                tvBatteryStatus.setTextColor(ContextCompat.getColor(this, R.color.status_discharging));
            }

            tvVoltage.setText(String.format(Locale.getDefault(), "%.2f V", info.getVoltageVolts()));
            tvCurrent.setText(String.format(Locale.getDefault(), "%d mA", info.getCurrentMilliAmperes()));
            tvPower.setText(String.format(Locale.getDefault(), "%.2f W", info.getPowerWatts()));
            tvHealthTemp.setText(String.format(Locale.getDefault(), "%.1f°C • %s", info.getTemperatureCelsius(), info.getHealth()));
        });
    }
}
