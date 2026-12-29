# Insider Threat Detector

Application Java de détection de menaces internes (*Insider Threat Detection*) combinant :
- une **console CLI** connectée à SQLite et à l'API Java Streams ;
- une **interface graphique Swing** de type SOC ;
- un **moteur statistique** (moyenne, variance, écart-type, Z-score) ;
- une **journalisation persistante des alertes** (`logs/alerts.log`).

---

## Aperçu de l'interface graphique

![Interface SOC DesktopApp](docs/desktop-ui.png)

---

## Répartition du projet

| Auteur | Compte Git | Packages & Classes |
| :--- | :--- | :--- |
| **Saad** | `saadobr` | `com.insider.model.UserActivity`, `com.insider.logging.AlertLogger`, `com.insider.cli.Main`, `com.insider.ui.DesktopApp` |
| **Houssam** | `houssammirafi11-glitch` | `com.insider.db.DatabaseManager`, `com.insider.analytics.BaselineProfile`, `com.insider.analytics.DeviationAnalyzer` |

---

## Architecture du dépôt

```text
InsiderThreatDetector/
├── docs/
│   └── desktop-ui.png
├── lib/
│   └── sqlite-jdbc-3.54.1.0.jar
├── samples/
│   └── activities.csv
└── src/
    └── com/
        └── insider/
            ├── analytics/
            │   ├── BaselineProfile.java
            │   └── DeviationAnalyzer.java
            ├── cli/
            │   └── Main.java
            ├── db/
            │   └── DatabaseManager.java
            ├── logging/
            │   └── AlertLogger.java
            ├── model/
            │   └── UserActivity.java
            └── ui/
                └── DesktopApp.java
```

---

## Prérequis

- **JDK 21 ou supérieur** (le projet compile en UTF-8).
- **Driver SQLite JDBC** inclus dans `lib/sqlite-jdbc-3.54.1.0.jar`.

---

## Lancement dans IntelliJ IDEA

1. Ouvrir le dossier du projet via **File → Open...**.
2. Vérifier le JDK dans **File → Project Structure → Project** (Java 21+).
3. Vérifier la dépendance SQLite dans **File → Project Structure → Modules → Dependencies** :
   - Si `lib/sqlite-jdbc-3.54.1.0.jar` n'apparaît pas, cliquer sur **`+` → JARs or Directories...** et sélectionner `lib/sqlite-jdbc-3.54.1.0.jar`.
4. Lancer au choix :
   - **Console CLI** : `src/com/insider/cli/Main.java` (`Run 'Main.main()'`).
   - **Interface graphique Swing** : `src/com/insider/ui/DesktopApp.java` (`Run 'DesktopApp.main()'`).

---

## Compilation et lancement en ligne de commande (Windows PowerShell)

```powershell
# Compiler les sources
New-Item -ItemType Directory -Force -Path classes | Out-Null
$files = (Get-ChildItem -Recurse -Path src -Filter *.java).FullName
javac -encoding UTF-8 -cp "lib\sqlite-jdbc-3.54.1.0.jar" -d classes $files

# Lancer la CLI
java -cp "classes;lib\sqlite-jdbc-3.54.1.0.jar" com.insider.cli.Main

# Lancer l'interface graphique Swing
java -cp "classes;lib\sqlite-jdbc-3.54.1.0.jar" com.insider.ui.DesktopApp
```

---

## Fonctionnalités de la CLI (`Main`)

1. **Afficher les activités** enregistrées dans SQLite (avec marqueurs `[OFF_HOURS]` et `[SENSITIVE]`).
2. **Ajouter une activité** manuellement avec validation stricte des champs.
3. **Importer depuis un CSV** (par défaut : `samples/activities.csv`, gestion tolérante des lignes invalides).
4. **Analyser un employé** via `BaselineProfile` et `DeviationAnalyzer`.
5. **Analyse rapide (Java Streams)** : activités hors horaires, répartition par action, volume total par employé.
6. **Simuler une alerte** de sécurité (score de risque 0–100) journalisée dans `logs/alerts.log`.
7. **Consulter l'historique des alertes** récentes depuis `logs/alerts.log`.
8. **Lancer l'interface graphique** `DesktopApp`.

---

## Format d'import CSV

L'import attend 4 colonnes séparées par des virgules (un en-tête `employeeId,...` est automatiquement ignoré) :

```csv
employeeId,actionType,dataVolumeMb,timestamp
EMP101,LOGIN,0.0,2026-12-20T09:05:00
EMP101,FILE_COPY,14.5,2026-12-20T10:30:00
EMP102,SENSITIVE_ACCESS,25.0,2026-12-21T14:15:00
EMP104,USB_EXPORT,520.0,2026-12-22T02:40:00
```

Actions reconnues : `LOGIN`, `FILE_COPY`, `SENSITIVE_ACCESS`, `USB_EXPORT`.
Un fichier prêt à l'emploi est fourni dans `samples/activities.csv`.

---

## Conventions Git

Pour garder un historique lisible et bien évalué :
- Travailler sur des branches dédiées (`feat/...`, `fix/...`, `docs/...`) puis fusionner dans `main`.
- Faire des commits atomiques (1 commit = 1 modification logique) avec **Conventional Commits** :
  - `feat(cli): ...`
  - `fix(model): ...`
  - `docs(readme): ...`
  - `chore(git): ...`
