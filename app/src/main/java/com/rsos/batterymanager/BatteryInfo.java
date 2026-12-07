package com.rsos.batterymanager;

public class BatteryInfo {
    private final int level;
    private final String status;
    private final boolean isCharging;
    private final String pluggedSource;
    private final double voltageVolts;
    private final int currentMilliAmperes;
    private final double powerWatts;
    private final double temperatureCelsius;
    private final String health;

    public BatteryInfo(int level, String status, boolean isCharging, String pluggedSource,
                       double voltageVolts, int currentMilliAmperes, double temperatureCelsius, String health) {
        this.level = level;
        this.status = status;
        this.isCharging = isCharging;
        this.pluggedSource = pluggedSource;
        this.voltageVolts = voltageVolts;
        this.currentMilliAmperes = currentMilliAmperes;
        this.temperatureCelsius = temperatureCelsius;
        this.health = health;
        // Power (Watts) = Voltage (V) * |Current (A)| -> Always positive magnitude
        this.powerWatts = voltageVolts * (Math.abs(currentMilliAmperes) / 1000.0);
    }

    public int getLevel() {
        return level;
    }

    public String getStatus() {
        return status;
    }

    public boolean isCharging() {
        return isCharging;
    }

    public String getPluggedSource() {
        return pluggedSource;
    }

    public double getVoltageVolts() {
        return voltageVolts;
    }

    public int getCurrentMilliAmperes() {
        return currentMilliAmperes;
    }

    public int getAbsoluteCurrentMilliAmperes() {
        return Math.abs(currentMilliAmperes);
    }

    public double getPowerWatts() {
        return powerWatts;
    }

    public double getTemperatureCelsius() {
        return temperatureCelsius;
    }

    public String getHealth() {
        return health;
    }
}
