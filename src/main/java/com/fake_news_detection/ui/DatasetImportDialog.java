package com.fake_news_detection.ui;

import com.fake_news_detection.model.ParsedTable;
import com.fake_news_detection.service.DatasetService.FileImportSpec;

import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Allows the user to map text and class columns (or assign a fixed label per file)
 * when loading CSV, TSV, JSON, XLSX, TXT, or multi-file datasets.
 */
public class DatasetImportDialog extends JDialog {

    private static final String FIXED_LABEL_OPTION = "[Use fixed label for this file]";

    private static final class FileRowControls {
        final ParsedTable table;
        final JComboBox<String> textColumnCombo;
        final JComboBox<String> labelColumnCombo;
        final JTextField fixedLabelField;

        FileRowControls(ParsedTable table) {
            this.table = table;
            this.textColumnCombo = new JComboBox<>(table.headers().toArray(new String[0]));
            if (table.suggestedTextColumn() >= 0 && table.suggestedTextColumn() < table.headers().size()) {
                this.textColumnCombo.setSelectedIndex(table.suggestedTextColumn());
            }

            List<String> labelOptions = new ArrayList<>();
            labelOptions.add(FIXED_LABEL_OPTION);
            labelOptions.addAll(table.headers());
            this.labelColumnCombo = new JComboBox<>(labelOptions.toArray(new String[0]));

            if (table.hasLabelSuggestion()) {
                this.labelColumnCombo.setSelectedIndex(table.suggestedLabelColumn() + 1);
            } else {
                this.labelColumnCombo.setSelectedIndex(0);
            }

            this.fixedLabelField = new JTextField(guessLabelFromFileName(table.sourceFile().getName()), 12);
            this.fixedLabelField.setFont(Theme.FONT_BODY);
            syncFixedFieldState();
            this.labelColumnCombo.addActionListener(e -> syncFixedFieldState());
        }

        private void syncFixedFieldState() {
            boolean useFixed = labelColumnCombo.getSelectedIndex() == 0;
            fixedLabelField.setEnabled(useFixed);
        }

        private static String guessLabelFromFileName(String name) {
            String lower = name.toLowerCase(Locale.ROOT);
            if (lower.contains("fake") || lower.contains("false") || lower.contains("hoax")) {
                return "fake";
            }
            if (lower.contains("real") || lower.contains("true") || lower.contains("verified")) {
                return "real";
            }
            return "";
        }
    }

    private final List<FileRowControls> controls = new ArrayList<>();
    private final JTable previewTable = new JTable();
    private final JLabel previewCaption = new JLabel();
    private boolean confirmed = false;

    public DatasetImportDialog(JFrame owner, List<ParsedTable> tables) {
        super(owner, "Map Dataset Columns", true);
        setSize(820, 560);
        setLocationRelativeTo(owner);
        buildUi(tables);
    }

    private void buildUi(List<ParsedTable> tables) {
        JPanel root = new JPanel(new BorderLayout(0, Theme.SPACE_16));
        root.setBackground(Theme.BG_PAGE);
        root.setBorder(new EmptyBorder(Theme.SPACE_20, Theme.SPACE_20, Theme.SPACE_20, Theme.SPACE_20));
        setContentPane(root);

        JPanel top = new JPanel();
        top.setLayout(new BoxLayout(top, BoxLayout.Y_AXIS));
        top.setOpaque(false);
        JLabel title = new JLabel("Confirm columns and labels");
        title.setFont(Theme.FONT_TITLE);
        title.setForeground(Theme.TEXT_PRIMARY);
        JLabel subtitle = new JLabel(
                "Pick the text field and label column for each uploaded file, or assign one label to an entire file"
        );
        subtitle.setFont(Theme.FONT_SUBTITLE);
        subtitle.setForeground(Theme.TEXT_SECONDARY);
        top.add(title);
        top.add(Box.createVerticalStrut(Theme.SPACE_4));
        top.add(subtitle);
        root.add(top, BorderLayout.NORTH);

        JPanel filesList = new JPanel();
        filesList.setLayout(new BoxLayout(filesList, BoxLayout.Y_AXIS));
        filesList.setOpaque(false);

        for (ParsedTable table : tables) {
            FileRowControls row = new FileRowControls(table);
            controls.add(row);
            filesList.add(buildFileCard(row));
            filesList.add(Box.createVerticalStrut(Theme.SPACE_12));
        }

        JScrollPane filesScroll = new JScrollPane(filesList);
        filesScroll.setBorder(null);
        filesScroll.getViewport().setBackground(Theme.BG_PAGE);
        filesScroll.setPreferredSize(new Dimension(760, 220));

        EditorialComponents.RoundedPanel previewCard = new EditorialComponents.RoundedPanel(
                new BorderLayout(0, Theme.SPACE_8),
                Theme.RADIUS_CARD,
                Theme.BG_CARD,
                Theme.HAIRLINE
        );
        previewCard.setBorder(new EmptyBorder(Theme.SPACE_16, Theme.SPACE_16, Theme.SPACE_16, Theme.SPACE_16));

        previewCaption.setFont(Theme.FONT_META);
        previewCaption.setForeground(Theme.TEXT_SECONDARY);
        previewTable.setFont(Theme.FONT_META);
        previewTable.setRowHeight(24);
        previewTable.setEnabled(false);
        previewTable.getTableHeader().setFont(Theme.FONT_META);

        previewCard.add(EditorialComponents.createSectionHeader("Sample rows", previewCaption), BorderLayout.NORTH);
        JScrollPane tableScroll = new JScrollPane(previewTable);
        tableScroll.setBorder(new javax.swing.border.LineBorder(Theme.HAIRLINE, 1));
        tableScroll.setPreferredSize(new Dimension(760, 140));
        previewCard.add(tableScroll, BorderLayout.CENTER);

        JPanel center = new JPanel(new BorderLayout(0, Theme.SPACE_16));
        center.setOpaque(false);
        center.add(filesScroll, BorderLayout.CENTER);
        center.add(previewCard, BorderLayout.SOUTH);
        root.add(center, BorderLayout.CENTER);

        if (!tables.isEmpty()) {
            showPreview(tables.get(0));
        }

        JPanel footer = new JPanel(new FlowLayout(FlowLayout.RIGHT, Theme.SPACE_8, 0));
        footer.setOpaque(false);
        EditorialComponents.EditorialButton cancelBtn = new EditorialComponents.EditorialButton(
                "Cancel",
                null,
                EditorialComponents.ButtonVariant.SECONDARY
        );
        EditorialComponents.EditorialButton importBtn = new EditorialComponents.EditorialButton(
                "Import Dataset",
                VectorIcons.of(VectorIcons.Kind.UPLOAD, java.awt.Color.WHITE),
                EditorialComponents.ButtonVariant.PRIMARY
        );
        cancelBtn.addActionListener(e -> dispose());
        importBtn.addActionListener(e -> onConfirm());
        footer.add(cancelBtn);
        footer.add(importBtn);
        root.add(footer, BorderLayout.SOUTH);
    }

    private JPanel buildFileCard(FileRowControls row) {
        ParsedTable table = row.table;
        EditorialComponents.RoundedPanel card = new EditorialComponents.RoundedPanel(
                new GridBagLayout(),
                Theme.RADIUS_CARD,
                Theme.BG_CARD,
                Theme.HAIRLINE
        );
        card.setBorder(new EmptyBorder(Theme.SPACE_12, Theme.SPACE_16, Theme.SPACE_12, Theme.SPACE_16));
        card.setMaximumSize(new Dimension(Integer.MAX_VALUE, 108));

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(Theme.SPACE_4, Theme.SPACE_4, Theme.SPACE_4, Theme.SPACE_12);
        gbc.anchor = GridBagConstraints.WEST;

        JLabel nameLabel = new JLabel(table.sourceFile().getName());
        nameLabel.setFont(Theme.FONT_SECTION);
        nameLabel.setForeground(Theme.TEXT_PRIMARY);

        JLabel metaLabel = new JLabel(table.format() + "  ·  " + table.rows().size() + " rows  ·  " + table.headers().size() + " cols");
        metaLabel.setFont(Theme.FONT_META);
        metaLabel.setForeground(Theme.TEXT_MUTED);

        EditorialComponents.EditorialButton previewBtn = new EditorialComponents.EditorialButton(
                "Preview",
                null,
                EditorialComponents.ButtonVariant.QUIET
        );
        previewBtn.addActionListener(e -> showPreview(table));

        gbc.gridx = 0;
        gbc.gridy = 0;
        gbc.gridwidth = 4;
        card.add(nameLabel, gbc);

        gbc.gridx = 4;
        gbc.gridwidth = 2;
        gbc.anchor = GridBagConstraints.EAST;
        JPanel rightMeta = new JPanel(new FlowLayout(FlowLayout.RIGHT, Theme.SPACE_8, 0));
        rightMeta.setOpaque(false);
        rightMeta.add(metaLabel);
        rightMeta.add(previewBtn);
        card.add(rightMeta, gbc);

        gbc.gridwidth = 1;
        gbc.gridy = 1;
        gbc.anchor = GridBagConstraints.WEST;

        JLabel textLbl = new JLabel("Text column");
        textLbl.setFont(Theme.FONT_META);
        textLbl.setForeground(Theme.TEXT_SECONDARY);
        gbc.gridx = 0;
        card.add(textLbl, gbc);

        gbc.gridx = 1;
        card.add(row.textColumnCombo, gbc);

        JLabel labelLbl = new JLabel("Label source");
        labelLbl.setFont(Theme.FONT_META);
        labelLbl.setForeground(Theme.TEXT_SECONDARY);
        gbc.gridx = 2;
        card.add(labelLbl, gbc);

        gbc.gridx = 3;
        card.add(row.labelColumnCombo, gbc);

        JLabel fixedLbl = new JLabel("Fixed label");
        fixedLbl.setFont(Theme.FONT_META);
        fixedLbl.setForeground(Theme.TEXT_SECONDARY);
        gbc.gridx = 4;
        card.add(fixedLbl, gbc);

        gbc.gridx = 5;
        card.add(row.fixedLabelField, gbc);

        return card;
    }

    private void showPreview(ParsedTable table) {
        previewCaption.setText(table.sourceFile().getName());
        String[] cols = table.headers().toArray(new String[0]);
        int previewRows = Math.min(4, table.rows().size());
        Object[][] data = new Object[previewRows][cols.length];
        for (int r = 0; r < previewRows; r++) {
            List<String> srcRow = table.rows().get(r);
            for (int c = 0; c < cols.length; c++) {
                String val = c < srcRow.size() ? srcRow.get(c) : "";
                data[r][c] = val.length() > 140 ? val.substring(0, 137) + "..." : val;
            }
        }
        previewTable.setModel(new DefaultTableModel(data, cols));
    }

    private void onConfirm() {
        for (FileRowControls row : controls) {
            if (row.labelColumnCombo.getSelectedIndex() == 0 && row.fixedLabelField.getText().trim().isEmpty()) {
                JOptionPane.showMessageDialog(
                        this,
                        "Enter a fixed class label for " + row.table.sourceFile().getName()
                                + " or choose a label column.",
                        "Missing label",
                        JOptionPane.WARNING_MESSAGE
                );
                row.fixedLabelField.requestFocusInWindow();
                return;
            }
        }
        confirmed = true;
        dispose();
    }

    public boolean isConfirmed() {
        return confirmed;
    }

    public List<FileImportSpec> getImportSpecs() {
        List<FileImportSpec> specs = new ArrayList<>(controls.size());
        for (FileRowControls row : controls) {
            int textCol = row.textColumnCombo.getSelectedIndex();
            int selectedLabelIdx = row.labelColumnCombo.getSelectedIndex();
            int labelCol = selectedLabelIdx > 0 ? selectedLabelIdx - 1 : -1;
            String fixed = labelCol < 0 ? row.fixedLabelField.getText().trim() : null;
            specs.add(new FileImportSpec(row.table, textCol, labelCol, fixed));
        }
        return specs;
    }
}
