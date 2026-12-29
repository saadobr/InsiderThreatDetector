package com.insider.ui;

import com.insider.analytics.BaselineProfile;
import com.insider.analytics.DeviationAnalyzer;
import com.insider.db.DatabaseManager;
import com.insider.logging.AlertLogger;
import com.insider.model.UserActivity;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.filechooser.FileNameExtensionFilter;
import javax.swing.plaf.basic.BasicComboBoxUI;
import javax.swing.plaf.basic.BasicScrollBarUI;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.JTableHeader;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Arc2D;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;
import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

public class DesktopApp extends JFrame {

    private static final long serialVersionUID = 1L;
    private static final int ALERT_HISTORY_LIMIT = 50;

    // Navigation IDs
    private static final String PAGE_OVERVIEW = "overview";
    private static final String PAGE_JOURNAL = "journal";
    private static final String PAGE_SCAN = "scan";
    private static final String PAGE_STREAMS = "streams";
    private static final String PAGE_SIMULATE = "simulate";
    private static final String PAGE_IMPORT = "import";
    private static final String PAGE_ALERTS = "alerts";

    // Filter labels
    private static final String FILTER_ALL = "Toutes";
    private static final String FILTER_CRITICAL = "Critiques (>= 70)";
    private static final String FILTER_NIGHT = "Nocturnes";
    private static final String FILTER_SENSITIVE = "Sensibles";

    // Severity labels shown in French, mapped to AlertLogger codes, with a typical score
    private static final String[][] SEVERITIES = {
            {"Faible", "LOW", "20"},
            {"Moyen", "MEDIUM", "50"},
            {"Élevé", "HIGH", "80"},
            {"Critique", "CRITICAL", "95"}
    };

    private static final String VERDICT_PLACEHOLDER =
            "Le score se met à jour en direct pendant la saisie.\n\n"
            + "« Enregistrer et analyser » ajoute l'activité à SQLite puis lance la détection.\n"
            + "« Tester sans enregistrer » évalue le scénario sans modifier la base.\n\n"
            + "Astuce : appuyez sur Entrée dans le champ Volume pour enregistrer.";

    private static final String CSV_PLACEHOLDER =
            "Aucun import pour le moment.\n\n"
            + "Le chemin pointe déjà vers le jeu d'exemple samples/activities.csv :\n"
            + "cliquez sur « Importer » ou appuyez sur Entrée pour le charger.";

    // Luminous Light-Ink workspace + Deep Midnight Navy sidebar
    private static final Color BG_SIDEBAR = new Color(0x0D, 0x15, 0x26);
    private static final Color BG_SIDEBAR_HOVER = new Color(0x16, 0x22, 0x3B);
    private static final Color BG_SIDEBAR_ACTIVE = new Color(0x1B, 0x2B, 0x4B);
    private static final Color SIDEBAR_BORDER = new Color(0x1E, 0x29, 0x3B);
    private static final Color SIDEBAR_TEXT = new Color(0xF8, 0xFA, 0xFC);
    private static final Color SIDEBAR_TEXT_MUTED = new Color(0x94, 0xA3, 0xB8);
    private static final Color ACCENT_CYAN = new Color(0x0E, 0xA5, 0xE9);

    private static final Color BG_PAGE = new Color(0xE2, 0xE6, 0xEC);
    private static final Color BG_CARD = new Color(0xEE, 0xF1, 0xF5);
    private static final Color BG_RAISED = new Color(0xE6, 0xEA, 0xF0);
    private static final Color BG_HOVER = new Color(0xDC, 0xE2, 0xEA);
    private static final Color BG_NIGHT_ZONE = new Color(0xDC, 0xE3, 0xF2);
    private static final Color BORDER_HAIRLINE = new Color(0xCE, 0xD5, 0xDF);
    private static final Color BORDER_STRONG = new Color(0xB8, 0xC2, 0xD0);
    private static final Color CARD_SHADOW = new Color(15, 23, 42, 16);

    private static final Color TEXT_PRIMARY = new Color(0x0F, 0x17, 0x2A);
    private static final Color TEXT_SECONDARY = new Color(0x47, 0x55, 0x69);
    private static final Color TEXT_MUTED = new Color(0x64, 0x74, 0x8B);
    private static final Color CONSOLE_TEXT = new Color(0x1E, 0x29, 0x3B);
    private static final Color HOVER_COLUMN = new Color(37, 99, 235, 26);

    private static final Color ACCENT_PRIMARY = new Color(0x25, 0x63, 0xEB);
    private static final Color ACCENT_PRIMARY_HOVER = new Color(0x1D, 0x4E, 0xD8);
    private static final Color ACCENT_AMBER = new Color(0xD9, 0x77, 0x06);
    private static final Color COLOR_NORMAL = new Color(0x05, 0x96, 0x69);
    private static final Color COLOR_CRITICAL = new Color(0xE1, 0x1D, 0x48);
    private static final Color BAR_NEUTRAL = new Color(0x3B, 0x82, 0xF6);
    private static final Color TABLE_ZEBRA = new Color(0xE8, 0xEC, 0xF2);
    private static final Color TABLE_SELECTED = new Color(0xDB, 0xE7, 0xF9);

    private static final Font FONT_UI = new Font("Segoe UI", Font.PLAIN, 13);
    private static final Font FONT_UI_MEDIUM = new Font("Segoe UI", Font.BOLD, 13);
    private static final Font FONT_TITLE = new Font("Segoe UI", Font.BOLD, 22);
    private static final Font FONT_SUBTITLE = new Font("Segoe UI", Font.PLAIN, 13);
    private static final Font FONT_SECTION = new Font("Segoe UI", Font.PLAIN, 11);
    private static final Font FONT_CARD_TITLE = new Font("Segoe UI", Font.BOLD, 13);
    private static final Font FONT_KPI = new Font("Consolas", Font.BOLD, 28);
    private static final Font FONT_KPI_SMALL = new Font("Consolas", Font.BOLD, 20);
    private static final Font FONT_MONO = new Font("Consolas", Font.PLAIN, 12);
    private static final DateTimeFormatter SHORT_TS = DateTimeFormatter.ofPattern("dd/MM HH:mm");

    private final transient DatabaseManager dbManager = new DatabaseManager();
    private final transient List<UserActivity> activities = new ArrayList<>();
    private final transient DeviationAnalyzer analyzer = new DeviationAnalyzer();
    private final transient AlertLogger logger = new AlertLogger();

    private boolean updatingCombos = false;
    private String currentPage = PAGE_OVERVIEW;

    private final CardLayout cardLayout = new CardLayout();
    private final JPanel pagesContainer = new JPanel(cardLayout);
    private final transient Map<String, StyledButton> navButtons = new LinkedHashMap<>();
    private final transient Map<String, String> officialScanReports = new HashMap<>();
    private transient ToastPanel activeToast;
    private transient Timer toastTimer;

    // Overview components
    private final JLabel ovTotalValue = createKpiLabel(ACCENT_PRIMARY);
    private final JLabel ovTotalMeta = createMetaLabel();
    private final JLabel ovCritValue = createKpiLabel(COLOR_CRITICAL);
    private final JLabel ovNightValue = createKpiLabel(ACCENT_AMBER);
    private final JLabel ovAlertsValue = createKpiLabel(COLOR_NORMAL);
    private final HourlyActivityChartPanel hourlyChart = new HourlyActivityChartPanel();
    private final JPanel watchlistPanel = new JPanel();
    private final JTextArea ovAlertsArea = createConsoleArea();

    // Journal components
    private final JComboBox<String> filterCombo = createDarkCombo();
    private final HintTextField journalSearchField = createSearchField("Rechercher : employé, action, date, statut");
    private final JLabel journalCountLabel = createMetaLabel();
    private final DefaultTableModel tableModel;
    private final JTable activityTable;

    // Scan Employee components
    private final JComboBox<String> scanEmpCombo = createDarkCombo();
    private final JLabel scanSampleValue = createSmallKpiLabel();
    private final JLabel scanVolMeanValue = createSmallKpiLabel();
    private final JLabel scanHourMeanValue = createSmallKpiLabel();
    private final JLabel scanVolStdValue = createSmallKpiLabel();
    private final BaselineScatterPanel scatterChart = new BaselineScatterPanel();
    private final RiskGaugePanel scanGauge = new RiskGaugePanel();
    private final JTextArea scanConsoleArea = createConsoleArea();

    // Streams components
    private final HorizontalBarChartPanel volumeBarChart = new HorizontalBarChartPanel(true);
    private final HorizontalBarChartPanel actionBarChart = new HorizontalBarChartPanel(false);
    private final JTextArea offHoursListArea = createConsoleArea();

    // Simulate / Add components
    private final JComboBox<String> formEmpCombo = createDarkCombo();
    private final JComboBox<String> formActionCombo = createDarkCombo();
    private final JTextField formVolumeField = createDarkField("15.0", 12);
    private final JSpinner formHourSpinner = createDarkSpinner(10, 0, 23);
    private final RiskGaugePanel formGauge = new RiskGaugePanel();
    private final JTextArea formVerdictArea = createConsoleArea();
    private final JLabel formEmpError = createErrorLabel();
    private final JLabel formVolumeError = createErrorLabel();

    // Import CSV components
    private final JTextField csvPathField = createDarkField("samples/activities.csv", 34);
    private final JTextArea csvReportArea = createConsoleArea();

    // Alerts SOC components
    private final JComboBox<String> alertEmpCombo = createDarkCombo();
    private final JComboBox<String> alertSeverityCombo = createDarkCombo();
    private final JSpinner alertRiskSpinner = createDarkSpinner(80, 0, 100);
    private final JTextField alertMessageField = createDarkField("Alerte de test SOC", 28);
    private final JTextArea alertLogArea = createConsoleArea();

    public DesktopApp() {
        super("Insider Threat Detector");
        installTooltipStyle();
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(1200, 780);
        setMinimumSize(new Dimension(1020, 680));
        setLocationRelativeTo(null);

        activities.addAll(dbManager.loadAllActivities());

        // Configure editable combos and fixed lists
        formEmpCombo.setEditable(true);
        styleEditableCombo(formEmpCombo);
        for (String action : UserActivity.SUPPORTED_ACTIONS) {
            formActionCombo.addItem(action);
        }
        alertEmpCombo.setEditable(true);
        styleEditableCombo(alertEmpCombo);
        for (String[] sev : SEVERITIES) {
            alertSeverityCombo.addItem(sev[0]);
        }
        alertSeverityCombo.setSelectedItem("Élevé");

        // Configure table
        String[] cols = {"Employé", "Action", "Volume (Mo)", "Horodatage", "Statut", "Risque"};
        tableModel = new DefaultTableModel(cols, 0) {
            private static final long serialVersionUID = 1L;

            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
        activityTable = new JTable(tableModel);
        styleDarkTable(activityTable);

        // Build pages
        pagesContainer.setBackground(BG_PAGE);
        pagesContainer.add(buildOverviewPage(), PAGE_OVERVIEW);
        pagesContainer.add(buildJournalPage(), PAGE_JOURNAL);
        pagesContainer.add(buildScanPage(), PAGE_SCAN);
        pagesContainer.add(buildStreamsPage(), PAGE_STREAMS);
        pagesContainer.add(buildSimulatePage(), PAGE_SIMULATE);
        pagesContainer.add(buildImportPage(), PAGE_IMPORT);
        pagesContainer.add(buildAlertsPage(), PAGE_ALERTS);

        // Root shell
        JPanel root = new JPanel(new BorderLayout());
        root.setBackground(BG_PAGE);
        root.add(buildSidebar(), BorderLayout.WEST);
        root.add(pagesContainer, BorderLayout.CENTER);

        setContentPane(root);

        attachListeners();
        installKeyboardShortcuts();
        setConsoleText(formVerdictArea, VERDICT_PLACEHOLDER, true);
        setConsoleText(csvReportArea, CSV_PLACEHOLDER, true);
        refreshAllData();
        showPage(PAGE_OVERVIEW);
    }

    // ==================== SIDEBAR ====================
    private JPanel buildSidebar() {
        JPanel sidebar = new JPanel(new BorderLayout());
        sidebar.setBackground(BG_SIDEBAR);
        sidebar.setPreferredSize(new Dimension(248, 0));
        sidebar.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 0, 1, SIDEBAR_BORDER),
                new EmptyBorder(20, 16, 16, 16)
        ));

        JPanel top = new JPanel();
        top.setOpaque(false);
        top.setLayout(new BoxLayout(top, BoxLayout.Y_AXIS));

        // Product mark + name
        JPanel brand = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        brand.setOpaque(false);
        brand.setAlignmentX(Component.LEFT_ALIGNMENT);
        brand.add(new BrandMark());
        brand.add(Box.createHorizontalStrut(10));
        JLabel wordmark = new JLabel("Insider Threat");
        wordmark.setFont(new Font("Segoe UI", Font.BOLD, 16));
        wordmark.setForeground(SIDEBAR_TEXT);
        brand.add(wordmark);
        top.add(brand);

        // Section: Surveillance
        top.add(Box.createVerticalStrut(24));
        top.add(createNavSectionLabel("Surveillance"));
        top.add(Box.createVerticalStrut(8));
        addNavItem(top, PAGE_OVERVIEW, "Vue d'ensemble", IconType.HOME);
        top.add(Box.createVerticalStrut(4));
        addNavItem(top, PAGE_JOURNAL, "Journal d'activités", IconType.LIST);
        top.add(Box.createVerticalStrut(4));
        addNavItem(top, PAGE_SCAN, "Analyse d'employé", IconType.SCAN);
        top.add(Box.createVerticalStrut(4));
        addNavItem(top, PAGE_STREAMS, "Synthèse Streams", IconType.STREAMS);

        // Section: Opérations
        top.add(Box.createVerticalStrut(24));
        top.add(createNavSectionLabel("Opérations"));
        top.add(Box.createVerticalStrut(8));
        addNavItem(top, PAGE_SIMULATE, "Saisie et simulation", IconType.ADD);
        top.add(Box.createVerticalStrut(4));
        addNavItem(top, PAGE_IMPORT, "Import CSV", IconType.IMPORT);
        top.add(Box.createVerticalStrut(4));
        addNavItem(top, PAGE_ALERTS, "Alertes SOC", IconType.ALERTS);

        sidebar.add(top, BorderLayout.NORTH);
        return sidebar;
    }

    private JLabel createNavSectionLabel(String text) {
        JLabel label = new JLabel(text);
        label.setFont(FONT_SECTION);
        label.setForeground(SIDEBAR_TEXT_MUTED);
        label.setBorder(new EmptyBorder(0, 10, 0, 0));
        label.setAlignmentX(Component.LEFT_ALIGNMENT);
        return label;
    }

    private void addNavItem(JPanel container, String pageId, String text, IconType icon) {
        StyledButton btn = StyledButton.sidebar(text, icon);
        btn.setAlignmentX(Component.LEFT_ALIGNMENT);
        btn.setMaximumSize(new Dimension(Integer.MAX_VALUE, 36));
        btn.setPreferredSize(new Dimension(216, 36));
        btn.setToolTipText("Raccourci : Ctrl+" + (navButtons.size() + 1));
        btn.addActionListener(e -> showPage(pageId));
        navButtons.put(pageId, btn);
        container.add(btn);
    }

    private void showPage(String pageId) {
        currentPage = pageId;
        cardLayout.show(pagesContainer, pageId);
        for (Map.Entry<String, StyledButton> entry : navButtons.entrySet()) {
            entry.getValue().setActive(entry.getKey().equals(pageId));
        }

        switch (pageId) {
            case PAGE_OVERVIEW -> refreshOverview();
            case PAGE_JOURNAL -> refreshJournalTable();
            case PAGE_SCAN -> refreshScanPage();
            case PAGE_STREAMS -> refreshStreamsPage();
            case PAGE_SIMULATE -> updateFormLivePreview();
            case PAGE_ALERTS -> refreshAlertsLog();
            default -> {
            }
        }
    }

    private JPanel createPageFrame(String title, String subtitle, JComponent rightAction) {
        JPanel page = new JPanel(new BorderLayout(0, 20));
        page.setBackground(BG_PAGE);
        page.setBorder(new EmptyBorder(24, 28, 20, 28));

        JPanel header = new JPanel(new BorderLayout(16, 0));
        header.setOpaque(false);

        JPanel textCol = new JPanel(new GridLayout(2, 1, 0, 4));
        textCol.setOpaque(false);
        JLabel t = new JLabel(title);
        t.setFont(FONT_TITLE);
        t.setForeground(TEXT_PRIMARY);
        JLabel s = new JLabel(subtitle);
        s.setFont(FONT_SUBTITLE);
        s.setForeground(TEXT_SECONDARY);
        textCol.add(t);
        textCol.add(s);

        header.add(textCol, BorderLayout.WEST);
        if (rightAction != null) {
            JPanel actionWrap = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 4));
            actionWrap.setOpaque(false);
            actionWrap.add(rightAction);
            header.add(actionWrap, BorderLayout.EAST);
        }
        page.add(header, BorderLayout.NORTH);
        return page;
    }

    // ==================== PAGE 1: OVERVIEW ====================
    private JPanel buildOverviewPage() {
        StyledButton cta = StyledButton.primary("Nouvelle activité");
        cta.addActionListener(e -> showPage(PAGE_SIMULATE));
        cta.setToolTipText("Raccourci : Ctrl+5");

        JPanel page = createPageFrame(
                "Vue d'ensemble",
                "Surveillance comportementale des postes · Baselines Z-score",
                cta
        );

        JPanel content = new JPanel(new BorderLayout(0, 16));
        content.setOpaque(false);

        // Row 1: 4 compact stat cards with crisp top accent stripes
        JPanel statsRow = new JPanel(new GridLayout(1, 4, 16, 0));
        statsRow.setOpaque(false);
        statsRow.add(createStatCard("Activités", ovTotalValue, ovTotalMeta, ACCENT_PRIMARY));
        statsRow.add(createStatCard("Critiques", ovCritValue, fixedMeta("Score >= 70"), COLOR_CRITICAL));
        statsRow.add(createStatCard("Nocturnes", ovNightValue, fixedMeta("Avant 6h ou dès 22h"), ACCENT_AMBER));
        statsRow.add(createStatCard("Alertes", ovAlertsValue, fixedMeta("logs/alerts.log"), COLOR_NORMAL));

        // Row 2: Asymmetric main visual (66% chart / 34% watchlist)
        JPanel mainSplit = new JPanel(new GridBagLayout());
        mainSplit.setOpaque(false);
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.fill = GridBagConstraints.BOTH;
        gbc.gridy = 0;
        gbc.weighty = 1.0;

        RoundedPanel chartCard = createCard(new BorderLayout(0, 12), 20);
        JPanel chartHeader = new JPanel(new BorderLayout());
        chartHeader.setOpaque(false);
        chartHeader.add(createCardTitle("Activité par heure (00h–23h)"), BorderLayout.WEST);
        chartHeader.add(createChartLegend(), BorderLayout.EAST);
        chartCard.add(chartHeader, BorderLayout.NORTH);
        chartCard.add(hourlyChart, BorderLayout.CENTER);

        gbc.gridx = 0;
        gbc.weightx = 0.66;
        gbc.insets = new Insets(0, 0, 0, 16);
        mainSplit.add(chartCard, gbc);

        RoundedPanel watchCard = createCard(new BorderLayout(0, 12), 20);
        watchCard.add(createCardTitle("Employés surveillés"), BorderLayout.NORTH);
        watchlistPanel.setOpaque(false);
        watchlistPanel.setLayout(new BoxLayout(watchlistPanel, BoxLayout.Y_AXIS));
        JScrollPane watchScroll = createDarkScrollPane(watchlistPanel);
        watchScroll.setBorder(null);
        watchCard.add(watchScroll, BorderLayout.CENTER);

        gbc.gridx = 1;
        gbc.weightx = 0.34;
        gbc.insets = new Insets(0, 0, 0, 0);
        mainSplit.add(watchCard, gbc);

        // Row 3: Recent alerts feed
        RoundedPanel alertsCard = createCard(new BorderLayout(0, 10), 16);
        alertsCard.setPreferredSize(new Dimension(0, 136));
        JPanel alertsHead = new JPanel(new BorderLayout());
        alertsHead.setOpaque(false);
        alertsHead.add(createCardTitle("Dernières alertes"), BorderLayout.WEST);
        StyledButton viewAll = StyledButton.link("Voir tout");
        viewAll.addActionListener(e -> showPage(PAGE_ALERTS));
        alertsHead.add(viewAll, BorderLayout.EAST);
        alertsCard.add(alertsHead, BorderLayout.NORTH);
        ovAlertsArea.setRows(4);
        JScrollPane ovAlertsScroll = createDarkScrollPane(ovAlertsArea);
        ovAlertsScroll.setBorder(null);
        alertsCard.add(ovAlertsScroll, BorderLayout.CENTER);

        JPanel centerStack = new JPanel(new BorderLayout(0, 16));
        centerStack.setOpaque(false);
        centerStack.add(statsRow, BorderLayout.NORTH);
        centerStack.add(mainSplit, BorderLayout.CENTER);

        content.add(centerStack, BorderLayout.CENTER);
        content.add(alertsCard, BorderLayout.SOUTH);

        page.add(content, BorderLayout.CENTER);
        return page;
    }

    private JPanel createChartLegend() {
        JPanel legend = new JPanel(new FlowLayout(FlowLayout.RIGHT, 12, 0));
        legend.setOpaque(false);
        legend.add(createLegendItem(BAR_NEUTRAL, "Normal"));
        legend.add(createLegendItem(ACCENT_AMBER, "Moyen"));
        legend.add(createLegendItem(COLOR_CRITICAL, "Critique"));
        return legend;
    }

    private JPanel createLegendItem(Color color, String label) {
        JPanel item = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        item.setOpaque(false);
        item.add(new StatusDot(color));
        JLabel l = new JLabel(label);
        l.setFont(new Font("Segoe UI", Font.PLAIN, 11));
        l.setForeground(TEXT_MUTED);
        item.add(l);
        return item;
    }

    // ==================== PAGE 2: JOURNAL ====================
    private JPanel buildJournalPage() {
        StyledButton syncBtn = StyledButton.secondary("Synchroniser");
        syncBtn.addActionListener(e -> onSyncDb());

        JPanel page = createPageFrame(
                "Journal d'activités",
                "Double-cliquez sur une ligne pour analyser l'employé · Ctrl+F pour rechercher",
                syncBtn
        );

        RoundedPanel tableCard = createCard(new BorderLayout(0, 12), 16);

        JPanel toolbar = new JPanel(new BorderLayout(12, 0));
        toolbar.setOpaque(false);

        JPanel left = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        left.setOpaque(false);
        journalSearchField.setPreferredSize(new Dimension(270, 32));
        left.add(journalSearchField);
        left.add(Box.createHorizontalStrut(6));
        JLabel fLabel = new JLabel("Filtre");
        fLabel.setFont(FONT_UI);
        fLabel.setForeground(TEXT_SECONDARY);
        left.add(fLabel);
        filterCombo.setPreferredSize(new Dimension(180, 32));
        left.add(filterCombo);
        left.add(journalCountLabel);

        StyledButton analyzeBtn = StyledButton.primary("Analyser l'employé");
        analyzeBtn.addActionListener(e -> onOpenScanFromSelectedRow());
        analyzeBtn.setToolTipText("Ou double-cliquez directement sur une ligne");

        toolbar.add(left, BorderLayout.WEST);
        toolbar.add(analyzeBtn, BorderLayout.EAST);

        tableCard.add(toolbar, BorderLayout.NORTH);
        tableCard.add(createDarkScrollPane(activityTable), BorderLayout.CENTER);

        page.add(tableCard, BorderLayout.CENTER);
        return page;
    }

    // ==================== PAGE 3: SCAN EMPLOYEE ====================
    private JPanel buildScanPage() {
        JPanel selectorWrap = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        selectorWrap.setOpaque(false);
        scanEmpCombo.setPreferredSize(new Dimension(130, 34));
        StyledButton scanBtn = StyledButton.primary("Lancer le scan");
        scanBtn.addActionListener(e -> onScanEmployee());
        scanBtn.setToolTipText("Exécute DeviationAnalyzer et enregistre les alertes dans logs/alerts.log");
        selectorWrap.add(scanEmpCombo);
        selectorWrap.add(scanBtn);

        JPanel page = createPageFrame(
                "Analyse d'employé",
                "Aperçu automatique à chaque sélection · « Lancer le scan » journalise les alertes",
                selectorWrap
        );

        JPanel content = new JPanel(new BorderLayout(0, 16));
        content.setOpaque(false);

        JPanel kpis = new JPanel(new GridLayout(1, 4, 16, 0));
        kpis.setOpaque(false);
        kpis.add(createCompactStatCard("Échantillon", scanSampleValue));
        kpis.add(createCompactStatCard("Volume moyen", scanVolMeanValue));
        kpis.add(createCompactStatCard("Heure moyenne", scanHourMeanValue));
        kpis.add(createCompactStatCard("Écart-type volume", scanVolStdValue));

        JPanel split = new JPanel(new GridBagLayout());
        split.setOpaque(false);
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.fill = GridBagConstraints.BOTH;
        gbc.gridy = 0;
        gbc.weighty = 1.0;

        RoundedPanel scatterCard = createCard(new BorderLayout(0, 12), 20);
        scatterCard.add(createCardTitle("Heure × volume · pointillés = moyenne · survolez un point"), BorderLayout.NORTH);
        scatterCard.add(scatterChart, BorderLayout.CENTER);

        gbc.gridx = 0;
        gbc.weightx = 0.58;
        gbc.insets = new Insets(0, 0, 0, 16);
        split.add(scatterCard, gbc);

        JPanel rightCol = new JPanel(new BorderLayout(0, 16));
        rightCol.setOpaque(false);

        RoundedPanel gaugeCard = createCard(new BorderLayout(0, 8), 20);
        gaugeCard.setPreferredSize(new Dimension(0, 196));
        gaugeCard.add(createCardTitle("Risque maximal détecté"), BorderLayout.NORTH);
        gaugeCard.add(scanGauge, BorderLayout.CENTER);

        RoundedPanel logCard = createCard(new BorderLayout(0, 10), 16);
        logCard.add(createCardTitle("Rapport d'anomalies"), BorderLayout.NORTH);
        logCard.add(createDarkScrollPane(scanConsoleArea), BorderLayout.CENTER);

        rightCol.add(gaugeCard, BorderLayout.NORTH);
        rightCol.add(logCard, BorderLayout.CENTER);

        gbc.gridx = 1;
        gbc.weightx = 0.42;
        gbc.insets = new Insets(0, 0, 0, 0);
        split.add(rightCol, gbc);

        content.add(kpis, BorderLayout.NORTH);
        content.add(split, BorderLayout.CENTER);

        page.add(content, BorderLayout.CENTER);
        return page;
    }

    // ==================== PAGE 4: STREAMS ====================
    private JPanel buildStreamsPage() {
        JPanel page = createPageFrame(
                "Synthèse Streams",
                "Agrégations calculées en mémoire via l'API Java Streams",
                null
        );

        JPanel split = new JPanel(new GridBagLayout());
        split.setOpaque(false);
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.fill = GridBagConstraints.BOTH;
        gbc.gridy = 0;
        gbc.weighty = 1.0;

        JPanel leftStack = new JPanel(new GridLayout(2, 1, 0, 16));
        leftStack.setOpaque(false);

        RoundedPanel volCard = createCard(new BorderLayout(0, 12), 20);
        volCard.add(createCardTitle("Volume total transféré par employé (Mo)"), BorderLayout.NORTH);
        volCard.add(volumeBarChart, BorderLayout.CENTER);

        RoundedPanel actionCard = createCard(new BorderLayout(0, 12), 20);
        actionCard.add(createCardTitle("Répartition par type d'action"), BorderLayout.NORTH);
        actionCard.add(actionBarChart, BorderLayout.CENTER);

        leftStack.add(volCard);
        leftStack.add(actionCard);

        gbc.gridx = 0;
        gbc.weightx = 0.58;
        gbc.insets = new Insets(0, 0, 0, 16);
        split.add(leftStack, gbc);

        RoundedPanel nightCard = createCard(new BorderLayout(0, 12), 20);
        nightCard.add(createCardTitle("Activités hors horaires (00h–05h / 22h–23h)"), BorderLayout.NORTH);
        nightCard.add(createDarkScrollPane(offHoursListArea), BorderLayout.CENTER);

        gbc.gridx = 1;
        gbc.weightx = 0.42;
        gbc.insets = new Insets(0, 0, 0, 0);
        split.add(nightCard, gbc);

        page.add(split, BorderLayout.CENTER);
        return page;
    }

    // ==================== PAGE 5: SIMULATE / ADD ====================
    private JPanel buildSimulatePage() {
        JPanel page = createPageFrame(
                "Saisie et simulation",
                "Ajoutez une activité à SQLite ou évaluez un scénario sans l'enregistrer",
                null
        );

        JPanel split = new JPanel(new GridBagLayout());
        split.setOpaque(false);
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.fill = GridBagConstraints.BOTH;
        gbc.gridy = 0;
        gbc.weighty = 1.0;

        // Left: Form card
        RoundedPanel formCard = createCard(new BorderLayout(0, 20), 24);
        JPanel fields = new JPanel(new GridBagLayout());
        fields.setOpaque(false);

        addFormField(fields, 0, "Employé", "Identifiant existant ou nouveau", formEmpCombo, formEmpError);
        addFormField(fields, 1, "Type d'action", "SENSITIVE_ACCESS et USB_EXPORT sont sensibles", formActionCombo, null);
        addFormField(fields, 2, "Volume (Mo)", "Nombre positif ou nul · Entrée pour enregistrer", formVolumeField, formVolumeError);
        addFormField(fields, 3, "Heure (0–23)", "Avant 6h ou dès 22h classé en horaire nocturne", formHourSpinner, null);

        JPanel btnRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        btnRow.setOpaque(false);
        StyledButton saveBtn = StyledButton.primary("Enregistrer et analyser");
        saveBtn.addActionListener(e -> onAddAndAnalyze());
        StyledButton testBtn = StyledButton.secondary("Tester sans enregistrer");
        testBtn.addActionListener(e -> onTestRiskNoSave());
        btnRow.add(saveBtn);
        btnRow.add(testBtn);

        formCard.add(createCardTitle("Paramètres de l'activité"), BorderLayout.NORTH);
        formCard.add(fields, BorderLayout.CENTER);
        formCard.add(btnRow, BorderLayout.SOUTH);

        gbc.gridx = 0;
        gbc.weightx = 0.56;
        gbc.insets = new Insets(0, 0, 0, 16);
        split.add(formCard, gbc);

        // Right: Live gauge + verdict
        JPanel rightCol = new JPanel(new BorderLayout(0, 16));
        rightCol.setOpaque(false);

        RoundedPanel gaugeCard = createCard(new BorderLayout(0, 8), 20);
        gaugeCard.setPreferredSize(new Dimension(0, 224));
        gaugeCard.add(createCardTitle("Score de risque en direct"), BorderLayout.NORTH);
        gaugeCard.add(formGauge, BorderLayout.CENTER);

        RoundedPanel verdictCard = createCard(new BorderLayout(0, 10), 20);
        verdictCard.add(createCardTitle("Verdict d'analyse"), BorderLayout.NORTH);
        verdictCard.add(createDarkScrollPane(formVerdictArea), BorderLayout.CENTER);

        rightCol.add(gaugeCard, BorderLayout.NORTH);
        rightCol.add(verdictCard, BorderLayout.CENTER);

        gbc.gridx = 1;
        gbc.weightx = 0.44;
        gbc.insets = new Insets(0, 0, 0, 0);
        split.add(rightCol, gbc);

        page.add(split, BorderLayout.CENTER);
        return page;
    }

    private void addFormField(JPanel panel, int row, String labelText, String hintText, JComponent input, JLabel errorLabel) {
        GridBagConstraints g = new GridBagConstraints();
        g.insets = new Insets(row == 0 ? 0 : 12, 0, 0, 0);
        g.fill = GridBagConstraints.HORIZONTAL;
        g.weightx = 1.0;
        g.gridx = 0;
        g.gridy = row;

        JPanel group = new JPanel(new BorderLayout(0, 6));
        group.setOpaque(false);

        JPanel labelLine = new JPanel(new BorderLayout());
        labelLine.setOpaque(false);
        JLabel label = new JLabel(labelText);
        label.setFont(FONT_UI_MEDIUM);
        label.setForeground(TEXT_PRIMARY);
        JLabel hint = new JLabel(hintText);
        hint.setFont(new Font("Segoe UI", Font.PLAIN, 11));
        hint.setForeground(TEXT_MUTED);
        labelLine.add(label, BorderLayout.WEST);
        labelLine.add(hint, BorderLayout.EAST);

        input.setPreferredSize(new Dimension(0, 36));
        group.add(labelLine, BorderLayout.NORTH);
        group.add(input, BorderLayout.CENTER);
        if (errorLabel != null) {
            group.add(errorLabel, BorderLayout.SOUTH);
        }
        panel.add(group, g);
    }

    // ==================== PAGE 6: IMPORT CSV ====================
    private JPanel buildImportPage() {
        StyledButton openJournal = StyledButton.secondary("Ouvrir le journal");
        openJournal.addActionListener(e -> showPage(PAGE_JOURNAL));

        JPanel page = createPageFrame(
                "Import CSV",
                "Chargez plusieurs activités dans SQLite à partir d'un fichier UTF-8 à 4 colonnes",
                openJournal
        );

        JPanel content = new JPanel(new BorderLayout(0, 16));
        content.setOpaque(false);

        RoundedPanel pickerCard = createCard(new BorderLayout(0, 12), 20);
        JPanel row = new JPanel(new BorderLayout(10, 0));
        row.setOpaque(false);
        csvPathField.setPreferredSize(new Dimension(0, 36));
        JPanel btns = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        btns.setOpaque(false);
        StyledButton browse = StyledButton.secondary("Parcourir");
        browse.addActionListener(e -> onBrowseCsv());
        StyledButton runImport = StyledButton.primary("Importer");
        runImport.addActionListener(e -> onImportCsv());
        btns.add(browse);
        btns.add(runImport);
        row.add(csvPathField, BorderLayout.CENTER);
        row.add(btns, BorderLayout.EAST);

        JLabel formatHint = new JLabel("Format : employeeId,actionType,dataVolumeMb,timestamp   ·   Exemple inclus : samples/activities.csv");
        formatHint.setFont(FONT_MONO);
        formatHint.setForeground(TEXT_MUTED);

        pickerCard.add(createCardTitle("Fichier source"), BorderLayout.NORTH);
        pickerCard.add(row, BorderLayout.CENTER);
        pickerCard.add(formatHint, BorderLayout.SOUTH);

        RoundedPanel reportCard = createCard(new BorderLayout(0, 10), 20);
        reportCard.add(createCardTitle("Rapport d'importation"), BorderLayout.NORTH);
        reportCard.add(createDarkScrollPane(csvReportArea), BorderLayout.CENTER);

        content.add(pickerCard, BorderLayout.NORTH);
        content.add(reportCard, BorderLayout.CENTER);

        page.add(content, BorderLayout.CENTER);
        return page;
    }

    // ==================== PAGE 7: ALERTS SOC ====================
    private JPanel buildAlertsPage() {
        JPanel page = createPageFrame(
                "Alertes SOC",
                "Émission d'alertes de test et historique persistant dans logs/alerts.log",
                null
        );

        JPanel content = new JPanel(new BorderLayout(0, 16));
        content.setOpaque(false);

        RoundedPanel simCard = createCard(new BorderLayout(0, 12), 20);
        JPanel simRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        simRow.setOpaque(false);
        alertEmpCombo.setPreferredSize(new Dimension(112, 34));
        alertSeverityCombo.setPreferredSize(new Dimension(112, 34));
        alertRiskSpinner.setPreferredSize(new Dimension(76, 34));
        alertMessageField.setPreferredSize(new Dimension(300, 34));

        simRow.add(inlineField("Employé", alertEmpCombo));
        simRow.add(inlineField("Sévérité", alertSeverityCombo));
        simRow.add(inlineField("Risque", alertRiskSpinner));
        simRow.add(inlineField("Message", alertMessageField));

        StyledButton sendAlert = StyledButton.primary("Émettre l'alerte");
        sendAlert.addActionListener(e -> onEmitTestAlert());

        JPanel sendWrap = new JPanel(new BorderLayout());
        sendWrap.setOpaque(false);
        sendWrap.add(simRow, BorderLayout.WEST);
        JPanel btnBottom = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 16));
        btnBottom.setOpaque(false);
        btnBottom.add(sendAlert);
        sendWrap.add(btnBottom, BorderLayout.EAST);

        simCard.add(createCardTitle("Émettre une alerte de test"), BorderLayout.NORTH);
        simCard.add(sendWrap, BorderLayout.CENTER);

        RoundedPanel logCard = createCard(new BorderLayout(0, 10), 20);
        logCard.add(createCardTitle("Journal persistant · " + AlertLogger.getDefaultLogFile()), BorderLayout.NORTH);
        logCard.add(createDarkScrollPane(alertLogArea), BorderLayout.CENTER);

        content.add(simCard, BorderLayout.NORTH);
        content.add(logCard, BorderLayout.CENTER);

        page.add(content, BorderLayout.CENTER);
        return page;
    }

    private JPanel inlineField(String label, JComponent field) {
        JPanel p = new JPanel(new BorderLayout(0, 4));
        p.setOpaque(false);
        JLabel l = new JLabel(label);
        l.setFont(new Font("Segoe UI", Font.PLAIN, 11));
        l.setForeground(TEXT_MUTED);
        p.add(l, BorderLayout.NORTH);
        p.add(field, BorderLayout.CENTER);
        return p;
    }

    // ==================== LISTENERS ====================
    private void attachListeners() {
        filterCombo.addActionListener(e -> {
            if (!updatingCombos) {
                refreshJournalTable();
            }
        });

        scanEmpCombo.addActionListener(e -> {
            if (!updatingCombos) {
                refreshScanPage();
            }
        });

        formEmpCombo.addActionListener(e -> {
            if (!updatingCombos) {
                updateFormLivePreview();
            }
        });
        Component editor = formEmpCombo.getEditor().getEditorComponent();
        if (editor instanceof JTextField tf) {
            tf.getDocument().addDocumentListener(new SimpleDocumentListener(() -> {
                if (!updatingCombos) {
                    updateFormLivePreview();
                }
            }));
        }
        formActionCombo.addActionListener(e -> updateFormLivePreview());
        formHourSpinner.addChangeListener(e -> updateFormLivePreview());
        formVolumeField.getDocument().addDocumentListener(new SimpleDocumentListener(this::updateFormLivePreview));

        // Enter triggers the primary action of each form
        formVolumeField.addActionListener(e -> onAddAndAnalyze());
        JComponent hourEditor = formHourSpinner.getEditor();
        if (hourEditor instanceof JSpinner.DefaultEditor de) {
            de.getTextField().addActionListener(e -> onAddAndAnalyze());
        }
        csvPathField.addActionListener(e -> onImportCsv());
        csvPathField.getDocument().addDocumentListener(new SimpleDocumentListener(() -> setFieldError(csvPathField, null, null)));
        alertMessageField.addActionListener(e -> onEmitTestAlert());

        // Journal: live search, Escape clears, double-click opens the employee analysis
        journalSearchField.getDocument().addDocumentListener(new SimpleDocumentListener(this::refreshJournalTable));
        journalSearchField.getInputMap(JComponent.WHEN_FOCUSED)
                .put(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), "clear-search");
        journalSearchField.getActionMap().put("clear-search", new RunnableAction(() -> journalSearchField.setText("")));
        activityTable.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2 && SwingUtilities.isLeftMouseButton(e)) {
                    int viewRow = activityTable.rowAtPoint(e.getPoint());
                    if (viewRow >= 0) {
                        openEmployeeAnalysis(employeeAtViewRow(viewRow));
                    }
                }
            }
        });

        // Alerts: severity pre-fills a typical score, editing the employee clears the error
        alertSeverityCombo.addActionListener(e -> {
            String label = getComboValue(alertSeverityCombo);
            for (String[] sev : SEVERITIES) {
                if (sev[0].equals(label)) {
                    alertRiskSpinner.setValue(Integer.parseInt(sev[2]));
                }
            }
        });
        Component alertEditor = alertEmpCombo.getEditor().getEditorComponent();
        if (alertEditor instanceof JTextField tf) {
            tf.getDocument().addDocumentListener(new SimpleDocumentListener(() -> setFieldError(alertEmpCombo, null, null)));
        }
    }

    // ==================== DATA REFRESH ====================
    private void refreshAllData() {
        officialScanReports.clear();
        refreshCombos();
        refreshOverview();
        refreshJournalTable();
        refreshScanPage();
        refreshStreamsPage();
        updateFormLivePreview();
        refreshAlertsLog();
    }

    private List<String> getSortedEmployeeIds() {
        return activities.stream()
                .map(UserActivity::getEmployeeId)
                .distinct()
                .sorted()
                .toList();
    }

    private void refreshCombos() {
        List<String> empIds = getSortedEmployeeIds();
        String curForm = getComboValue(formEmpCombo);
        String curScan = getComboValue(scanEmpCombo);
        String curAlert = getComboValue(alertEmpCombo);
        String curFilter = getComboValue(filterCombo);

        updatingCombos = true;
        try {
            repopulateCombo(formEmpCombo, empIds, curForm);
            repopulateCombo(scanEmpCombo, empIds, curScan);
            repopulateCombo(alertEmpCombo, empIds, curAlert);

            filterCombo.removeAllItems();
            filterCombo.addItem(FILTER_ALL);
            filterCombo.addItem(FILTER_CRITICAL);
            filterCombo.addItem(FILTER_NIGHT);
            filterCombo.addItem(FILTER_SENSITIVE);
            for (String id : empIds) {
                filterCombo.addItem("Employé · " + id);
            }
            if (!curFilter.isEmpty()) {
                filterCombo.setSelectedItem(curFilter);
            }
            if (filterCombo.getSelectedIndex() < 0 && filterCombo.getItemCount() > 0) {
                filterCombo.setSelectedIndex(0);
            }
        } finally {
            updatingCombos = false;
        }
    }

    private void repopulateCombo(JComboBox<String> combo, List<String> items, String preferred) {
        combo.removeAllItems();
        for (String item : items) {
            combo.addItem(item);
        }
        if (!preferred.isEmpty()) {
            combo.setSelectedItem(preferred);
            if (combo.isEditable()) {
                combo.getEditor().setItem(preferred);
            }
        } else if (!items.isEmpty()) {
            combo.setSelectedIndex(0);
        }
    }

    private String getComboValue(JComboBox<String> combo) {
        Object item = combo.isEditable() ? combo.getEditor().getItem() : combo.getSelectedItem();
        return item == null ? "" : item.toString().trim();
    }

    private Map<String, BaselineProfile> buildProfileCache() {
        Map<String, BaselineProfile> cache = new HashMap<>();
        for (UserActivity act : activities) {
            cache.computeIfAbsent(act.getEmployeeId(), id -> {
                BaselineProfile p = new BaselineProfile(id);
                p.calculateBaseline(activities);
                return p;
            });
        }
        return cache;
    }

    private void refreshOverview() {
        Map<String, BaselineProfile> cache = buildProfileCache();
        List<String> empIds = getSortedEmployeeIds();

        int[] hourCounts = new int[24];
        int[] hourMaxRisk = new int[24];
        Map<String, Integer> empMaxRisk = new HashMap<>();

        long critical = 0;
        long night = 0;
        for (UserActivity act : activities) {
            int score = computeRiskScore(act, cache.get(act.getEmployeeId()));
            if (score >= 70) {
                critical++;
            }
            if (act.isOffHours()) {
                night++;
            }
            int h = act.getTimestamp().getHour();
            hourCounts[h]++;
            if (score > hourMaxRisk[h]) {
                hourMaxRisk[h] = score;
            }
            empMaxRisk.merge(act.getEmployeeId(), score, Math::max);
        }

        List<String> recentAlerts = AlertLogger.readRecentAlerts(500);

        ovTotalValue.setText(String.valueOf(activities.size()));
        ovTotalMeta.setText(empIds.size() + " employé(s) suivi(s)");
        ovCritValue.setText(String.valueOf(critical));
        ovNightValue.setText(String.valueOf(night));
        ovAlertsValue.setText(String.valueOf(recentAlerts.size()));

        hourlyChart.setData(hourCounts, hourMaxRisk);

        // Watchlist ranked by max risk
        watchlistPanel.removeAll();
        empMaxRisk.entrySet().stream()
                .sorted(Map.Entry.<String, Integer>comparingByValue(Comparator.reverseOrder()))
                .forEach(entry -> {
                    String empId = entry.getKey();
                    int score = entry.getValue();
                    int count = cache.get(empId).getSampleSize();
                    watchlistPanel.add(new WatchlistRow(empId, count, score, () -> openEmployeeAnalysis(empId)));
                    watchlistPanel.add(Box.createVerticalStrut(4));
                });
        if (empMaxRisk.isEmpty()) {
            JLabel empty = new JLabel("Aucun employé enregistré");
            empty.setFont(FONT_UI);
            empty.setForeground(TEXT_MUTED);
            watchlistPanel.add(empty);
        }
        watchlistPanel.revalidate();
        watchlistPanel.repaint();

        // Recent 4 alerts
        int from = Math.max(0, recentAlerts.size() - 4);
        List<String> last4 = recentAlerts.subList(from, recentAlerts.size());
        if (last4.isEmpty()) {
            ovAlertsArea.setText("Aucune alerte enregistrée dans " + AlertLogger.getDefaultLogFile());
        } else {
            StringBuilder sb = new StringBuilder();
            for (String line : last4) {
                sb.append(line).append(System.lineSeparator());
            }
            ovAlertsArea.setText(sb.toString().trim());
            ovAlertsArea.setCaretPosition(0);
        }
    }

    private void refreshJournalTable() {
        tableModel.setRowCount(0);
        Map<String, BaselineProfile> cache = buildProfileCache();
        String filter = getComboValue(filterCombo);
        String query = journalSearchField.getText().trim().toLowerCase(Locale.ROOT);
        int shown = 0;

        for (UserActivity act : activities) {
            int score = computeRiskScore(act, cache.get(act.getEmployeeId()));
            if (!matchesFilter(act, score, filter) || !matchesSearch(act, query)) {
                continue;
            }
            tableModel.addRow(new Object[]{
                    act.getEmployeeId(),
                    act.getActionType(),
                    String.format(Locale.US, "%.1f", act.getDataVolumeMb()),
                    act.getTimestamp().toString().replace('T', ' '),
                    formatFlags(act),
                    score + " / 100"
            });
            shown++;
        }
        String count = shown + " / " + activities.size();
        journalCountLabel.setText(shown == 0 && !activities.isEmpty() ? count + " · aucun résultat" : count);
    }

    private boolean matchesSearch(UserActivity act, String query) {
        if (query.isEmpty()) {
            return true;
        }
        String haystack = (act.getEmployeeId() + " " + act.getActionType() + " "
                + act.getTimestamp().toString().replace('T', ' ') + " " + formatFlags(act))
                .toLowerCase(Locale.ROOT);
        return haystack.contains(query);
    }

    private boolean matchesFilter(UserActivity act, int score, String filter) {
        if (filter.isEmpty() || FILTER_ALL.equals(filter)) {
            return true;
        }
        if (FILTER_CRITICAL.equals(filter)) {
            return score >= 70;
        }
        if (FILTER_NIGHT.equals(filter)) {
            return act.isOffHours();
        }
        if (FILTER_SENSITIVE.equals(filter)) {
            return act.isSensitiveAction();
        }
        if (filter.startsWith("Employé · ")) {
            return filter.substring("Employé · ".length()).equalsIgnoreCase(act.getEmployeeId());
        }
        return true;
    }

    private void refreshScanPage() {
        String empId = getComboValue(scanEmpCombo);
        if (empId.isEmpty()) {
            scanSampleValue.setText("0");
            scanVolMeanValue.setText("-");
            scanHourMeanValue.setText("-");
            scanVolStdValue.setText("-");
            scatterChart.setData(List.of(), 0.0, Map.of());
            scanGauge.setScore(0);
            setConsoleText(scanConsoleArea,
                    "Aucun employé enregistré.\n\nAjoutez une activité ou importez un CSV pour commencer l'analyse.", true);
            return;
        }

        BaselineProfile profile = new BaselineProfile(empId);
        profile.calculateBaseline(activities);
        List<UserActivity> empActs = activities.stream()
                .filter(a -> empId.equalsIgnoreCase(a.getEmployeeId()))
                .toList();

        scanSampleValue.setText(profile.getSampleSize() + " acts");
        if (profile.getSampleSize() == 0) {
            scanVolMeanValue.setText("N/A");
            scanHourMeanValue.setText("N/A");
            scanVolStdValue.setText("N/A");
            scatterChart.setData(List.of(), 0.0, Map.of());
            scanGauge.setScore(0);
            setConsoleText(scanConsoleArea, "Aucune activité enregistrée pour " + empId + ".", true);
            return;
        }

        scanVolMeanValue.setText(String.format(Locale.US, "%.1f Mo", profile.getMeanVolume()));
        scanHourMeanValue.setText(String.format(Locale.US, "%.1fh", profile.getMeanHour()));
        scanVolStdValue.setText(String.format(Locale.US, "%.1f Mo", profile.getStdDevVolume()));

        Map<UserActivity, Integer> scores = new HashMap<>();
        int maxScore = 0;
        for (UserActivity act : empActs) {
            int s = computeRiskScore(act, profile);
            scores.put(act, s);
            if (s > maxScore) {
                maxScore = s;
            }
        }
        scatterChart.setData(empActs, profile.getMeanVolume(), scores);
        scanGauge.setScore(maxScore);

        String official = officialScanReports.get(empId);
        setConsoleText(scanConsoleArea, official != null ? official : buildScanPreview(empId, empActs, scores), false);
    }

    private String buildScanPreview(String empId, List<UserActivity> empActs, Map<UserActivity, Integer> scores) {
        List<UserActivity> risky = empActs.stream()
                .filter(a -> scores.getOrDefault(a, 0) >= 40)
                .sorted(Comparator.comparingInt((UserActivity a) -> scores.getOrDefault(a, 0)).reversed())
                .toList();

        StringBuilder sb = new StringBuilder();
        sb.append("Aperçu · ").append(empActs.size()).append(" activité(s), ")
                .append(risky.size()).append(" à surveiller (score >= 40)\n\n");
        if (risky.isEmpty()) {
            sb.append("Aucune activité à risque pour ").append(empId).append(".\n");
        } else {
            for (UserActivity a : risky) {
                sb.append(String.format(Locale.US, "%3d/100  %-16s %7.1f Mo  %s  %s%n",
                        scores.getOrDefault(a, 0),
                        a.getActionType(),
                        a.getDataVolumeMb(),
                        a.getTimestamp().format(SHORT_TS),
                        formatFlags(a)));
            }
        }
        sb.append("\n« Lancer le scan » exécute DeviationAnalyzer et enregistre les alertes dans logs/alerts.log.");
        return sb.toString();
    }

    private void refreshStreamsPage() {
        // Total volume per employee
        List<BarEntry> volumeEntries = activities.stream()
                .collect(Collectors.groupingBy(
                        UserActivity::getEmployeeId,
                        Collectors.summingDouble(UserActivity::getDataVolumeMb)
                ))
                .entrySet().stream()
                .sorted(Map.Entry.<String, Double>comparingByValue(Comparator.reverseOrder()))
                .map(e -> new BarEntry(e.getKey(), e.getValue(), String.format(Locale.US, "%.1f Mo", e.getValue())))
                .toList();
        volumeBarChart.setEntries(volumeEntries);

        // Action counts
        List<BarEntry> actionEntries = activities.stream()
                .collect(Collectors.groupingBy(UserActivity::getActionType, Collectors.counting()))
                .entrySet().stream()
                .sorted(Map.Entry.<String, Long>comparingByValue(Comparator.reverseOrder()))
                .map(e -> new BarEntry(e.getKey(), e.getValue(), String.valueOf(e.getValue())))
                .toList();
        actionBarChart.setEntries(actionEntries);

        // Off-hours list
        List<UserActivity> offHours = activities.stream()
                .filter(UserActivity::isOffHours)
                .toList();
        if (offHours.isEmpty()) {
            offHoursListArea.setText("Aucune activité hors horaires enregistrée");
        } else {
            StringBuilder sb = new StringBuilder();
            for (UserActivity act : offHours) {
                sb.append(String.format(Locale.US, "%s  %-16s  %6.1f Mo  %s%n",
                        act.getEmployeeId(),
                        act.getActionType(),
                        act.getDataVolumeMb(),
                        act.getTimestamp().toString().replace('T', ' ')));
            }
            offHoursListArea.setText(sb.toString().trim());
            offHoursListArea.setCaretPosition(0);
        }
    }

    private void refreshAlertsLog() {
        List<String> lines = AlertLogger.readRecentAlerts(ALERT_HISTORY_LIMIT);
        if (lines.isEmpty()) {
            alertLogArea.setText("Aucune alerte enregistrée dans " + AlertLogger.getDefaultLogFile());
            return;
        }
        StringBuilder sb = new StringBuilder();
        for (String line : lines) {
            sb.append(line).append(System.lineSeparator());
        }
        alertLogArea.setText(sb.toString().trim());
        alertLogArea.setCaretPosition(alertLogArea.getDocument().getLength());
    }

    private void updateFormLivePreview() {
        UserActivity candidate = readFormActivity(false);
        if (candidate == null) {
            formGauge.setScore(0);
            return;
        }
        BaselineProfile profile = new BaselineProfile(candidate.getEmployeeId());
        profile.calculateBaseline(activities);
        formGauge.setScore(computeRiskScore(candidate, profile));
    }

    // ==================== ACTIONS ====================
    private void onSyncDb() {
        activities.clear();
        activities.addAll(dbManager.loadAllActivities());
        refreshAllData();
        showToast("Base synchronisée · " + activities.size() + " activités", COLOR_NORMAL);
    }

    private void onOpenScanFromSelectedRow() {
        int viewRow = activityTable.getSelectedRow();
        if (viewRow < 0) {
            showToast("Sélectionnez une ligne, ou double-cliquez directement dessus", ACCENT_AMBER);
            return;
        }
        openEmployeeAnalysis(employeeAtViewRow(viewRow));
    }

    private String employeeAtViewRow(int viewRow) {
        int modelRow = activityTable.convertRowIndexToModel(viewRow);
        return String.valueOf(tableModel.getValueAt(modelRow, 0));
    }

    private void openEmployeeAnalysis(String empId) {
        updatingCombos = true;
        try {
            scanEmpCombo.setSelectedItem(empId);
        } finally {
            updatingCombos = false;
        }
        showPage(PAGE_SCAN);
    }

    /**
     * Reads the form. In live mode (submit = false) only non-empty fields are validated,
     * so the user is not scolded while typing. On submit, empty fields are flagged too.
     */
    private UserActivity readFormActivity(boolean submit) {
        String empId = getComboValue(formEmpCombo);
        String volText = formVolumeField.getText().trim();

        String empError = (submit && empId.isEmpty()) ? "Identifiant requis" : null;
        String volError = null;
        double volume = 0.0;
        if (volText.isEmpty()) {
            if (submit) {
                volError = "Volume requis";
            }
        } else {
            try {
                volume = Double.parseDouble(volText);
                if (Double.isNaN(volume) || Double.isInfinite(volume) || volume < 0) {
                    volError = "Le volume doit être un nombre positif ou nul";
                }
            } catch (NumberFormatException ex) {
                volError = "Nombre attendu, par exemple 15.0";
            }
        }

        UserActivity candidate = null;
        if (!empId.isEmpty() && !volText.isEmpty() && volError == null) {
            int hour = (Integer) formHourSpinner.getValue();
            String action = getComboValue(formActionCombo);
            LocalDateTime ts = LocalDateTime.now().withHour(hour).withMinute(15).withSecond(0).withNano(0);
            try {
                candidate = new UserActivity(empId, action, volume, ts);
            } catch (IllegalArgumentException ex) {
                empError = ex.getMessage();
            }
        }

        if (submit || !empId.isEmpty()) {
            setFieldError(formEmpCombo, formEmpError, empError);
        }
        if (submit || !volText.isEmpty()) {
            setFieldError(formVolumeField, formVolumeError, volError);
        }
        if (submit && candidate == null) {
            if (empError != null) {
                formEmpCombo.requestFocusInWindow();
            } else {
                formVolumeField.requestFocusInWindow();
            }
        }
        return candidate;
    }

    private void onAddAndAnalyze() {
        UserActivity act = readFormActivity(true);
        if (act == null) {
            return;
        }
        dbManager.insertActivity(act);
        activities.clear();
        activities.addAll(dbManager.loadAllActivities());
        refreshAllData();

        BaselineProfile profile = new BaselineProfile(act.getEmployeeId());
        profile.calculateBaseline(activities);
        int score = computeRiskScore(act, profile);
        formGauge.setScore(score);

        boolean[] triggered = new boolean[1];
        String output = runAnalyzerCapturingOutput(act, profile, triggered);
        String verdict = "Enregistré dans SQLite\n"
                + act.toCsv() + "\n"
                + "Score : " + score + " / 100 (" + riskLabel(score) + ")\n\n"
                + (output.isEmpty() ? "Aucune anomalie Z-score détectée" : output);
        setConsoleText(formVerdictArea, verdict, false);
        refreshOverview();
        refreshAlertsLog();
        showToast("Activité enregistrée · " + act.getEmployeeId() + " · risque " + score + "/100", riskColor(score));
    }

    private void onTestRiskNoSave() {
        UserActivity candidate = readFormActivity(true);
        if (candidate == null) {
            return;
        }
        BaselineProfile profile = new BaselineProfile(candidate.getEmployeeId());
        profile.calculateBaseline(activities);
        int score = computeRiskScore(candidate, profile);
        formGauge.setScore(score);

        boolean[] triggered = new boolean[1];
        String output = runAnalyzerCapturingOutput(candidate, profile, triggered);
        String verdict = "Simulation · rien n'a été ajouté à SQLite\n"
                + candidate.toCsv() + "\n"
                + "Score : " + score + " / 100 (" + riskLabel(score) + ")\n\n"
                + (!output.isEmpty()
                ? output
                : (score >= 70 ? "Risque élevé détecté pour " + candidate.getEmployeeId() : "Aucune anomalie détectée pour ce scénario"));
        setConsoleText(formVerdictArea, verdict, false);
        refreshOverview();
        refreshAlertsLog();
        showToast("Simulation · risque " + score + "/100 · SQLite inchangée", ACCENT_CYAN);
    }

    private void onScanEmployee() {
        String empId = getComboValue(scanEmpCombo);
        if (empId.isEmpty()) {
            showToast("Aucun employé à analyser", ACCENT_AMBER);
            return;
        }
        List<UserActivity> empActs = activities.stream()
                .filter(a -> empId.equalsIgnoreCase(a.getEmployeeId()))
                .toList();
        if (empActs.isEmpty()) {
            setConsoleText(scanConsoleArea, "Aucune activité trouvée pour " + empId, true);
            return;
        }

        BaselineProfile profile = new BaselineProfile(empId);
        profile.calculateBaseline(activities);
        refreshScanPage();

        StringBuilder sb = new StringBuilder("Scan officiel · DeviationAnalyzer · alertes enregistrées dans logs/alerts.log\n\n");
        int flagged = 0;
        for (UserActivity act : empActs) {
            boolean[] triggered = new boolean[1];
            String output = runAnalyzerCapturingOutput(act, profile, triggered);
            if (triggered[0]) {
                flagged++;
                int s = computeRiskScore(act, profile);
                sb.append("[").append(s).append("/100] ").append(output).append(System.lineSeparator());
            }
        }
        if (flagged == 0) {
            sb.append("Aucune anomalie détectée sur ").append(empActs.size()).append(" activité(s) pour ").append(empId);
        } else {
            sb.append(System.lineSeparator()).append(flagged).append(" anomalie(s) signalée(s) sur ").append(empActs.size()).append(" activité(s)");
        }
        String report = sb.toString().trim();
        officialScanReports.put(empId, report);
        setConsoleText(scanConsoleArea, report, false);
        refreshOverview();
        refreshAlertsLog();
        if (flagged == 0) {
            showToast("Scan terminé · aucune anomalie pour " + empId, COLOR_NORMAL);
        } else {
            showToast("Scan terminé · " + flagged + " anomalie(s) ajoutée(s) au journal", ACCENT_AMBER);
        }
    }

    private void onBrowseCsv() {
        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle("Sélectionner un fichier CSV");
        chooser.setFileFilter(new FileNameExtensionFilter("Fichiers CSV (*.csv)", "csv"));
        File samplesDir = new File("samples");
        chooser.setCurrentDirectory(samplesDir.isDirectory() ? samplesDir : new File("."));
        if (chooser.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
            csvPathField.setText(chooser.getSelectedFile().getAbsolutePath());
        }
    }

    private void onImportCsv() {
        String raw = csvPathField.getText().trim();
        if (raw.isEmpty()) {
            setFieldError(csvPathField, null, "requis");
            csvPathField.requestFocusInWindow();
            showToast("Indiquez le chemin d'un fichier CSV", COLOR_CRITICAL);
            return;
        }
        Path csvPath;
        try {
            csvPath = Paths.get(raw);
        } catch (InvalidPathException ex) {
            setFieldError(csvPathField, null, "invalide");
            showToast("Chemin invalide : " + raw, COLOR_CRITICAL);
            return;
        }
        if (!Files.isRegularFile(csvPath)) {
            setFieldError(csvPathField, null, "introuvable");
            csvPathField.requestFocusInWindow();
            showToast("Fichier introuvable : " + csvPath.getFileName(), COLOR_CRITICAL);
            return;
        }
        setFieldError(csvPathField, null, null);

        int imported = 0;
        int ignored = 0;
        int lineNum = 0;
        StringBuilder details = new StringBuilder();

        try (BufferedReader reader = Files.newBufferedReader(csvPath, StandardCharsets.UTF_8)) {
            String line;
            while ((line = reader.readLine()) != null) {
                lineNum++;
                String trimmed = line.trim();
                if (trimmed.isEmpty() || trimmed.toLowerCase(Locale.ROOT).startsWith("employeeid")) {
                    continue;
                }
                try {
                    UserActivity act = UserActivity.fromCsv(trimmed);
                    dbManager.insertActivity(act);
                    imported++;
                    details.append("[OK]     L").append(lineNum).append("  ").append(act.toCsv()).append(System.lineSeparator());
                } catch (RuntimeException ex) {
                    ignored++;
                    details.append("[IGNORÉ] L").append(lineNum).append("  ").append(ex.getMessage()).append(System.lineSeparator());
                }
            }
        } catch (IOException ex) {
            showToast("Lecture impossible : " + ex.getMessage(), COLOR_CRITICAL);
            return;
        }

        activities.clear();
        activities.addAll(dbManager.loadAllActivities());
        refreshAllData();

        String report = "Source : " + csvPath + "\n"
                + "Importées : " + imported + "  ·  Ignorées : " + ignored + "\n\n"
                + details;
        setConsoleText(csvReportArea, report.trim(), false);

        if (imported == 0 && ignored == 0) {
            showToast("Le fichier ne contient aucune activité", ACCENT_AMBER);
        } else if (imported == 0) {
            showToast("Aucune ligne valide · " + ignored + " ignorée(s)", COLOR_CRITICAL);
        } else if (ignored > 0) {
            showToast(imported + " activité(s) importée(s) · " + ignored + " ignorée(s)", ACCENT_AMBER);
        } else {
            showToast(imported + " activité(s) importée(s) dans SQLite", COLOR_NORMAL);
        }
    }

    private void onEmitTestAlert() {
        String empId = getComboValue(alertEmpCombo);
        if (empId.isEmpty()) {
            setFieldError(alertEmpCombo, null, "requis");
            alertEmpCombo.requestFocusInWindow();
            showToast("Indiquez l'employé concerné par l'alerte", COLOR_CRITICAL);
            return;
        }
        setFieldError(alertEmpCombo, null, null);

        String label = getComboValue(alertSeverityCombo);
        String code = "HIGH";
        for (String[] sev : SEVERITIES) {
            if (sev[0].equals(label)) {
                code = sev[1];
            }
        }
        int risk = (Integer) alertRiskSpinner.getValue();
        String msg = alertMessageField.getText().trim();
        if (msg.isEmpty()) {
            msg = "Alerte de test SOC";
        }
        AlertLogger.logAlert(empId, code, risk, msg);
        refreshAlertsLog();
        refreshOverview();
        showToast("Alerte « " + label + " » émise pour " + empId + " · " + risk + "/100", riskColor(risk));
    }

    private String runAnalyzerCapturingOutput(UserActivity candidate, BaselineProfile profile, boolean[] triggeredOut) {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        PrintStream capture = new PrintStream(baos, true, StandardCharsets.UTF_8);
        PrintStream orig = System.out;
        boolean triggered;
        try {
            System.setOut(capture);
            triggered = analyzer.analyze(candidate, profile, logger);
        } finally {
            System.setOut(orig);
        }
        triggeredOut[0] = triggered;
        String output = baos.toString(StandardCharsets.UTF_8).trim();
        if (!output.isEmpty()) {
            System.out.println(output);
        }
        return output;
    }

    private String formatFlags(UserActivity act) {
        boolean night = act.isOffHours();
        boolean sens = act.isSensitiveAction();
        if (night && sens) {
            return "Nuit · Sensible";
        }
        if (night) {
            return "Nuit";
        }
        if (sens) {
            return "Sensible";
        }
        return "Normal";
    }

    private int computeRiskScore(UserActivity act, BaselineProfile profile) {
        if (act == null || profile == null) {
            return 0;
        }
        double score = switch (act.getActionType()) {
            case UserActivity.ACTION_USB_EXPORT -> 35;
            case UserActivity.ACTION_SENSITIVE_ACCESS -> 25;
            case UserActivity.ACTION_FILE_COPY -> 10;
            default -> 2;
        };

        double volStd = profile.getStdDevVolume();
        if (volStd > 0.01) {
            double zVol = Math.max(0.0, (act.getDataVolumeMb() - profile.getMeanVolume()) / volStd);
            score += Math.min(40.0, zVol * 15.0);
        } else if (act.getDataVolumeMb() > 100.0) {
            score += 25.0;
        }

        double hourStd = profile.getStdDevHour();
        if (hourStd > 0.01) {
            double zHour = Math.abs(act.getTimestamp().getHour() - profile.getMeanHour()) / hourStd;
            score += Math.min(15.0, zHour * 6.0);
        }
        if (act.isOffHours()) {
            score += 15.0;
        }

        return (int) Math.min(100, Math.round(score));
    }

    private static Color riskColor(int score) {
        if (score >= 70) {
            return COLOR_CRITICAL;
        }
        if (score >= 40) {
            return ACCENT_AMBER;
        }
        return COLOR_NORMAL;
    }

    private static String riskLabel(int score) {
        if (score >= 70) {
            return "Critique";
        }
        if (score >= 40) {
            return "Moyen";
        }
        return "Faible";
    }

    // ==================== UX HELPERS ====================
    private static void installTooltipStyle() {
        UIManager.put("ToolTip.background", BG_SIDEBAR);
        UIManager.put("ToolTip.foreground", SIDEBAR_TEXT);
        UIManager.put("ToolTip.font", new Font("Segoe UI", Font.PLAIN, 12));
        UIManager.put("ToolTip.border", BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(SIDEBAR_BORDER),
                new EmptyBorder(6, 10, 6, 10)
        ));
        ToolTipManager.sharedInstance().setInitialDelay(120);
        ToolTipManager.sharedInstance().setReshowDelay(0);
    }

    private void installKeyboardShortcuts() {
        JRootPane rootPane = getRootPane();
        InputMap inputMap = rootPane.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW);
        ActionMap actionMap = rootPane.getActionMap();

        String[] order = {PAGE_OVERVIEW, PAGE_JOURNAL, PAGE_SCAN, PAGE_STREAMS, PAGE_SIMULATE, PAGE_IMPORT, PAGE_ALERTS};
        for (int i = 0; i < order.length; i++) {
            String page = order[i];
            String key = "nav-" + page;
            inputMap.put(KeyStroke.getKeyStroke(KeyEvent.VK_1 + i, InputEvent.CTRL_DOWN_MASK), key);
            actionMap.put(key, new RunnableAction(() -> showPage(page)));
        }

        inputMap.put(KeyStroke.getKeyStroke(KeyEvent.VK_F, InputEvent.CTRL_DOWN_MASK), "focus-search");
        actionMap.put("focus-search", new RunnableAction(() -> {
            showPage(PAGE_JOURNAL);
            journalSearchField.requestFocusInWindow();
            journalSearchField.selectAll();
        }));
    }

    /** Small notification in the bottom-right corner: fades in, stays ~2.6 s, fades out. */
    private void showToast(String message, Color accent) {
        JLayeredPane layers = getLayeredPane();
        if (toastTimer != null) {
            toastTimer.stop();
        }
        if (activeToast != null) {
            layers.remove(activeToast);
            layers.repaint(activeToast.getBounds());
        }

        ToastPanel toast = new ToastPanel(message, accent);
        Dimension size = toast.getPreferredSize();
        int x = Math.max(16, layers.getWidth() - size.width - 24);
        int y = Math.max(16, layers.getHeight() - size.height - 24);
        toast.setBounds(x, y + 8, size.width, size.height);
        layers.add(toast, JLayeredPane.POPUP_LAYER);
        activeToast = toast;

        long start = System.currentTimeMillis();
        toastTimer = new Timer(16, e -> {
            long elapsed = System.currentTimeMillis() - start;
            if (elapsed < 180) {
                float t = elapsed / 180f;
                toast.setAlpha(t);
                toast.setLocation(x, y + Math.round(8 * (1f - t)));
            } else if (elapsed < 2800) {
                toast.setAlpha(1f);
                toast.setLocation(x, y);
            } else if (elapsed < 3000) {
                toast.setAlpha(1f - (elapsed - 2800) / 200f);
            } else {
                ((Timer) e.getSource()).stop();
                Rectangle bounds = toast.getBounds();
                layers.remove(toast);
                layers.repaint(bounds);
                if (activeToast == toast) {
                    activeToast = null;
                }
            }
        });
        toastTimer.start();
    }

    private void setFieldError(JComponent field, JLabel errorLabel, String message) {
        Color color = (message == null) ? BORDER_STRONG : COLOR_CRITICAL;
        if (field instanceof JTextField) {
            field.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createLineBorder(color),
                    new EmptyBorder(6, 10, 6, 10)
            ));
        } else {
            field.setBorder(BorderFactory.createLineBorder(color));
        }
        if (errorLabel != null) {
            errorLabel.setText(message == null ? " " : message);
        }
    }

    private void setConsoleText(JTextArea area, String text, boolean placeholder) {
        area.setForeground(placeholder ? TEXT_MUTED : CONSOLE_TEXT);
        area.setText(text);
        area.setCaretPosition(0);
    }

    private JLabel createErrorLabel() {
        JLabel l = new JLabel(" ");
        l.setFont(new Font("Segoe UI", Font.PLAIN, 11));
        l.setForeground(COLOR_CRITICAL);
        return l;
    }

    private HintTextField createSearchField(String hint) {
        HintTextField f = new HintTextField(hint);
        f.setBackground(BG_RAISED);
        f.setForeground(TEXT_PRIMARY);
        f.setCaretColor(TEXT_PRIMARY);
        f.setFont(FONT_UI);
        f.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(BORDER_STRONG),
                new EmptyBorder(6, 30, 6, 10)
        ));
        f.setToolTipText("Ctrl+F pour y accéder · Échap pour effacer");
        return f;
    }

    // ==================== UI HELPERS ====================
    private RoundedPanel createCard(LayoutManager layout, int padding) {
        return createCard(layout, padding, null);
    }

    private RoundedPanel createCard(LayoutManager layout, int padding, Color accentTop) {
        RoundedPanel card = new RoundedPanel(12, BG_CARD, BORDER_HAIRLINE, accentTop);
        card.setLayout(layout);
        card.setBorder(new EmptyBorder(padding, padding, padding, padding));
        return card;
    }

    private JPanel createStatCard(String label, JLabel valueLabel, JLabel metaLabel, Color accentTop) {
        RoundedPanel card = createCard(new GridLayout(3, 1, 0, 4), 18, accentTop);
        JLabel l = new JLabel(label);
        l.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        l.setForeground(TEXT_SECONDARY);
        card.add(l);
        card.add(valueLabel);
        card.add(metaLabel);
        return card;
    }

    private JPanel createCompactStatCard(String label, JLabel valueLabel) {
        RoundedPanel card = createCard(new GridLayout(2, 1, 0, 4), 16);
        JLabel l = new JLabel(label);
        l.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        l.setForeground(TEXT_SECONDARY);
        card.add(l);
        card.add(valueLabel);
        return card;
    }

    private JLabel createCardTitle(String text) {
        JLabel l = new JLabel(text);
        l.setFont(FONT_CARD_TITLE);
        l.setForeground(TEXT_PRIMARY);
        return l;
    }

    private JLabel createKpiLabel(Color color) {
        JLabel l = new JLabel("0");
        l.setFont(FONT_KPI);
        l.setForeground(color);
        return l;
    }

    private JLabel createSmallKpiLabel() {
        JLabel l = new JLabel("-");
        l.setFont(FONT_KPI_SMALL);
        l.setForeground(TEXT_PRIMARY);
        return l;
    }

    private JLabel createMetaLabel() {
        JLabel l = new JLabel("-");
        l.setFont(FONT_MONO);
        l.setForeground(TEXT_MUTED);
        return l;
    }

    private JLabel fixedMeta(String text) {
        JLabel l = new JLabel(text);
        l.setFont(FONT_MONO);
        l.setForeground(TEXT_MUTED);
        return l;
    }

    private JTextArea createConsoleArea() {
        JTextArea area = new JTextArea();
        area.setEditable(false);
        area.setBackground(BG_RAISED);
        area.setForeground(new Color(0x1E, 0x29, 0x3B));
        area.setCaretColor(TEXT_PRIMARY);
        area.setFont(FONT_MONO);
        area.setLineWrap(true);
        area.setWrapStyleWord(true);
        area.setBorder(new EmptyBorder(8, 10, 8, 10));
        return area;
    }

    private JTextField createDarkField(String value, int cols) {
        JTextField f = new JTextField(value, cols);
        f.setBackground(BG_RAISED);
        f.setForeground(TEXT_PRIMARY);
        f.setCaretColor(TEXT_PRIMARY);
        f.setFont(FONT_MONO);
        f.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(BORDER_STRONG),
                new EmptyBorder(6, 10, 6, 10)
        ));
        return f;
    }

    private JSpinner createDarkSpinner(int value, int min, int max) {
        JSpinner sp = new JSpinner(new SpinnerNumberModel(value, min, max, 1));
        sp.setBackground(BG_RAISED);
        sp.setBorder(BorderFactory.createLineBorder(BORDER_STRONG));
        JComponent editor = sp.getEditor();
        if (editor instanceof JSpinner.DefaultEditor de) {
            JTextField tf = de.getTextField();
            tf.setBackground(BG_RAISED);
            tf.setForeground(TEXT_PRIMARY);
            tf.setCaretColor(TEXT_PRIMARY);
            tf.setFont(FONT_MONO);
            tf.setBorder(new EmptyBorder(4, 8, 4, 8));
        }
        return sp;
    }

    private JComboBox<String> createDarkCombo() {
        JComboBox<String> cb = new JComboBox<>();
        cb.setBackground(BG_RAISED);
        cb.setForeground(TEXT_PRIMARY);
        cb.setFont(FONT_UI);
        cb.setBorder(BorderFactory.createLineBorder(BORDER_STRONG));
        cb.setUI(new DarkComboBoxUI());
        cb.setRenderer(new DefaultListCellRenderer() {
            private static final long serialVersionUID = 1L;

            @Override
            public Component getListCellRendererComponent(
                    JList<?> list, Object value, int index, boolean isSelected, boolean cellHasFocus) {
                JLabel l = (JLabel) super.getListCellRendererComponent(list, value, index, isSelected, cellHasFocus);
                l.setFont(FONT_UI);
                l.setBorder(new EmptyBorder(5, 10, 5, 10));
                if (isSelected) {
                    l.setBackground(TABLE_SELECTED);
                    l.setForeground(ACCENT_PRIMARY);
                } else {
                    l.setBackground(BG_CARD);
                    l.setForeground(TEXT_PRIMARY);
                }
                return l;
            }
        });
        return cb;
    }

    private void styleEditableCombo(JComboBox<String> cb) {
        Component comp = cb.getEditor().getEditorComponent();
        if (comp instanceof JTextField tf) {
            tf.setBackground(BG_RAISED);
            tf.setForeground(TEXT_PRIMARY);
            tf.setCaretColor(TEXT_PRIMARY);
            tf.setFont(FONT_MONO);
            tf.setBorder(new EmptyBorder(4, 10, 4, 10));
        }
    }

    private void styleDarkTable(JTable table) {
        table.setBackground(BG_CARD);
        table.setForeground(TEXT_PRIMARY);
        table.setGridColor(BORDER_HAIRLINE);
        table.setShowVerticalLines(false);
        table.setRowHeight(34);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.setAutoCreateRowSorter(true);
        table.setFillsViewportHeight(true);
        table.setDefaultRenderer(Object.class, new DarkTableRenderer());

        JTableHeader header = table.getTableHeader();
        header.setBackground(BG_RAISED);
        header.setForeground(TEXT_MUTED);
        header.setFont(new Font("Segoe UI", Font.BOLD, 12));
        header.setBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, BORDER_HAIRLINE));
        header.setReorderingAllowed(false);
        header.setDefaultRenderer(new DefaultTableCellRenderer() {
            private static final long serialVersionUID = 1L;

            @Override
            public Component getTableCellRendererComponent(
                    JTable t, Object val, boolean sel, boolean focus, int row, int col) {
                JLabel l = (JLabel) super.getTableCellRendererComponent(t, val, sel, focus, row, col);
                l.setBackground(BG_RAISED);
                l.setForeground(TEXT_MUTED);
                l.setFont(new Font("Segoe UI", Font.BOLD, 12));
                l.setBorder(BorderFactory.createCompoundBorder(
                        BorderFactory.createMatteBorder(0, 0, 1, 0, BORDER_HAIRLINE),
                        new EmptyBorder(9, 12, 9, 12)
                ));
                l.setHorizontalAlignment((col == 2 || col == 5) ? SwingConstants.RIGHT : SwingConstants.LEFT);
                return l;
            }
        });
    }

    private JScrollPane createDarkScrollPane(Component view) {
        JScrollPane sp = new JScrollPane(view);
        sp.setBackground(BG_CARD);
        sp.getViewport().setBackground(BG_CARD);
        sp.setBorder(BorderFactory.createLineBorder(BORDER_HAIRLINE));
        sp.getVerticalScrollBar().setUI(new DarkScrollBarUI());
        sp.getHorizontalScrollBar().setUI(new DarkScrollBarUI());
        sp.getVerticalScrollBar().setPreferredSize(new Dimension(8, 0));
        sp.getHorizontalScrollBar().setPreferredSize(new Dimension(0, 8));
        return sp;
    }

    // ==================== CUSTOM JAVA2D COMPONENTS ====================
    private static class RoundedPanel extends JPanel {
        private static final long serialVersionUID = 1L;
        private final int radius;
        private final Color fillColor;
        private final Color borderColor;
        private final Color accentTopColor;

        private RoundedPanel(int radius, Color fillColor, Color borderColor, Color accentTopColor) {
            this.radius = radius;
            this.fillColor = fillColor;
            this.borderColor = borderColor;
            this.accentTopColor = accentTopColor;
            setOpaque(false);
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            float w = getWidth() - 1f;
            float h = getHeight() - 2f;

            // Soft ambient shadow
            g2.setColor(CARD_SHADOW);
            g2.fill(new RoundRectangle2D.Float(0.5f, 1.5f, w, h, radius, radius));

            RoundRectangle2D shape = new RoundRectangle2D.Float(0.5f, 0.5f, w, h, radius, radius);
            g2.setColor(fillColor);
            g2.fill(shape);

            if (accentTopColor != null) {
                Shape oldClip = g2.getClip();
                g2.setClip(shape);
                g2.setColor(accentTopColor);
                g2.fill(new Rectangle2D.Float(0, 0, getWidth(), 3.5f));
                g2.setClip(oldClip);
            }

            g2.setColor(borderColor);
            g2.draw(shape);
            g2.dispose();
            super.paintComponent(g);
        }
    }

    private enum IconType { HOME, LIST, SCAN, STREAMS, ADD, IMPORT, ALERTS }

    private enum BtnVariant { PRIMARY, SECONDARY, SIDEBAR, LINK }

    private static class StyledButton extends JButton {
        private static final long serialVersionUID = 1L;
        private final BtnVariant variant;
        private final IconType iconType;
        private boolean hovered = false;
        private boolean active = false;

        private StyledButton(String text, BtnVariant variant, IconType iconType) {
            super(text);
            this.variant = variant;
            this.iconType = iconType;
            setOpaque(false);
            setContentAreaFilled(false);
            setBorderPainted(false);
            setFocusPainted(false);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));

            if (variant == BtnVariant.PRIMARY) {
                setFont(FONT_UI_MEDIUM);
                setForeground(Color.WHITE);
                setBorder(new EmptyBorder(8, 16, 8, 16));
            } else if (variant == BtnVariant.SECONDARY) {
                setFont(FONT_UI);
                setForeground(TEXT_PRIMARY);
                setBorder(new EmptyBorder(8, 14, 8, 14));
            } else if (variant == BtnVariant.LINK) {
                setFont(new Font("Segoe UI", Font.BOLD, 12));
                setForeground(ACCENT_PRIMARY);
                setBorder(new EmptyBorder(2, 4, 2, 4));
            } else {
                setFont(FONT_UI);
                setForeground(SIDEBAR_TEXT_MUTED);
                setHorizontalAlignment(SwingConstants.LEFT);
                setBorder(new EmptyBorder(0, 36, 0, 12));
            }

            addMouseListener(new MouseAdapter() {
                @Override
                public void mouseEntered(MouseEvent e) {
                    hovered = true;
                    repaint();
                }

                @Override
                public void mouseExited(MouseEvent e) {
                    hovered = false;
                    repaint();
                }
            });
        }

        static StyledButton primary(String text) {
            return new StyledButton(text, BtnVariant.PRIMARY, null);
        }

        static StyledButton secondary(String text) {
            return new StyledButton(text, BtnVariant.SECONDARY, null);
        }

        static StyledButton link(String text) {
            return new StyledButton(text, BtnVariant.LINK, null);
        }

        static StyledButton sidebar(String text, IconType icon) {
            return new StyledButton(text, BtnVariant.SIDEBAR, icon);
        }

        void setActive(boolean active) {
            this.active = active;
            setForeground(active ? SIDEBAR_TEXT : SIDEBAR_TEXT_MUTED);
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int w = getWidth();
            int h = getHeight();

            if (variant == BtnVariant.PRIMARY) {
                g2.setColor(hovered ? ACCENT_PRIMARY_HOVER : ACCENT_PRIMARY);
                g2.fill(new RoundRectangle2D.Float(0, 0, w, h, 8, 8));
            } else if (variant == BtnVariant.SECONDARY) {
                g2.setColor(hovered ? BG_HOVER : BG_RAISED);
                g2.fill(new RoundRectangle2D.Float(0.5f, 0.5f, w - 1f, h - 1f, 8, 8));
                g2.setColor(BORDER_STRONG);
                g2.draw(new RoundRectangle2D.Float(0.5f, 0.5f, w - 1f, h - 1f, 8, 8));
            } else if (variant == BtnVariant.SIDEBAR) {
                if (active || hovered) {
                    g2.setColor(active ? BG_SIDEBAR_ACTIVE : BG_SIDEBAR_HOVER);
                    g2.fill(new RoundRectangle2D.Float(0, 0, w, h, 8, 8));
                }
                if (active) {
                    g2.setColor(ACCENT_CYAN);
                    g2.fill(new RoundRectangle2D.Float(0, 8, 3, h - 16, 3, 3));
                }
                if (iconType != null) {
                    g2.setColor(active ? ACCENT_CYAN : (hovered ? SIDEBAR_TEXT : SIDEBAR_TEXT_MUTED));
                    paintVectorIcon(g2, iconType, 12, (h - 16) / 2);
                }
            }
            g2.dispose();
            super.paintComponent(g);
        }
    }

    private static void paintVectorIcon(Graphics2D g2, IconType type, int x, int y) {
        g2.setStroke(new BasicStroke(1.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g2.translate(x, y);
        switch (type) {
            case HOME -> {
                g2.draw(new RoundRectangle2D.Float(1, 1, 6, 6, 1.5f, 1.5f));
                g2.draw(new RoundRectangle2D.Float(9, 1, 6, 6, 1.5f, 1.5f));
                g2.draw(new RoundRectangle2D.Float(1, 9, 6, 6, 1.5f, 1.5f));
                g2.draw(new RoundRectangle2D.Float(9, 9, 6, 6, 1.5f, 1.5f));
            }
            case LIST -> {
                g2.drawLine(2, 3, 14, 3);
                g2.drawLine(2, 8, 14, 8);
                g2.drawLine(2, 13, 10, 13);
            }
            case SCAN -> {
                g2.draw(new Ellipse2D.Float(2, 2, 10, 10));
                g2.drawLine(11, 11, 14, 14);
                g2.drawLine(5, 7, 9, 7);
                g2.drawLine(7, 5, 7, 9);
            }
            case STREAMS -> {
                g2.drawLine(2, 14, 14, 14);
                g2.drawLine(4, 14, 4, 8);
                g2.drawLine(8, 14, 8, 3);
                g2.drawLine(12, 14, 12, 6);
            }
            case ADD -> {
                g2.draw(new RoundRectangle2D.Float(1, 1, 14, 14, 3, 3));
                g2.drawLine(8, 4, 8, 12);
                g2.drawLine(4, 8, 12, 8);
            }
            case IMPORT -> {
                g2.drawLine(8, 2, 8, 10);
                g2.drawLine(5, 7, 8, 10);
                g2.drawLine(11, 7, 8, 10);
                g2.drawLine(2, 13, 14, 13);
            }
            case ALERTS -> {
                Path2D p = new Path2D.Float();
                p.moveTo(8, 2);
                p.lineTo(14.5, 13.5);
                p.lineTo(1.5, 13.5);
                p.closePath();
                g2.draw(p);
                g2.drawLine(8, 6, 8, 9);
                g2.drawLine(8, 11, 8, 11);
            }
        }
        g2.translate(-x, -y);
    }

    private static class BrandMark extends JComponent {
        private static final long serialVersionUID = 1L;

        BrandMark() {
            setPreferredSize(new Dimension(20, 20));
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setColor(ACCENT_CYAN);
            g2.setStroke(new BasicStroke(1.8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            Path2D shield = new Path2D.Float();
            shield.moveTo(10, 2);
            shield.lineTo(17, 5);
            shield.lineTo(17, 10.5);
            shield.curveTo(17, 14.5, 13.5, 17, 10, 18.5);
            shield.curveTo(6.5, 17, 3, 14.5, 3, 10.5);
            shield.lineTo(3, 5);
            shield.closePath();
            g2.draw(shield);
            g2.fill(new Ellipse2D.Float(8, 8, 4, 4));
            g2.dispose();
        }
    }

    private static class StatusDot extends JComponent {
        private static final long serialVersionUID = 1L;
        private Color color;

        StatusDot(Color color) {
            this.color = color;
            setPreferredSize(new Dimension(8, 8));
        }

        void setDotColor(Color color) {
            this.color = color;
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setColor(color);
            g2.fill(new Ellipse2D.Float(1, 1, 6, 6));
            g2.dispose();
        }
    }

    private static class WatchlistRow extends JPanel {
        private static final long serialVersionUID = 1L;
        private boolean hovered = false;

        WatchlistRow(String empId, int count, int score, Runnable onClick) {
            setOpaque(false);
            setLayout(new BorderLayout(8, 0));
            setBorder(new EmptyBorder(8, 10, 8, 10));
            setMaximumSize(new Dimension(Integer.MAX_VALUE, 44));
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));

            JPanel left = new JPanel(new GridLayout(2, 1, 0, 1));
            left.setOpaque(false);
            JLabel idLabel = new JLabel(empId);
            idLabel.setFont(FONT_UI_MEDIUM);
            idLabel.setForeground(TEXT_PRIMARY);
            JLabel meta = new JLabel(count + " act.");
            meta.setFont(new Font("Consolas", Font.PLAIN, 11));
            meta.setForeground(TEXT_MUTED);
            left.add(idLabel);
            left.add(meta);

            Color scColor = riskColor(score);
            JLabel scoreLabel = new JLabel(score + "/100");
            scoreLabel.setFont(new Font("Consolas", Font.BOLD, 12));
            scoreLabel.setForeground(scColor);
            scoreLabel.setHorizontalAlignment(SwingConstants.RIGHT);

            JPanel bar = new JPanel() {
                private static final long serialVersionUID = 1L;

                @Override
                protected void paintComponent(Graphics g) {
                    Graphics2D g2 = (Graphics2D) g.create();
                    g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                    int y = (getHeight() - 4) / 2;
                    g2.setColor(BORDER_HAIRLINE);
                    g2.fill(new RoundRectangle2D.Float(0, y, getWidth(), 4, 4, 4));
                    g2.setColor(scColor);
                    float fw = (getWidth() * Math.max(4, score)) / 100f;
                    g2.fill(new RoundRectangle2D.Float(0, y, fw, 4, 4, 4));
                    g2.dispose();
                }
            };
            bar.setOpaque(false);
            bar.setPreferredSize(new Dimension(70, 16));

            JPanel right = new JPanel(new BorderLayout(8, 0));
            right.setOpaque(false);
            right.add(bar, BorderLayout.CENTER);
            right.add(scoreLabel, BorderLayout.EAST);

            add(left, BorderLayout.WEST);
            add(right, BorderLayout.EAST);

            addMouseListener(new MouseAdapter() {
                @Override
                public void mouseEntered(MouseEvent e) {
                    hovered = true;
                    repaint();
                }

                @Override
                public void mouseExited(MouseEvent e) {
                    hovered = false;
                    repaint();
                }

                @Override
                public void mouseClicked(MouseEvent e) {
                    onClick.run();
                }
            });
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setColor(hovered ? TABLE_SELECTED : BG_RAISED);
            g2.fill(new RoundRectangle2D.Float(0, 0, getWidth(), getHeight(), 8, 8));
            g2.setColor(hovered ? new Color(0xBF, 0xDB, 0xFE) : BORDER_HAIRLINE);
            g2.draw(new RoundRectangle2D.Float(0.5f, 0.5f, getWidth() - 1f, getHeight() - 1f, 8, 8));
            g2.dispose();
            super.paintComponent(g);
        }
    }

    private static class HourlyActivityChartPanel extends JPanel {
        private static final long serialVersionUID = 1L;
        private static final int PAD_L = 32;
        private static final int PAD_R = 12;
        private static final int PAD_T = 10;
        private static final int PAD_B = 26;

        private int[] counts = new int[24];
        private int[] maxRisk = new int[24];
        private int hoveredHour = -1;

        HourlyActivityChartPanel() {
            setOpaque(false);
            setPreferredSize(new Dimension(0, 260));
            ToolTipManager.sharedInstance().registerComponent(this);

            addMouseMotionListener(new MouseAdapter() {
                @Override
                public void mouseMoved(MouseEvent e) {
                    int cw = getWidth() - PAD_L - PAD_R;
                    int ch = getHeight() - PAD_T - PAD_B;
                    int next = -1;
                    if (cw > 40 && ch > 40 && e.getX() >= PAD_L && e.getX() < PAD_L + cw
                            && e.getY() >= PAD_T && e.getY() <= PAD_T + ch) {
                        next = Math.min(23, Math.max(0, (int) ((e.getX() - PAD_L) / (cw / 24f))));
                    }
                    if (next != hoveredHour) {
                        hoveredHour = next;
                        if (hoveredHour >= 0) {
                            int c = counts[hoveredHour];
                            String txt = (c == 0)
                                    ? String.format(Locale.US, "%02dh · aucune activité", hoveredHour)
                                    : String.format(Locale.US, "%02dh · %d activité(s) · risque max %d/100",
                                    hoveredHour, c, maxRisk[hoveredHour]);
                            setToolTipText(txt);
                        } else {
                            setToolTipText(null);
                        }
                        repaint();
                    }
                }
            });

            addMouseListener(new MouseAdapter() {
                @Override
                public void mouseExited(MouseEvent e) {
                    if (hoveredHour != -1) {
                        hoveredHour = -1;
                        setToolTipText(null);
                        repaint();
                    }
                }
            });
        }

        void setData(int[] counts, int[] maxRisk) {
            this.counts = counts;
            this.maxRisk = maxRisk;
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

            int cw = getWidth() - PAD_L - PAD_R;
            int ch = getHeight() - PAD_T - PAD_B;
            if (cw <= 40 || ch <= 40) {
                g2.dispose();
                return;
            }

            float slotW = cw / 24f;

            // Off-hours background tint (00h–05h, 22h–23h)
            g2.setColor(BG_NIGHT_ZONE);
            g2.fill(new Rectangle2D.Float(PAD_L, PAD_T, slotW * 6, ch));
            g2.fill(new Rectangle2D.Float(PAD_L + slotW * 22, PAD_T, slotW * 2, ch));

            // Hover column highlight
            if (hoveredHour >= 0) {
                g2.setColor(HOVER_COLUMN);
                g2.fill(new Rectangle2D.Float(PAD_L + hoveredHour * slotW, PAD_T, slotW, ch));
            }

            int maxVal = 1;
            for (int c : counts) {
                if (c > maxVal) {
                    maxVal = c;
                }
            }

            // Hairline horizontal grid
            g2.setFont(new Font("Consolas", Font.PLAIN, 10));
            for (int i = 0; i <= 3; i++) {
                float y = PAD_T + (ch * i / 3f);
                g2.setColor(BORDER_HAIRLINE);
                g2.draw(new Line2D.Float(PAD_L, y, PAD_L + cw, y));
                int tickVal = Math.round(maxVal * (3 - i) / 3f);
                g2.setColor(TEXT_MUTED);
                g2.drawString(String.valueOf(tickVal), 4, y + 4);
            }

            // Bars
            for (int h = 0; h < 24; h++) {
                float x = PAD_L + h * slotW + slotW * 0.2f;
                float bw = Math.max(4f, slotW * 0.6f);
                if (counts[h] > 0) {
                    float bh = (counts[h] / (float) maxVal) * (ch - 6);
                    float y = PAD_T + ch - bh;
                    Color c = maxRisk[h] >= 70 ? COLOR_CRITICAL : (maxRisk[h] >= 40 ? ACCENT_AMBER : BAR_NEUTRAL);
                    g2.setColor(c);
                    g2.fill(new RoundRectangle2D.Float(x, y, bw, bh, 4, 4));
                }
                if (h % 3 == 0 || h == 23) {
                    g2.setColor(h == hoveredHour ? TEXT_PRIMARY : TEXT_MUTED);
                    String lbl = String.format(Locale.US, "%02d", h);
                    g2.drawString(lbl, PAD_L + h * slotW + 2, PAD_T + ch + 16);
                }
            }

            g2.dispose();
        }
    }

    private static class RiskGaugePanel extends JPanel {
        private static final long serialVersionUID = 1L;
        private int targetScore = 0;
        private double startScore = 0.0;
        private double displayScore = 0.0;
        private long animStartMs = 0L;
        private transient Timer animTimer;

        RiskGaugePanel() {
            setOpaque(false);
            setPreferredSize(new Dimension(240, 150));
        }

        void setScore(int score) {
            int clamped = Math.max(0, Math.min(100, score));
            if (clamped == targetScore && animTimer == null) {
                return;
            }
            if (!isShowing()) {
                targetScore = clamped;
                displayScore = clamped;
                repaint();
                return;
            }
            startScore = displayScore;
            targetScore = clamped;
            animStartMs = System.currentTimeMillis();
            if (animTimer != null) {
                animTimer.stop();
            }
            animTimer = new Timer(16, e -> {
                float t = Math.min(1f, (System.currentTimeMillis() - animStartMs) / 220f);
                float eased = 1f - (1f - t) * (1f - t) * (1f - t);
                displayScore = startScore + (targetScore - startScore) * eased;
                if (t >= 1f) {
                    displayScore = targetScore;
                    ((Timer) e.getSource()).stop();
                    animTimer = null;
                }
                repaint();
            });
            animTimer.start();
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

            int size = Math.min(getWidth() - 40, (getHeight() - 24) * 2);
            if (size < 80) {
                g2.dispose();
                return;
            }
            float x = (getWidth() - size) / 2f;
            float y = (getHeight() - size / 2f) / 2f + 4;
            float stroke = 14f;

            g2.setStroke(new BasicStroke(stroke, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g2.setColor(BORDER_HAIRLINE);
            g2.draw(new Arc2D.Float(x, y, size, size, 180, -180, Arc2D.OPEN));

            int shown = (int) Math.round(displayScore);
            Color activeColor = riskColor(shown);
            g2.setColor(activeColor);
            float extent = (float) (-180.0 * (displayScore / 100.0));
            g2.draw(new Arc2D.Float(x, y, size, size, 180, extent, Arc2D.OPEN));

            // Center score
            String num = String.valueOf(shown);
            g2.setFont(new Font("Consolas", Font.BOLD, 34));
            FontMetrics fm = g2.getFontMetrics();
            g2.setColor(TEXT_PRIMARY);
            g2.drawString(num, (getWidth() - fm.stringWidth(num)) / 2f, y + size / 2f - 10);

            String lbl = riskLabel(shown) + " · /100";
            g2.setFont(new Font("Segoe UI", Font.PLAIN, 12));
            FontMetrics fm2 = g2.getFontMetrics();
            g2.setColor(activeColor);
            g2.drawString(lbl, (getWidth() - fm2.stringWidth(lbl)) / 2f, y + size / 2f + 12);

            g2.dispose();
        }
    }

    private static class BaselineScatterPanel extends JPanel {
        private static final long serialVersionUID = 1L;
        private static final int PAD_L = 52;
        private static final int PAD_R = 16;
        private static final int PAD_T = 16;
        private static final int PAD_B = 28;

        private transient List<UserActivity> data = List.of();
        private double meanVol = 0.0;
        private transient Map<UserActivity, Integer> scores = Map.of();
        private transient UserActivity hoveredActivity;

        BaselineScatterPanel() {
            setOpaque(false);
            ToolTipManager.sharedInstance().registerComponent(this);

            addMouseMotionListener(new MouseAdapter() {
                @Override
                public void mouseMoved(MouseEvent e) {
                    UserActivity nearest = findNearest(e.getX(), e.getY());
                    if (nearest != hoveredActivity) {
                        hoveredActivity = nearest;
                        if (hoveredActivity != null) {
                            int s = scores.getOrDefault(hoveredActivity, 0);
                            setToolTipText(String.format(Locale.US,
                                    "%s · %s · %.1f Mo · %s · risque %d/100",
                                    hoveredActivity.getEmployeeId(),
                                    hoveredActivity.getActionType(),
                                    hoveredActivity.getDataVolumeMb(),
                                    hoveredActivity.getTimestamp().format(SHORT_TS),
                                    s));
                        } else {
                            setToolTipText(null);
                        }
                        repaint();
                    }
                }
            });

            addMouseListener(new MouseAdapter() {
                @Override
                public void mouseExited(MouseEvent e) {
                    if (hoveredActivity != null) {
                        hoveredActivity = null;
                        setToolTipText(null);
                        repaint();
                    }
                }
            });
        }

        private double computeMaxVol() {
            double maxVol = Math.max(50.0, meanVol * 1.4);
            for (UserActivity a : data) {
                if (a.getDataVolumeMb() > maxVol) {
                    maxVol = a.getDataVolumeMb() * 1.1;
                }
            }
            return maxVol;
        }

        private UserActivity findNearest(int mx, int my) {
            int cw = getWidth() - PAD_L - PAD_R;
            int ch = getHeight() - PAD_T - PAD_B;
            if (cw <= 60 || ch <= 60 || data.isEmpty()) {
                return null;
            }
            double maxVol = computeMaxVol();
            UserActivity best = null;
            double bestDistSq = 12.0 * 12.0;
            for (UserActivity act : data) {
                float px = PAD_L + cw * (act.getTimestamp().getHour() / 23f);
                float py = PAD_T + ch - (float) ((act.getDataVolumeMb() / maxVol) * ch);
                double dx = mx - px;
                double dy = my - py;
                double dSq = dx * dx + dy * dy;
                if (dSq <= bestDistSq) {
                    bestDistSq = dSq;
                    best = act;
                }
            }
            return best;
        }

        void setData(List<UserActivity> data, double meanVol, Map<UserActivity, Integer> scores) {
            this.data = data;
            this.meanVol = meanVol;
            this.scores = scores;
            this.hoveredActivity = null;
            setToolTipText(null);
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

            int cw = getWidth() - PAD_L - PAD_R;
            int ch = getHeight() - PAD_T - PAD_B;
            if (cw <= 60 || ch <= 60) {
                g2.dispose();
                return;
            }

            // Off-hours zones
            g2.setColor(BG_NIGHT_ZONE);
            g2.fill(new Rectangle2D.Float(PAD_L, PAD_T, cw * (6f / 24f), ch));
            g2.fill(new Rectangle2D.Float(PAD_L + cw * (22f / 24f), PAD_T, cw * (2f / 24f), ch));

            double maxVol = computeMaxVol();

            g2.setFont(new Font("Consolas", Font.PLAIN, 10));
            for (int i = 0; i <= 4; i++) {
                float y = PAD_T + ch * i / 4f;
                g2.setColor(BORDER_HAIRLINE);
                g2.draw(new Line2D.Float(PAD_L, y, PAD_L + cw, y));
                double tick = maxVol * (4 - i) / 4.0;
                g2.setColor(TEXT_MUTED);
                g2.drawString(String.format(Locale.US, "%.0f", tick), 6, y + 4);
            }

            for (int h = 0; h <= 23; h += 3) {
                float x = PAD_L + cw * (h / 23f);
                g2.setColor(TEXT_MUTED);
                g2.drawString(String.format(Locale.US, "%02dh", h), x - 8, PAD_T + ch + 18);
            }

            // Mean line (dashed)
            if (meanVol > 0) {
                float my = PAD_T + ch - (float) ((meanVol / maxVol) * ch);
                g2.setColor(TEXT_MUTED);
                g2.setStroke(new BasicStroke(1f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 10f, new float[]{4f, 4f}, 0f));
                g2.draw(new Line2D.Float(PAD_L, my, PAD_L + cw, my));
                g2.setStroke(new BasicStroke(1f));
            }

            // Points
            for (UserActivity act : data) {
                float px = PAD_L + cw * (act.getTimestamp().getHour() / 23f);
                float py = PAD_T + ch - (float) ((act.getDataVolumeMb() / maxVol) * ch);
                int score = scores.getOrDefault(act, 0);
                Color ptColor = score >= 70 ? COLOR_CRITICAL : (score >= 40 ? ACCENT_AMBER : ACCENT_PRIMARY);
                if (act == hoveredActivity) {
                    g2.setColor(new Color(ptColor.getRed(), ptColor.getGreen(), ptColor.getBlue(), 60));
                    g2.fill(new Ellipse2D.Float(px - 10, py - 10, 20, 20));
                }
                g2.setColor(ptColor);
                g2.fill(new Ellipse2D.Float(px - 5, py - 5, 10, 10));
                g2.setColor(BG_CARD);
                g2.draw(new Ellipse2D.Float(px - 5, py - 5, 10, 10));
            }

            if (data.isEmpty()) {
                g2.setColor(TEXT_MUTED);
                g2.setFont(FONT_UI);
                g2.drawString("Aucune donnée à afficher", PAD_L + 16, PAD_T + ch / 2);
            }

            g2.dispose();
        }
    }

    private record BarEntry(String label, double value, String displayValue) {}

    private static class HorizontalBarChartPanel extends JPanel {
        private static final long serialVersionUID = 1L;
        private transient List<BarEntry> entries = List.of();
        private final boolean highlightFirst;

        HorizontalBarChartPanel(boolean highlightFirst) {
            this.highlightFirst = highlightFirst;
            setOpaque(false);
        }

        void setEntries(List<BarEntry> entries) {
            this.entries = entries;
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

            if (entries.isEmpty()) {
                g2.setColor(TEXT_MUTED);
                g2.setFont(FONT_UI);
                g2.drawString("Aucune donnée disponible", 12, 28);
                g2.dispose();
                return;
            }

            double max = entries.stream().mapToDouble(BarEntry::value).max().orElse(1.0);
            if (max <= 0) {
                max = 1.0;
            }

            int maxRows = Math.min(entries.size(), 7);
            int rowH = Math.max(26, Math.min(36, getHeight() / Math.max(1, maxRows)));
            int labelW = 132;
            int valueW = 88;
            int barMaxW = Math.max(60, getWidth() - labelW - valueW - 20);

            for (int i = 0; i < maxRows; i++) {
                BarEntry e = entries.get(i);
                int y = i * rowH + 6;
                g2.setFont(FONT_MONO);
                g2.setColor(TEXT_SECONDARY);
                g2.drawString(e.label(), 4, y + 14);

                int bx = labelW;
                int by = y + 5;
                g2.setColor(BORDER_HAIRLINE);
                g2.fill(new RoundRectangle2D.Float(bx, by, barMaxW, 10, 6, 6));

                float bw = Math.max(6f, (float) ((e.value() / max) * barMaxW));
                g2.setColor((highlightFirst && i == 0) ? ACCENT_PRIMARY : BAR_NEUTRAL);
                g2.fill(new RoundRectangle2D.Float(bx, by, bw, 10, 6, 6));

                FontMetrics fm = g2.getFontMetrics();
                g2.setColor(TEXT_PRIMARY);
                g2.drawString(e.displayValue(), getWidth() - fm.stringWidth(e.displayValue()) - 4, y + 14);
            }

            g2.dispose();
        }
    }

    private static class DarkTableRenderer extends DefaultTableCellRenderer {
        private static final long serialVersionUID = 1L;

        @Override
        public Component getTableCellRendererComponent(
                JTable table, Object value, boolean isSelected, boolean hasFocus, int row, int column) {
            JLabel c = (JLabel) super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, column);
            c.setBorder(new EmptyBorder(0, 12, 0, 12));

            Object scoreObj = table.getValueAt(row, 5);
            int score = 0;
            if (scoreObj != null) {
                try {
                    score = Integer.parseInt(scoreObj.toString().split("/")[0].trim());
                } catch (NumberFormatException ignored) {
                    score = 0;
                }
            }

            c.setBackground(isSelected ? TABLE_SELECTED : (row % 2 == 1 ? TABLE_ZEBRA : BG_CARD));
            if (column == 2 || column == 3 || column == 5) {
                c.setFont(FONT_MONO);
            } else {
                c.setFont(FONT_UI);
            }

            if (column == 5) {
                c.setForeground(riskColor(score));
                c.setHorizontalAlignment(SwingConstants.RIGHT);
            } else if (column == 2) {
                c.setForeground(TEXT_PRIMARY);
                c.setHorizontalAlignment(SwingConstants.RIGHT);
            } else if (column == 4) {
                String txt = String.valueOf(value);
                c.setForeground(txt.contains("Sensible") || txt.contains("Nuit") ? ACCENT_AMBER : TEXT_MUTED);
                c.setHorizontalAlignment(SwingConstants.LEFT);
            } else if (column == 3) {
                c.setForeground(TEXT_MUTED);
                c.setHorizontalAlignment(SwingConstants.LEFT);
            } else {
                c.setForeground(TEXT_PRIMARY);
                c.setHorizontalAlignment(SwingConstants.LEFT);
            }
            return c;
        }
    }

    private static class DarkComboBoxUI extends BasicComboBoxUI {
        @Override
        protected JButton createArrowButton() {
            JButton btn = new JButton() {
                private static final long serialVersionUID = 1L;

                @Override
                protected void paintComponent(Graphics g) {
                    Graphics2D g2 = (Graphics2D) g.create();
                    g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                    g2.setColor(BG_RAISED);
                    g2.fillRect(0, 0, getWidth(), getHeight());
                    int cx = getWidth() / 2;
                    int cy = getHeight() / 2;
                    g2.setColor(TEXT_MUTED);
                    g2.setStroke(new BasicStroke(1.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                    g2.drawLine(cx - 4, cy - 2, cx, cy + 2);
                    g2.drawLine(cx, cy + 2, cx + 4, cy - 2);
                    g2.dispose();
                }
            };
            btn.setBorder(BorderFactory.createEmptyBorder());
            btn.setContentAreaFilled(false);
            btn.setFocusPainted(false);
            return btn;
        }
    }

    private static class DarkScrollBarUI extends BasicScrollBarUI {
        @Override
        protected void configureScrollBarColors() {
            thumbColor = BORDER_STRONG;
            trackColor = BG_CARD;
        }

        @Override
        protected JButton createDecreaseButton(int orientation) {
            return zeroButton();
        }

        @Override
        protected JButton createIncreaseButton(int orientation) {
            return zeroButton();
        }

        private JButton zeroButton() {
            JButton b = new JButton();
            b.setPreferredSize(new Dimension(0, 0));
            return b;
        }

        @Override
        protected void paintThumb(Graphics g, JComponent c, Rectangle thumbBounds) {
            if (thumbBounds.isEmpty()) {
                return;
            }
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setColor(BORDER_STRONG);
            g2.fill(new RoundRectangle2D.Float(thumbBounds.x + 1, thumbBounds.y + 1, thumbBounds.width - 2, thumbBounds.height - 2, 6, 6));
            g2.dispose();
        }
    }

    private static class ToastPanel extends JPanel {
        private static final long serialVersionUID = 1L;
        private final Color accent;
        private float alpha = 0f;

        ToastPanel(String message, Color accent) {
            this.accent = accent;
            setOpaque(false);
            setLayout(new BorderLayout());
            setBorder(new EmptyBorder(10, 18, 10, 16));
            JLabel label = new JLabel(message);
            label.setFont(FONT_UI_MEDIUM);
            label.setForeground(SIDEBAR_TEXT);
            add(label, BorderLayout.CENTER);
        }

        void setAlpha(float alpha) {
            this.alpha = Math.max(0f, Math.min(1f, alpha));
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, alpha));
            RoundRectangle2D shape = new RoundRectangle2D.Float(0, 0, getWidth() - 1f, getHeight() - 1f, 10, 10);
            g2.setColor(BG_SIDEBAR);
            g2.fill(shape);
            Shape oldClip = g2.getClip();
            g2.setClip(shape);
            g2.setColor(accent);
            g2.fill(new Rectangle2D.Float(0, 0, 4, getHeight()));
            g2.setClip(oldClip);
            g2.setColor(SIDEBAR_BORDER);
            g2.draw(shape);
            g2.dispose();
            super.paintComponent(g);
        }

        @Override
        protected void paintChildren(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, alpha));
            super.paintChildren(g2);
            g2.dispose();
        }
    }

    private static class HintTextField extends JTextField {
        private static final long serialVersionUID = 1L;
        private final String hint;

        HintTextField(String hint) {
            this.hint = hint;
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

            // Search magnifier icon on the left
            int cy = getHeight() / 2;
            g2.setColor(TEXT_MUTED);
            g2.setStroke(new BasicStroke(1.4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g2.draw(new Ellipse2D.Float(10, cy - 5, 9, 9));
            g2.drawLine(18, cy + 3, 21, cy + 6);

            if (getText().isEmpty() && !isFocusOwner()) {
                Insets in = getInsets();
                g2.setFont(getFont());
                FontMetrics fm = g2.getFontMetrics();
                g2.setColor(TEXT_MUTED);
                g2.drawString(hint, in.left, (getHeight() + fm.getAscent() - fm.getDescent()) / 2);
            }
            g2.dispose();
        }
    }

    private static class RunnableAction extends AbstractAction {
        private static final long serialVersionUID = 1L;
        private final transient Runnable task;

        RunnableAction(Runnable task) {
            this.task = task;
        }

        @Override
        public void actionPerformed(ActionEvent e) {
            task.run();
        }
    }

    private static class SimpleDocumentListener implements DocumentListener {
        private final Runnable callback;

        private SimpleDocumentListener(Runnable callback) {
            this.callback = callback;
        }

        @Override
        public void insertUpdate(DocumentEvent e) {
            callback.run();
        }

        @Override
        public void removeUpdate(DocumentEvent e) {
            callback.run();
        }

        @Override
        public void changedUpdate(DocumentEvent e) {
            callback.run();
        }
    }

    public static void launch() {
        SwingUtilities.invokeLater(() -> new DesktopApp().setVisible(true));
    }

    public static void main(String[] args) {
        launch();
    }
}
