package com.insider.cli;

import com.insider.logging.AlertLogger;
import com.insider.model.UserActivity;

import java.io.BufferedReader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Scanner;

public class Main {

    public static void main(String[] args) {
        List<UserActivity> activities = new ArrayList<>();
        activities.add(new UserActivity("EMP001", "LOGIN", 0.0, LocalDateTime.now().minusHours(2)));
        activities.add(new UserActivity("EMP002", "FILE_COPY", 450.5, LocalDateTime.now().minusHours(1)));

        try (Scanner scanner = new Scanner(System.in)) {
            boolean running = true;
            while (running) {
                System.out.println("==========================================");
                System.out.println("BIENVENUE SUR L'OUTIL INSIDER THREAT DETECTOR");
                System.out.println("==========================================");
                System.out.println("--- MENU PRINCIPAL ---");
                System.out.println("1. Afficher les activités enregistrées");
                System.out.println("2. Ajouter une activité manuellement");
                System.out.println("3. Importer des activités depuis un CSV");
                System.out.println("4. Simuler une alerte de sécurité test");
                System.out.println("5. Quitter");
                System.out.print("Choisissez une option : ");

                String choice = scanner.nextLine().trim();
                switch (choice) {
                    case "1" -> {
                        System.out.println("[INFO] Liste des activités en mémoire :");
                        for (UserActivity act : activities) {
                            System.out.println(" -> " + act + (act.isOffHours() ? " [OFF_HOURS]" : ""));
                        }
                    }
                    case "2" -> {
                        try {
                            System.out.print("Employee ID : ");
                            String empId = scanner.nextLine().trim();
                            System.out.print("Action (LOGIN, FILE_COPY, SENSITIVE_ACCESS, USB_EXPORT) : ");
                            String action = scanner.nextLine().trim();
                            System.out.print("Volume (MB) : ");
                            double volume = Double.parseDouble(scanner.nextLine().trim());
                            System.out.print("Heure (0-23) : ");
                            int hour = Integer.parseInt(scanner.nextLine().trim());
                            LocalDateTime ts = LocalDateTime.now().withHour(hour).withMinute(0).withSecond(0).withNano(0);
                            UserActivity created = new UserActivity(empId, action, volume, ts);
                            activities.add(created);
                            System.out.println("[OK] Activité ajoutée : " + created.toCsv());
                        } catch (Exception ex) {
                            System.out.println("[ERREUR] Saisie invalide : " + ex.getMessage());
                        }
                    }
                    case "3" -> {
                        System.out.print("Chemin du fichier CSV : ");
                        Path csvPath = Paths.get(scanner.nextLine().trim());
                        int imported = 0;
                        try (BufferedReader reader = Files.newBufferedReader(csvPath, StandardCharsets.UTF_8)) {
                            String line;
                            while ((line = reader.readLine()) != null) {
                                if (line.isBlank() || line.startsWith("employeeId")) {
                                    continue;
                                }
                                activities.add(UserActivity.fromCsv(line));
                                imported++;
                            }
                            System.out.println("[OK] " + imported + " activité(s) importée(s).");
                        } catch (IOException | RuntimeException ex) {
                            System.out.println("[ERREUR] Import impossible : " + ex.getMessage());
                        }
                    }
                    case "4" -> {
                        System.out.print("Employee ID : ");
                        String empId = scanner.nextLine().trim();
                        System.out.print("Sévérité (LOW, MEDIUM, HIGH, CRITICAL) : ");
                        String severity = scanner.nextLine().trim();
                        System.out.print("Score de risque (0-100) : ");
                        try {
                            int risk = Integer.parseInt(scanner.nextLine().trim());
                            AlertLogger.logAlert(empId, severity, risk, "Simulation d'alerte depuis la CLI");
                        } catch (NumberFormatException ex) {
                            System.out.println("[ERREUR] Score invalide.");
                        }
                    }
                    case "5" -> running = false;
                    default -> System.out.println("[INFO] Option invalide.");
                }
            }
        }
    }
}