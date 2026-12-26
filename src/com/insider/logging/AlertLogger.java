package com.insider.logging;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Objects;

public class AlertLogger {

    private static final DateTimeFormatter FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final Path DEFAULT_LOG_FILE = Paths.get("logs", "alerts.log");

    public static String formatAlert(String employeeId, String severity, String message) {
        String timestamp = LocalDateTime.now().format(FORMATTER);
        String safeEmp = normalizeField(employeeId, "UNKNOWN");
        String safeSeverity = normalizeField(severity, "INFO").toUpperCase();
        String safeMessage = Objects.toString(message, "").trim();

        return "[" + timestamp + "] [" + safeSeverity + "] [EMP:" + safeEmp + "] " + safeMessage;
    }

    public static void logAlert(String employeeId, String severity, String message) {
        String formatted = formatAlert(employeeId, severity, message);
        System.out.println(formatted);
        appendToFile(DEFAULT_LOG_FILE, formatted);
    }

    public static void logAlert(String employeeId, String severity, int riskScore, String message) {
        int clampedScore = Math.max(0, Math.min(100, riskScore));
        String enrichedMessage = message + " (Risk: " + clampedScore + "/100)";
        logAlert(employeeId, severity, enrichedMessage);
    }

    public static void logAlertToFile(Path logFile, String employeeId, String severity, String message) {
        String formatted = formatAlert(employeeId, severity, message);
        System.out.println(formatted);
        appendToFile(logFile, formatted);
    }

    private static void appendToFile(Path logFile, String line) {
        if (logFile == null) {
            return;
        }
        try {
            Path parent = logFile.getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
            Files.writeString(
                logFile,
                line + System.lineSeparator(),
                StandardCharsets.UTF_8,
                StandardOpenOption.CREATE,
                StandardOpenOption.APPEND
            );
        } catch (IOException ex) {
            System.err.println("[WARN] Impossible d'écrire dans le fichier de log (" + logFile + "): " + ex.getMessage());
        }
    }

    private static String normalizeField(String value, String fallback) {
        if (value == null) {
            return fallback;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? fallback : trimmed;
    }
}