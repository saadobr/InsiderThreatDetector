package com.insider.logging;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

public class AlertLogger {

    private static final DateTimeFormatter FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final Path DEFAULT_LOG_FILE = Paths.get("logs", "alerts.log");

    public static Path getDefaultLogFile() {
        return DEFAULT_LOG_FILE;
    }

    public static String formatAlert(String employeeId, String severity, String message) {
        String timestamp = LocalDateTime.now().format(FORMATTER);
        String safeEmp = normalizeField(employeeId, "UNKNOWN");
        String safeSeverity = normalizeField(severity, "INFO").toUpperCase();
        String safeMessage = sanitizeLineBreaks(Objects.toString(message, "")).trim();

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

    public static List<String> readRecentAlerts(int limit) {
        return readRecentAlerts(DEFAULT_LOG_FILE, limit);
    }

    public static List<String> readRecentAlerts(Path logFile, int limit) {
        if (limit <= 0 || logFile == null || !Files.exists(logFile)) {
            return Collections.emptyList();
        }
        try {
            List<String> nonBlankLines = Files.readAllLines(logFile, StandardCharsets.UTF_8).stream()
                    .filter(line -> line != null && !line.isBlank())
                    .toList();
            int fromIndex = Math.max(0, nonBlankLines.size() - limit);
            return List.copyOf(nonBlankLines.subList(fromIndex, nonBlankLines.size()));
        } catch (IOException ex) {
            System.err.println("[WARN] Impossible de lire le fichier de log (" + logFile + "): " + ex.getMessage());
            return Collections.emptyList();
        }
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
        String sanitized = sanitizeLineBreaks(value).trim();
        return sanitized.isEmpty() ? fallback : sanitized;
    }

    private static String sanitizeLineBreaks(String value) {
        return value.replace('\r', ' ').replace('\n', ' ');
    }
}