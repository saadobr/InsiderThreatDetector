package com.insider.cli;

import com.insider.analytics.BaselineProfile;
import com.insider.analytics.DeviationAnalyzer;
import com.insider.db.DatabaseManager;
import com.insider.logging.AlertLogger;
import com.insider.model.UserActivity;
import com.insider.ui.DesktopApp;

import java.io.BufferedReader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Scanner;
import java.util.stream.Collectors;

public class Main {

    private static final Path DEFAULT_SAMPLE_CSV = Paths.get("samples", "activities.csv");
    private static final int DEFAULT_ALERT_LIMIT = 20;

    private final DatabaseManager dbManager;
    private final List<UserActivity> activities;
    private final DeviationAnalyzer analyzer = new DeviationAnalyzer();
    private final AlertLogger alertLogger = new AlertLogger();

    public Main() {
        DatabaseManager connected = null;
        List<UserActivity> loaded = new ArrayList<>();
        try {
            connected = new DatabaseManager();
            loaded.addAll(connected.loadAllActivities());
        } catch (RuntimeException | LinkageError ex) {
            System.err.println("[WARN] SQLite indisponible (" + ex.getMessage() + "). Passage en mode mémoire.");
            loaded.add(new UserActivity("EMP001", UserActivity.ACTION_LOGIN, 0.0, LocalDateTime.now().minusHours(2)));
            loaded.add(new UserActivity("EMP002", UserActivity.ACTION_FILE_COPY, 450.5, LocalDateTime.now().minusHours(1)));
        }
        this.dbManager = connected;
        this.activities = loaded;
    }

    public static void main(String[] args) {
        new Main().run();
    }

    private void run() {
        try (Scanner scanner = new Scanner(System.in, StandardCharsets.UTF_8)) {
            boolean running = true;
            while (running) {
                printMenu();
                String choice = readLine(scanner);
                if (choice == null) {
                    break;
                }
                switch (choice) {
                    case "1" -> displayActivities();
                    case "2" -> addActivityManually(scanner);
                    case "3" -> importFromCsv(scanner);
                    case "4" -> analyzeEmployee(scanner);
                    case "5" -> runStreamQuickAnalysis();
                    case "6" -> simulateAlert(scanner);
                    case "7" -> displayAlertHistory();
                    case "8" -> launchDesktopUi();
                    case "0" -> {
                        System.out.println("[INFO] Fermeture de Insider Threat Detector. À bientôt !");
                        running = false;
                    }
                    default -> System.out.println("[INFO] Option invalide. Veuillez choisir un numéro entre 0 et 8.");
                }
            }
        }
    }

    private void printMenu() {
        String storageMode = (dbManager != null) ? "SQLite connecté" : "Mode mémoire";
        System.out.println();
        System.out.println("===================================================");
        System.out.println("  INSIDER THREAT DETECTOR — CONSOLE CLI (" + storageMode + ")");
        System.out.println("===================================================");
        System.out.println("1. Afficher les activités enregistrées");
        System.out.println("2. Ajouter une activité manuellement");
        System.out.println("3. Importer des activités depuis un CSV");
        System.out.println("4. Analyser un employé (Baseline + Détection)");
        System.out.println("5. Analyse rapide (Streams : hors horaires & stats)");
        System.out.println("6. Simuler une alerte de sécurité test");
        System.out.println("7. Consulter l'historique des alertes");
        System.out.println("8. Lancer l'interface graphique (DesktopApp)");
        System.out.println("0. Quitter");
        System.out.print("Choisissez une option : ");
    }

    private void refreshFromDatabase() {
        if (dbManager == null) {
            return;
        }
        try {
            List<UserActivity> latest = dbManager.loadAllActivities();
            activities.clear();
            activities.addAll(latest);
        } catch (RuntimeException ex) {
            System.err.println("[WARN] Rechargement SQLite impossible : " + ex.getMessage());
        }
    }

    private void persistActivity(UserActivity activity) {
        if (dbManager != null) {
            dbManager.insertActivity(activity);
        }
        activities.add(activity);
    }

    private void displayActivities() {
        refreshFromDatabase();
        if (activities.isEmpty()) {
            System.out.println("[INFO] Aucune activité enregistrée.");
            return;
        }
        System.out.println("[INFO] Activités enregistrées (" + activities.size() + ") :");
        for (UserActivity act : activities) {
            StringBuilder flags = new StringBuilder();
            if (act.isOffHours()) {
                flags.append(" [OFF_HOURS]");
            }
            if (act.isSensitiveAction()) {
                flags.append(" [SENSITIVE]");
            }
            System.out.println(" -> " + act + flags);
        }
    }

    private void addActivityManually(Scanner scanner) {
        try {
            System.out.print("Employee ID : ");
            String empId = requireInput(scanner);
            System.out.print("Action " + UserActivity.SUPPORTED_ACTIONS + " : ");
            String action = requireInput(scanner);
            System.out.print("Volume (MB) : ");
            double volume = Double.parseDouble(requireInput(scanner));
            System.out.print("Heure (0-23) : ");
            int hour = Integer.parseInt(requireInput(scanner));
            if (hour < 0 || hour > 23) {
                throw new IllegalArgumentException("L'heure doit être comprise entre 0 et 23.");
            }
            LocalDateTime ts = LocalDateTime.now().withHour(hour).withMinute(0).withSecond(0).withNano(0);
            UserActivity created = new UserActivity(empId, action, volume, ts);
            persistActivity(created);
            String target = (dbManager != null) ? "SQLite" : "mémoire";
            System.out.println("[OK] Activité enregistrée (" + target + ") : " + created.toCsv());
        } catch (NumberFormatException ex) {
            System.out.println("[ERREUR] Valeur numérique invalide : " + ex.getMessage());
        } catch (IllegalArgumentException ex) {
            System.out.println("[ERREUR] Saisie invalide : " + ex.getMessage());
        } catch (RuntimeException ex) {
            System.out.println("[ERREUR] Enregistrement impossible : " + ex.getMessage());
        }
    }

    private void importFromCsv(Scanner scanner) {
        System.out.print("Chemin du fichier CSV [Entrée = " + DEFAULT_SAMPLE_CSV + "] : ");
        String input = readLine(scanner);
        if (input == null) {
            return;
        }
        Path csvPath = input.isEmpty() ? DEFAULT_SAMPLE_CSV : Paths.get(input);
        if (!Files.exists(csvPath)) {
            System.out.println("[ERREUR] Fichier introuvable : " + csvPath);
            return;
        }

        int imported = 0;
        int ignored = 0;
        int lineNumber = 0;

        try (BufferedReader reader = Files.newBufferedReader(csvPath, StandardCharsets.UTF_8)) {
            String line;
            while ((line = reader.readLine()) != null) {
                lineNumber++;
                String trimmed = line.trim();
                if (trimmed.isEmpty() || trimmed.toLowerCase().startsWith("employeeid")) {
                    continue;
                }
                try {
                    UserActivity act = UserActivity.fromCsv(trimmed);
                    persistActivity(act);
                    imported++;
                } catch (RuntimeException ex) {
                    ignored++;
                    System.out.println("[WARN] Ligne " + lineNumber + " ignorée : " + ex.getMessage());
                }
            }
            System.out.println("[OK] Import terminé : " + imported + " activité(s) importée(s), " + ignored + " ignorée(s).");
        } catch (IOException ex) {
            System.out.println("[ERREUR] Lecture CSV impossible : " + ex.getMessage());
        }
    }

    private void analyzeEmployee(Scanner scanner) {
        refreshFromDatabase();
        if (activities.isEmpty()) {
            System.out.println("[INFO] Aucune activité disponible pour l'analyse.");
            return;
        }

        List<String> employeeIds = activities.stream()
                .map(UserActivity::getEmployeeId)
                .distinct()
                .sorted()
                .toList();
        System.out.println("[INFO] Employés disponibles : " + String.join(", ", employeeIds));
        System.out.print("Employee ID à analyser : ");
        String targetEmp = readLine(scanner);
        if (targetEmp == null || targetEmp.isEmpty()) {
            System.out.println("[INFO] Analyse annulée.");
            return;
        }

        List<UserActivity> empActivities = activities.stream()
                .filter(act -> targetEmp.equalsIgnoreCase(act.getEmployeeId()))
                .toList();

        if (empActivities.isEmpty()) {
            System.out.println("[INFO] Aucune activité trouvée pour l'employé : " + targetEmp);
            return;
        }

        BaselineProfile profile = new BaselineProfile(targetEmp);
        profile.calculateBaseline(activities);
        System.out.println("[BASELINE] " + profile);

        int flagged = 0;
        for (UserActivity act : empActivities) {
            if (analyzer.analyze(act, profile, alertLogger)) {
                flagged++;
            }
        }

        if (flagged == 0) {
            System.out.println("[NORMAL] Aucune anomalie détectée pour " + targetEmp
                    + " (" + empActivities.size() + " activité(s) vérifiée(s)).");
        } else {
            System.out.println("[INFO] " + flagged + " anomalie(s) signalée(s) sur "
                    + empActivities.size() + " activité(s) pour " + targetEmp + ".");
        }
    }

    private void runStreamQuickAnalysis() {
        refreshFromDatabase();
        if (activities.isEmpty()) {
            System.out.println("[INFO] Aucune activité à analyser.");
            return;
        }

        List<UserActivity> offHours = activities.stream()
                .filter(UserActivity::isOffHours)
                .toList();
        System.out.println("[STREAM] Activités hors horaires (" + offHours.size() + ") :");
        if (offHours.isEmpty()) {
            System.out.println(" -> Aucune activité hors horaires.");
        } else {
            offHours.forEach(act -> System.out.println(" -> " + act.toCsv()));
        }

        Map<String, Long> countByAction = activities.stream()
                .collect(Collectors.groupingBy(UserActivity::getActionType, Collectors.counting()));
        System.out.println("[STREAM] Répartition par action : " + countByAction);

        System.out.println("[STREAM] Volume total transféré par employé (MB) :");
        activities.stream()
                .collect(Collectors.groupingBy(
                        UserActivity::getEmployeeId,
                        Collectors.summingDouble(UserActivity::getDataVolumeMb)
                ))
                .entrySet().stream()
                .sorted(Map.Entry.<String, Double>comparingByValue(Comparator.reverseOrder()))
                .forEach(entry -> System.out.printf(" -> %-10s : %.2f MB%n", entry.getKey(), entry.getValue()));
    }

    private void simulateAlert(Scanner scanner) {
        try {
            System.out.print("Employee ID : ");
            String empId = requireInput(scanner);
            System.out.print("Sévérité (LOW, MEDIUM, HIGH, CRITICAL) : ");
            String severity = requireInput(scanner);
            System.out.print("Score de risque (0-100) : ");
            int risk = Integer.parseInt(requireInput(scanner));
            if (risk < 0 || risk > 100) {
                throw new IllegalArgumentException("Le score doit être compris entre 0 et 100.");
            }
            System.out.print("Message [Entrée = message par défaut] : ");
            String msg = readLine(scanner);
            String finalMsg = (msg == null || msg.isEmpty())
                    ? "Simulation d'alerte depuis la CLI"
                    : msg;
            AlertLogger.logAlert(empId, severity, risk, finalMsg);
        } catch (NumberFormatException ex) {
            System.out.println("[ERREUR] Score invalide.");
        } catch (IllegalArgumentException ex) {
            System.out.println("[ERREUR] Saisie invalide : " + ex.getMessage());
        }
    }

    private void displayAlertHistory() {
        Path logFile = AlertLogger.getDefaultLogFile();
        List<String> alerts = AlertLogger.readRecentAlerts(logFile, DEFAULT_ALERT_LIMIT);
        if (alerts.isEmpty()) {
            System.out.println("[INFO] Aucune alerte trouvée dans " + logFile + ".");
            return;
        }
        System.out.println("[INFO] Dernières alertes (" + alerts.size() + " — " + logFile + ") :");
        for (String line : alerts) {
            System.out.println(" -> " + line);
        }
    }

    private void launchDesktopUi() {
        try {
            DesktopApp.launch();
            System.out.println("[OK] Interface graphique DesktopApp lancée.");
        } catch (RuntimeException | LinkageError ex) {
            System.out.println("[ERREUR] Impossible de lancer DesktopApp : " + ex.getMessage());
        }
    }

    private String readLine(Scanner scanner) {
        return scanner.hasNextLine() ? scanner.nextLine().trim() : null;
    }

    private String requireInput(Scanner scanner) {
        String value = readLine(scanner);
        if (value == null || value.isEmpty()) {
            throw new IllegalArgumentException("Ce champ ne peut pas être vide.");
        }
        return value;
    }
}
