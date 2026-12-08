package com.insider.ui;

import com.insider.analytics.BaselineProfile;
import com.insider.analytics.DeviationAnalyzer;
import com.insider.db.DatabaseManager;
import com.insider.logging.AlertLogger;
import com.insider.model.UserActivity;

import javax.swing.*;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class DesktopApp extends JFrame {

    private static final long serialVersionUID = 1L;

    private final DatabaseManager dbManager = new DatabaseManager();
    private final List<UserActivity> activities = new ArrayList<>();
    private final DeviationAnalyzer analyzer = new DeviationAnalyzer();
    private final AlertLogger logger = new AlertLogger();

    private final DefaultTableModel tableModel;
    private final JTable activityTable;
    private final JTextArea baselineArea;
    private final JTextArea alertArea;

    private final JTextField empIdField;
    private final JComboBox<String> actionCombo;
    private final JTextField volumeField;
    private final JSpinner hourSpinner;

    private final JProgressBar riskProgressBar;
    private final JLabel riskBadgeLabel;

    public DesktopApp() {
        super("Insider Threat Detector — SOC Desktop Console (SQLite: Atlas Logistics)");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(1040, 720);
        setLocationRelativeTo(null);

        activities.addAll(dbManager.loadAllActivities());

        String[] columns = {"Employee ID", "Action Type", "Volume (MB)", "Timestamp", "Risk Score"};
        tableModel = new DefaultTableModel(columns, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };

        activityTable = new JTable(tableModel);
        activityTable.setRowHeight(24);
        activityTable.setDefaultRenderer(Object.class, new RiskRowRenderer());

        baselineArea = new JTextArea(4, 60);
        baselineArea.setEditable(false);
        baselineArea.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 12));

        alertArea = new JTextArea(8, 60);
        alertArea.setEditable(false);
        alertArea.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 12));

        empIdField = new JTextField("EMP101", 10);
        actionCombo = new JComboBox<>(new String[]{
            "LOGIN", "FILE_COPY", "SENSITIVE_ACCESS", "USB_EXPORT"
        });
        volumeField = new JTextField("15.0", 8);
        hourSpinner = new JSpinner(new SpinnerNumberModel(10, 0, 23, 1));

        riskProgressBar = new JProgressBar(0, 100);
        riskProgressBar.setStringPainted(true);
        riskProgressBar.setPreferredSize(new Dimension(260, 22));

        riskBadgeLabel = new JLabel(" LOW RISK (0/100) ");
        riskBadgeLabel.setOpaque(true);
        riskBadgeLabel.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 12));
        riskBadgeLabel.setBorder(BorderFactory.createEmptyBorder(4, 10, 4, 10));
        updateRiskIndicator(0);

        setLayout(new BorderLayout(10, 10));
        ((JPanel) getContentPane()).setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        add(buildTopFormPanel(), BorderLayout.NORTH);
        add(buildCenterSplitPanel(), BorderLayout.CENTER);
        add(buildBottomAlertsPanel(), BorderLayout.SOUTH);

        refreshActivityTable();
        recalculateBaselineForCurrentEmp();
    }

    private JPanel buildTopFormPanel() {
        JPanel container = new JPanel(new GridLayout(3, 1, 6, 6));
        container.setBorder(BorderFactory.createTitledBorder("Activity & Threat Risk Controls"));

        JPanel fieldsRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 4));
        fieldsRow.add(new JLabel("Employee:"));
        fieldsRow.add(empIdField);

        fieldsRow.add(new JLabel("Action:"));
        fieldsRow.add(actionCombo);

        fieldsRow.add(new JLabel("Volume (MB):"));
        fieldsRow.add(volumeField);

        fieldsRow.add(new JLabel("Hour (0-23):"));
        fieldsRow.add(hourSpinner);

        JPanel buttonsRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 4));
        JButton addBtn = new JButton("Add Activity (Save DB)");
        addBtn.addActionListener(e -> onAddActivity());

        JButton baselineBtn = new JButton("Compute Baseline");
        baselineBtn.addActionListener(e -> recalculateBaselineForCurrentEmp());

        JButton analyzeBtn = new JButton("Analyze Activity");
        analyzeBtn.addActionListener(e -> onAnalyzeActivity());

        JButton reloadBtn = new JButton("Reload DB");
        reloadBtn.addActionListener(e -> onReloadDb());

        buttonsRow.add(addBtn);
        buttonsRow.add(baselineBtn);
        buttonsRow.add(analyzeBtn);
        buttonsRow.add(reloadBtn);

        JPanel riskRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 4));
        riskRow.add(new JLabel("Candidate Threat Score:"));
        riskRow.add(riskProgressBar);
        riskRow.add(riskBadgeLabel);

        container.add(fieldsRow);
        container.add(buttonsRow);
        container.add(riskRow);

        return container;
    }

    private JSplitPane buildCenterSplitPanel() {
        JPanel tablePanel = new JPanel(new BorderLayout());
        tablePanel.setBorder(BorderFactory.createTitledBorder("Recorded Activities (SQLite — Color-Coded by Risk)"));
        tablePanel.add(new JScrollPane(activityTable), BorderLayout.CENTER);

        JPanel statsPanel = new JPanel(new BorderLayout());
        statsPanel.setBorder(BorderFactory.createTitledBorder("Baseline Profile (Mean / Variance / StdDev)"));
        statsPanel.add(new JScrollPane(baselineArea), BorderLayout.CENTER);

        JSplitPane split = new JSplitPane(JSplitPane.VERTICAL_SPLIT, tablePanel, statsPanel);
        split.setResizeWeight(0.65);
        return split;
    }

    private JPanel buildBottomAlertsPanel() {
        JPanel panel = new JPanel(new BorderLayout());
        panel.setBorder(BorderFactory.createTitledBorder("Alerts Output"));
        panel.add(new JScrollPane(alertArea), BorderLayout.CENTER);

        JButton clearBtn = new JButton("Clear Alerts");
        clearBtn.addActionListener(e -> alertArea.setText(""));

        JPanel btnBar = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        btnBar.add(clearBtn);
        panel.add(btnBar, BorderLayout.SOUTH);

        return panel;
    }

    private UserActivity readFormActivity() {
        String empId = empIdField.getText().trim();
        if (empId.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Please enter an Employee ID.", "Validation", JOptionPane.WARNING_MESSAGE);
            return null;
        }
        double volume;
        try {
            volume = Double.parseDouble(volumeField.getText().trim());
            if (volume < 0) {
                throw new NumberFormatException();
            }
        } catch (NumberFormatException ex) {
            JOptionPane.showMessageDialog(this, "Volume must be a non-negative number.", "Validation", JOptionPane.WARNING_MESSAGE);
            return null;
        }
        int hour = (Integer) hourSpinner.getValue();
        String action = (String) actionCombo.getSelectedItem();
        LocalDateTime ts = LocalDateTime.now().withHour(hour).withMinute(15).withSecond(0).withNano(0);
        return new UserActivity(empId, action, volume, ts);
    }

    private void onAddActivity() {
        UserActivity act = readFormActivity();
        if (act == null) {
            return;
        }
        dbManager.insertActivity(act);
        activities.clear();
        activities.addAll(dbManager.loadAllActivities());
        refreshActivityTable();
        BaselineProfile profile = recalculateBaselineForCurrentEmp();
        updateRiskIndicator(computeRiskScore(act, profile));
    }

    private void onReloadDb() {
        activities.clear();
        activities.addAll(dbManager.loadAllActivities());
        refreshActivityTable();
        recalculateBaselineForCurrentEmp();
    }

    private BaselineProfile recalculateBaselineForCurrentEmp() {
        String empId = empIdField.getText().trim();
        if (empId.isEmpty()) {
            empId = "EMP101";
        }
        BaselineProfile profile = new BaselineProfile(empId);
        profile.calculateBaseline(activities);
        baselineArea.setText(profile.toString());
        return profile;
    }

    private void onAnalyzeActivity() {
        UserActivity candidate = readFormActivity();
        if (candidate == null) {
            return;
        }
        BaselineProfile profile = recalculateBaselineForCurrentEmp();
        int riskScore = computeRiskScore(candidate, profile);
        updateRiskIndicator(riskScore);

        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        PrintStream capture = new PrintStream(baos, true, StandardCharsets.UTF_8);
        PrintStream originalOut = System.out;
        boolean triggered;
        try {
            System.setOut(capture);
            triggered = analyzer.analyze(candidate, profile, logger);
        } finally {
            System.setOut(originalOut);
        }

        String loggedOutput = baos.toString(StandardCharsets.UTF_8).trim();
        if (!loggedOutput.isEmpty()) {
            System.out.println(loggedOutput);
            alertArea.append("[RISK " + riskScore + "/100] " + loggedOutput + System.lineSeparator());
        } else if (!triggered && riskScore >= 70) {
            alertArea.append("[HIGH RISK " + riskScore + "/100] Suspicious pattern for " + candidate.getEmployeeId()
                    + " (" + candidate.getActionType() + ", " + candidate.getDataVolumeMb() + " MB at "
                    + candidate.getTimestamp().getHour() + "h)" + System.lineSeparator());
        } else if (!triggered) {
            alertArea.append("[NORMAL | RISK " + riskScore + "/100] No anomaly detected for " + candidate.getEmployeeId()
                    + " (" + candidate.getActionType() + ", " + candidate.getDataVolumeMb() + " MB at "
                    + candidate.getTimestamp().getHour() + "h)" + System.lineSeparator());
        }
    }

    private void refreshActivityTable() {
        tableModel.setRowCount(0);
        Map<String, BaselineProfile> profileCache = new HashMap<>();

        for (UserActivity act : activities) {
            BaselineProfile empProfile = profileCache.computeIfAbsent(act.getEmployeeId(), id -> {
                BaselineProfile p = new BaselineProfile(id);
                p.calculateBaseline(activities);
                return p;
            });
            int score = computeRiskScore(act, empProfile);
            tableModel.addRow(new Object[]{
                act.getEmployeeId(),
                act.getActionType(),
                act.getDataVolumeMb(),
                act.getTimestamp(),
                score + " / 100"
            });
        }
    }

    private int computeRiskScore(UserActivity act, BaselineProfile profile) {
        double score = 0.0;

        // 1. Action sensitivity weight (0 - 35 pts)
        switch (act.getActionType()) {
            case "USB_EXPORT":
                score += 35;
                break;
            case "SENSITIVE_ACCESS":
                score += 25;
                break;
            case "FILE_COPY":
                score += 10;
                break;
            default:
                score += 2;
                break;
        }

        // 2. Volume Z-score contribution (0 - 40 pts)
        String summary = profile.toString();
        double volMean = extractMetric(summary, "volMean");
        double volStd = extractMetric(summary, "volStd");
        if (volStd > 0.01) {
            double zVol = Math.max(0.0, (act.getDataVolumeMb() - volMean) / volStd);
            score += Math.min(40.0, zVol * 15.0);
        } else if (act.getDataVolumeMb() > 100.0) {
            score += 25.0;
        }

        // 3. Hour deviation + off-hours penalty (0 - 25 pts)
        int hour = act.getTimestamp().getHour();
        double hourMean = extractMetric(summary, "hourMean");
        double hourStd = extractMetric(summary, "hourStd");
        if (hourStd > 0.01) {
            double zHour = Math.abs(hour - hourMean) / hourStd;
            score += Math.min(15.0, zHour * 6.0);
        }
        if (hour < 6 || hour >= 22) {
            score += 15.0;
        }

        return (int) Math.min(100, Math.round(score));
    }

    private double extractMetric(String text, String key) {
        Matcher m = Pattern.compile(key + "=([-0-9.]+)").matcher(text);
        if (m.find()) {
            try {
                return Double.parseDouble(m.group(1));
            } catch (NumberFormatException ignored) {
                return 0.0;
            }
        }
        return 0.0;
    }

    private void updateRiskIndicator(int score) {
        riskProgressBar.setValue(score);
        riskProgressBar.setString(score + " / 100");

        if (score >= 70) {
            riskProgressBar.setForeground(new Color(200, 40, 40));
            riskBadgeLabel.setBackground(new Color(200, 40, 40));
            riskBadgeLabel.setForeground(Color.WHITE);
            riskBadgeLabel.setText(" CRITICAL RISK (" + score + "/100) ");
        } else if (score >= 40) {
            riskProgressBar.setForeground(new Color(220, 130, 20));
            riskBadgeLabel.setBackground(new Color(255, 224, 150));
            riskBadgeLabel.setForeground(new Color(110, 60, 0));
            riskBadgeLabel.setText(" MEDIUM RISK (" + score + "/100) ");
        } else {
            riskProgressBar.setForeground(new Color(40, 155, 80));
            riskBadgeLabel.setBackground(new Color(210, 245, 220));
            riskBadgeLabel.setForeground(new Color(20, 95, 45));
            riskBadgeLabel.setText(" LOW RISK (" + score + "/100) ");
        }
    }

    private static class RiskRowRenderer extends DefaultTableCellRenderer {
        private static final long serialVersionUID = 1L;

        @Override
        public Component getTableCellRendererComponent(
                JTable table, Object value, boolean isSelected, boolean hasFocus, int row, int column) {
            Component c = super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, column);

            if (!isSelected) {
                Object scoreObj = table.getValueAt(row, 4);
                int score = 0;
                if (scoreObj != null) {
                    String raw = scoreObj.toString().split("/")[0].trim();
                    try {
                        score = Integer.parseInt(raw);
                    } catch (NumberFormatException ignored) {
                        score = 0;
                    }
                }

                if (score >= 70) {
                    c.setBackground(new Color(255, 215, 215));
                    c.setForeground(new Color(130, 0, 0));
                } else if (score >= 40) {
                    c.setBackground(new Color(255, 243, 205));
                    c.setForeground(new Color(110, 75, 0));
                } else {
                    c.setBackground(new Color(235, 250, 238));
                    c.setForeground(new Color(20, 70, 35));
                }
            }

            if (column == 4 || column == 2) {
                setHorizontalAlignment(SwingConstants.CENTER);
            } else {
                setHorizontalAlignment(SwingConstants.LEFT);
            }

            return c;
        }
    }

    public static void launch() {
        SwingUtilities.invokeLater(() -> new DesktopApp().setVisible(true));
    }

    public static void main(String[] args) {
        launch();
    }
}