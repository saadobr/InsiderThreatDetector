package com.insider.model;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;

public class UserActivity {

    public static final String ACTION_LOGIN = "LOGIN";
    public static final String ACTION_FILE_COPY = "FILE_COPY";
    public static final String ACTION_SENSITIVE_ACCESS = "SENSITIVE_ACCESS";
    public static final String ACTION_USB_EXPORT = "USB_EXPORT";
    public static final List<String> SUPPORTED_ACTIONS = List.of(
            ACTION_LOGIN,
            ACTION_FILE_COPY,
            ACTION_SENSITIVE_ACCESS,
            ACTION_USB_EXPORT
    );

    private final String employeeId;
    private final String actionType;
    private final double dataVolumeMb;
    private final LocalDateTime timestamp;

    public UserActivity(String employeeId, String actionType, double dataVolumeMb, LocalDateTime timestamp) {
        if (employeeId == null || employeeId.isBlank()) {
            throw new IllegalArgumentException("employeeId ne peut pas être vide");
        }
        if (containsCsvControlChar(employeeId)) {
            throw new IllegalArgumentException("employeeId ne peut pas contenir de virgule ou de retour à la ligne");
        }
        if (actionType == null || actionType.isBlank()) {
            throw new IllegalArgumentException("actionType ne peut pas être vide");
        }
        if (containsCsvControlChar(actionType)) {
            throw new IllegalArgumentException("actionType ne peut pas contenir de virgule ou de retour à la ligne");
        }
        if (Double.isNaN(dataVolumeMb) || Double.isInfinite(dataVolumeMb) || dataVolumeMb < 0) {
            throw new IllegalArgumentException("dataVolumeMb doit être un nombre fini positif ou nul");
        }
        this.employeeId = employeeId.trim();
        this.actionType = actionType.trim().toUpperCase();
        this.dataVolumeMb = dataVolumeMb;
        this.timestamp = timestamp != null ? timestamp : LocalDateTime.now();
    }

    private static boolean containsCsvControlChar(String value) {
        return value.indexOf(',') >= 0 || value.indexOf('\r') >= 0 || value.indexOf('\n') >= 0;
    }

    public String getEmployeeId() {
        return employeeId;
    }

    public String getActionType() {
        return actionType;
    }

    public double getDataVolumeMb() {
        return dataVolumeMb;
    }

    public LocalDateTime getTimestamp() {
        return timestamp;
    }

    public boolean isOffHours() {
        int hour = timestamp.getHour();
        return hour < 6 || hour >= 22;
    }

    public boolean isSensitiveAction() {
        return ACTION_SENSITIVE_ACCESS.equals(actionType) || ACTION_USB_EXPORT.equals(actionType);
    }

    public static String csvHeader() {
        return "employeeId,actionType,dataVolumeMb,timestamp";
    }

    public String toCsv() {
        return String.join(",",
                employeeId,
                actionType,
                String.valueOf(dataVolumeMb),
                timestamp.toString()
        );
    }

    public static UserActivity fromCsv(String line) {
        if (line == null || line.isBlank()) {
            throw new IllegalArgumentException("Ligne CSV vide");
        }
        String[] parts = line.split(",", -1);
        if (parts.length != 4) {
            throw new IllegalArgumentException("Ligne CSV invalide (4 colonnes attendues) : " + line);
        }
        String empId = parts[0].trim();
        String action = parts[1].trim();
        double volume = Double.parseDouble(parts[2].trim());
        LocalDateTime ts = LocalDateTime.parse(parts[3].trim());
        return new UserActivity(empId, action, volume, ts);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof UserActivity that)) return false;
        return Double.compare(that.dataVolumeMb, dataVolumeMb) == 0
                && Objects.equals(employeeId, that.employeeId)
                && Objects.equals(actionType, that.actionType)
                && Objects.equals(timestamp, that.timestamp);
    }

    @Override
    public int hashCode() {
        return Objects.hash(employeeId, actionType, dataVolumeMb, timestamp);
    }

    @Override
    public String toString() {
        return "UserActivity [Emp=" + employeeId
                + ", Action=" + actionType
                + ", Volume=" + dataVolumeMb + "MB"
                + ", Time=" + timestamp + "]";
    }
}