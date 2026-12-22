package com.fake_news_detection.ui;

import com.fake_news_detection.model.DatasetLoadResult;
import com.fake_news_detection.model.ModelMetrics;
import com.fake_news_detection.model.NewsPrediction;
import com.fake_news_detection.model.ParsedTable;
import com.fake_news_detection.service.DatasetService;
import com.fake_news_detection.service.DatasetService.FileImportSpec;
import com.fake_news_detection.service.ModelService;
import com.fake_news_detection.ui.EditorialComponents.ButtonVariant;
import com.fake_news_detection.ui.EditorialComponents.EditorialButton;
import com.fake_news_detection.ui.EditorialComponents.PlaceholderTextArea;
import com.fake_news_detection.ui.EditorialComponents.ProportionBar;
import com.fake_news_detection.ui.EditorialComponents.RoundedPanel;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JFileChooser;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTextArea;
import javax.swing.SwingWorker;
import javax.swing.border.EmptyBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.filechooser.FileNameExtensionFilter;
import javax.swing.plaf.basic.BasicSplitPaneDivider;
import javax.swing.plaf.basic.BasicSplitPaneUI;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Graphics;
import java.awt.GridLayout;
import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutionException;
import java.util.function.Consumer;

public class MainFrame extends JFrame {

    private static final String CARD_EMPTY = "empty";
    private static final String CARD_DATASET = "dataset";
    private static final String CARD_PREDICTION = "prediction";
    private static final String CARD_EVALUATION = "evaluation";

    private final DatasetService datasetService = new DatasetService();
    private final ModelService modelService = new ModelService();

    private DatasetLoadResult datasetResult;
    private File lastDirectory = new File(System.getProperty("user.dir"));

    // Header & status strip
    private final JLabel statusDotLabel = new JLabel(VectorIcons.statusDot(Theme.TEXT_MUTED));
    private final JLabel headerStateLabel = new JLabel("Dataset: none  ·  Model: untrained");

    // Toolbar actions
    private EditorialButton loadDatasetBtn;
    private EditorialButton addFilesBtn;
    private EditorialButton trainBtn;
    private EditorialButton evaluateBtn;
    private EditorialButton saveModelBtn;
    private EditorialButton loadModelBtn;

    // Input card
    private final PlaceholderTextArea articleArea = new PlaceholderTextArea("Paste or import a news article");
    private final JLabel wordCountLabel = new JLabel("0 words");
    private EditorialButton importArticleBtn;
    private EditorialButton clearBtn;
    private EditorialButton analyzeBtn;

    // Analysis card
    private final CardLayout analysisCards = new CardLayout();
    private final JPanel analysisDeck = new JPanel(analysisCards);
    private final JPanel datasetCardBody = new JPanel();
    private final JPanel predictionCardBody = new JPanel();
    private final JPanel evaluationCardBody = new JPanel();

    // Footer status
    private final JLabel statusLabel = new JLabel("Ready");
    private final JProgressBar progressBar = new JProgressBar();

    public MainFrame() {
        setTitle("Fake News Classifier");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(1160, 740);
        setMinimumSize(new Dimension(920, 600));
        setLocationRelativeTo(null);

        buildUi();
        updateHeaderAndButtons(false);
    }

    private void buildUi() {
        JPanel root = new JPanel(new BorderLayout(0, Theme.SPACE_16));
        root.setBackground(Theme.BG_PAGE);
        root.setBorder(new EmptyBorder(Theme.SPACE_24, Theme.SPACE_24, Theme.SPACE_16, Theme.SPACE_24));
        setContentPane(root);

        // Top section: Header + Toolbar
        JPanel topStack = new JPanel();
        topStack.setLayout(new BoxLayout(topStack, BoxLayout.Y_AXIS));
        topStack.setOpaque(false);
        topStack.add(buildHeader());
        topStack.add(Box.createVerticalStrut(Theme.SPACE_12));
        topStack.add(EditorialComponents.createHairline());
        topStack.add(Box.createVerticalStrut(Theme.SPACE_12));
        topStack.add(buildToolbar());

        root.add(topStack, BorderLayout.NORTH);

        // Main two-column workspace
        JSplitPane splitPane = new JSplitPane(
                JSplitPane.HORIZONTAL_SPLIT,
                buildInputCard(),
                buildAnalysisCard()
        );
        splitPane.setResizeWeight(0.54);
        splitPane.setDividerSize(Theme.SPACE_16);
        splitPane.setBorder(null);
        splitPane.setOpaque(false);
        splitPane.setUI(new BasicSplitPaneUI() {
            @Override
            public BasicSplitPaneDivider createDefaultDivider() {
                return new BasicSplitPaneDivider(this) {
                    @Override
                    public void paint(Graphics g) {
                        g.setColor(Theme.BG_PAGE);
                        g.fillRect(0, 0, getWidth(), getHeight());
                    }
                };
            }
        });
        root.add(splitPane, BorderLayout.CENTER);

        // Bottom status bar
        root.add(buildFooter(), BorderLayout.SOUTH);
    }

    private JPanel buildHeader() {
        JPanel header = new JPanel(new BorderLayout(Theme.SPACE_16, 0));
        header.setOpaque(false);

        JPanel heading = new JPanel();
        heading.setLayout(new BoxLayout(heading, BoxLayout.Y_AXIS));
        heading.setOpaque(false);

        JLabel title = new JLabel("Fake News Classifier");
        title.setFont(Theme.FONT_TITLE);
        title.setForeground(Theme.TEXT_PRIMARY);

        JLabel subtitle = new JLabel("Train on multi-format datasets and score articles with TF-IDF and Random Forest");
        subtitle.setFont(Theme.FONT_SUBTITLE);
        subtitle.setForeground(Theme.TEXT_SECONDARY);

        heading.add(title);
        heading.add(Box.createVerticalStrut(Theme.SPACE_4));
        heading.add(subtitle);
        header.add(heading, BorderLayout.WEST);

        RoundedPanel statusStrip = new RoundedPanel(
                new FlowLayout(FlowLayout.LEFT, Theme.SPACE_8, Theme.SPACE_8),
                Theme.RADIUS_CONTROL,
                Theme.BG_CARD,
                Theme.HAIRLINE
        );
        headerStateLabel.setFont(Theme.FONT_META);
        headerStateLabel.setForeground(Theme.TEXT_SECONDARY);
        statusStrip.add(statusDotLabel);
        statusStrip.add(headerStateLabel);

        JPanel rightWrap = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 4));
        rightWrap.setOpaque(false);
        rightWrap.add(statusStrip);
        header.add(rightWrap, BorderLayout.EAST);

        return header;
    }

    private JPanel buildToolbar() {
        RoundedPanel bar = new RoundedPanel(
                new BorderLayout(Theme.SPACE_12, 0),
                Theme.RADIUS_CARD,
                Theme.BG_CARD,
                Theme.HAIRLINE
        );
        bar.setBorder(new EmptyBorder(Theme.SPACE_8, Theme.SPACE_12, Theme.SPACE_8, Theme.SPACE_12));

        JPanel datasetGroup = new JPanel(new FlowLayout(FlowLayout.LEFT, Theme.SPACE_8, 0));
        datasetGroup.setOpaque(false);

        loadDatasetBtn = new EditorialButton(
                "Load Dataset",
                VectorIcons.of(VectorIcons.Kind.UPLOAD, Theme.TEXT_PRIMARY),
                ButtonVariant.SECONDARY
        );
        addFilesBtn = new EditorialButton(
                "Add Files",
                VectorIcons.of(VectorIcons.Kind.PLUS, Theme.TEXT_PRIMARY),
                ButtonVariant.SECONDARY
        );
        loadDatasetBtn.setToolTipText("Load .arff, .csv, .tsv, .json, .jsonl, .xlsx, .txt, or any delimited file");
        addFilesBtn.setToolTipText("Append additional dataset files (e.g. a second class file) to the current dataset");

        loadDatasetBtn.addActionListener(e -> chooseAndLoadDataset(false));
        addFilesBtn.addActionListener(e -> chooseAndLoadDataset(true));

        datasetGroup.add(loadDatasetBtn);
        datasetGroup.add(addFilesBtn);

        JPanel modelGroup = new JPanel(new FlowLayout(FlowLayout.RIGHT, Theme.SPACE_8, 0));
        modelGroup.setOpaque(false);

        trainBtn = new EditorialButton(
                "Train Model",
                VectorIcons.of(VectorIcons.Kind.PLAY, Theme.TEXT_PRIMARY),
                ButtonVariant.SECONDARY
        );
        evaluateBtn = new EditorialButton(
                "Evaluate (CV)",
                VectorIcons.of(VectorIcons.Kind.CHART, Theme.TEXT_PRIMARY),
                ButtonVariant.SECONDARY
        );
        saveModelBtn = new EditorialButton(
                "Save Model",
                VectorIcons.of(VectorIcons.Kind.SAVE, Theme.TEXT_SECONDARY),
                ButtonVariant.QUIET
        );
        loadModelBtn = new EditorialButton(
                "Load Model",
                VectorIcons.of(VectorIcons.Kind.FOLDER, Theme.TEXT_SECONDARY),
                ButtonVariant.QUIET
        );

        trainBtn.addActionListener(e -> trainModel());
        evaluateBtn.addActionListener(e -> evaluateModel());
        saveModelBtn.addActionListener(e -> saveModel());
        loadModelBtn.addActionListener(e -> loadModel());

        modelGroup.add(trainBtn);
        modelGroup.add(evaluateBtn);
        modelGroup.add(saveModelBtn);
        modelGroup.add(loadModelBtn);

        bar.add(datasetGroup, BorderLayout.WEST);
        bar.add(modelGroup, BorderLayout.EAST);
        return bar;
    }

    private JPanel buildInputCard() {
        RoundedPanel card = new RoundedPanel(
                new BorderLayout(0, Theme.SPACE_12),
                Theme.RADIUS_CARD,
                Theme.BG_CARD,
                Theme.HAIRLINE
        );
        card.setBorder(new EmptyBorder(Theme.SPACE_20, Theme.SPACE_20, Theme.SPACE_16, Theme.SPACE_20));

        wordCountLabel.setFont(Theme.FONT_META);
        wordCountLabel.setForeground(Theme.TEXT_MUTED);
        card.add(EditorialComponents.createSectionHeader("Article input", wordCountLabel), BorderLayout.NORTH);

        articleArea.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                updateWordCount();
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                updateWordCount();
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                updateWordCount();
            }
        });

        JScrollPane scroll = new JScrollPane(articleArea);
        scroll.setBorder(BorderFactory.createLineBorder(Theme.HAIRLINE, 1));
        scroll.getViewport().setBackground(Theme.BG_CARD);
        card.add(scroll, BorderLayout.CENTER);

        JPanel footer = new JPanel(new BorderLayout(Theme.SPACE_8, 0));
        footer.setOpaque(false);

        JPanel leftActions = new JPanel(new FlowLayout(FlowLayout.LEFT, Theme.SPACE_8, 0));
        leftActions.setOpaque(false);

        importArticleBtn = new EditorialButton(
                "Import File",
                VectorIcons.of(VectorIcons.Kind.FILE_TEXT, Theme.TEXT_SECONDARY),
                ButtonVariant.QUIET
        );
        clearBtn = new EditorialButton(
                "Clear",
                VectorIcons.of(VectorIcons.Kind.CLEAR, Theme.TEXT_SECONDARY),
                ButtonVariant.QUIET
        );
        importArticleBtn.setToolTipText("Load text from .txt, .md, .docx, .csv, .json, or .arff into the editor");
        importArticleBtn.addActionListener(e -> importArticleFromFile());
        clearBtn.addActionListener(e -> articleArea.setText(""));

        leftActions.add(importArticleBtn);
        leftActions.add(clearBtn);

        analyzeBtn = new EditorialButton(
                "Analyze Article",
                VectorIcons.of(VectorIcons.Kind.SEARCH, Color.WHITE),
                ButtonVariant.PRIMARY
        );
        analyzeBtn.addActionListener(e -> analyzeArticle());

        footer.add(leftActions, BorderLayout.WEST);
        footer.add(analyzeBtn, BorderLayout.EAST);
        card.add(footer, BorderLayout.SOUTH);

        return card;
    }

    private JPanel buildAnalysisCard() {
        RoundedPanel card = new RoundedPanel(
                new BorderLayout(0, Theme.SPACE_12),
                Theme.RADIUS_CARD,
                Theme.BG_CARD,
                Theme.HAIRLINE
        );
        card.setBorder(new EmptyBorder(Theme.SPACE_20, Theme.SPACE_20, Theme.SPACE_16, Theme.SPACE_20));

        JLabel metaHint = new JLabel("Results & metrics");
        metaHint.setFont(Theme.FONT_META);
        metaHint.setForeground(Theme.TEXT_MUTED);
        card.add(EditorialComponents.createSectionHeader("Analysis", metaHint), BorderLayout.NORTH);

        analysisDeck.setOpaque(false);
        analysisDeck.add(buildEmptyStatePanel(), CARD_EMPTY);

        datasetCardBody.setLayout(new BoxLayout(datasetCardBody, BoxLayout.Y_AXIS));
        datasetCardBody.setOpaque(false);
        analysisDeck.add(wrapScrollable(datasetCardBody), CARD_DATASET);

        predictionCardBody.setLayout(new BoxLayout(predictionCardBody, BoxLayout.Y_AXIS));
        predictionCardBody.setOpaque(false);
        analysisDeck.add(wrapScrollable(predictionCardBody), CARD_PREDICTION);

        evaluationCardBody.setLayout(new BoxLayout(evaluationCardBody, BoxLayout.Y_AXIS));
        evaluationCardBody.setOpaque(false);
        analysisDeck.add(wrapScrollable(evaluationCardBody), CARD_EVALUATION);

        analysisCards.show(analysisDeck, CARD_EMPTY);
        card.add(analysisDeck, BorderLayout.CENTER);
        return card;
    }

    private JScrollPane wrapScrollable(JPanel content) {
        JPanel topAlign = new JPanel(new BorderLayout());
        topAlign.setOpaque(false);
        topAlign.add(content, BorderLayout.NORTH);

        JScrollPane scroll = new JScrollPane(topAlign);
        scroll.setBorder(null);
        scroll.setOpaque(false);
        scroll.getViewport().setOpaque(false);
        scroll.getVerticalScrollBar().setUnitIncrement(16);
        return scroll;
    }

    private JPanel buildEmptyStatePanel() {
        JPanel wrap = new JPanel(new BorderLayout());
        wrap.setOpaque(false);

        RoundedPanel inner = new RoundedPanel(
                new BorderLayout(0, Theme.SPACE_12),
                Theme.RADIUS_CONTROL,
                Theme.BG_PAGE,
                Theme.HAIRLINE
        );
        inner.setBorder(new EmptyBorder(Theme.SPACE_20, Theme.SPACE_20, Theme.SPACE_20, Theme.SPACE_20));

        JLabel title = new JLabel("Load a dataset or saved model to begin");
        title.setFont(Theme.FONT_SECTION);
        title.setForeground(Theme.TEXT_PRIMARY);

        JPanel steps = new JPanel();
        steps.setLayout(new BoxLayout(steps, BoxLayout.Y_AXIS));
        steps.setOpaque(false);

        String[] lines = {
                "1. Upload one or more files (.arff, .csv, .tsv, .json, .jsonl, .xlsx, .txt)",
                "2. Train the Random Forest classifier or evaluate with 10-fold CV",
                "3. Paste or import an article to score credibility and class probabilities"
        };
        for (String line : lines) {
            JLabel lbl = new JLabel(line);
            lbl.setFont(Theme.FONT_BODY);
            lbl.setForeground(Theme.TEXT_SECONDARY);
            steps.add(lbl);
            steps.add(Box.createVerticalStrut(Theme.SPACE_8));
        }

        inner.add(title, BorderLayout.NORTH);
        inner.add(steps, BorderLayout.CENTER);
        wrap.add(inner, BorderLayout.NORTH);
        return wrap;
    }

    private JPanel buildFooter() {
        JPanel footer = new JPanel(new BorderLayout(Theme.SPACE_16, 0));
        footer.setOpaque(false);

        statusLabel.setFont(Theme.FONT_META);
        statusLabel.setForeground(Theme.TEXT_SECONDARY);

        progressBar.setIndeterminate(false);
        progressBar.setPreferredSize(new Dimension(180, 6));
        progressBar.setBorderPainted(false);
        progressBar.setBackground(Theme.BG_RAISED);
        progressBar.setForeground(Theme.ACCENT);

        JPanel progressWrap = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 4));
        progressWrap.setOpaque(false);
        progressWrap.add(progressBar);

        footer.add(statusLabel, BorderLayout.WEST);
        footer.add(progressWrap, BorderLayout.EAST);
        return footer;
    }

    private void updateWordCount() {
        String text = articleArea.getText().trim();
        int words = text.isEmpty() ? 0 : text.split("\\s+").length;
        wordCountLabel.setText(words == 1 ? "1 word" : words + " words");
    }

    private void chooseAndLoadDataset(boolean append) {
        JFileChooser chooser = new JFileChooser(lastDirectory);
        chooser.setMultiSelectionEnabled(true);
        chooser.setAcceptAllFileFilterUsed(true);
        chooser.addChoosableFileFilter(new FileNameExtensionFilter(
                "Supported Datasets (.arff, .csv, .tsv, .json, .jsonl, .xlsx, .txt)",
                "arff", "xrff", "csv", "tsv", "json", "jsonl", "ndjson", "xlsx", "txt", "docx"
        ));
        chooser.addChoosableFileFilter(new FileNameExtensionFilter("CSV / TSV Tables", "csv", "tsv"));
        chooser.addChoosableFileFilter(new FileNameExtensionFilter("JSON / JSONL", "json", "jsonl", "ndjson"));
        chooser.addChoosableFileFilter(new FileNameExtensionFilter("Excel (.xlsx)", "xlsx"));
        chooser.addChoosableFileFilter(new FileNameExtensionFilter("Weka ARFF (.arff, .xrff)", "arff", "xrff"));
        chooser.setFileFilter(chooser.getChoosableFileFilters()[1]); // Supported Datasets default

        if (chooser.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) {
            return;
        }

        File[] selected = chooser.getSelectedFiles();
        if (selected == null || selected.length == 0) {
            File single = chooser.getSelectedFile();
            if (single == null) {
                return;
            }
            selected = new File[]{single};
        }
        lastDirectory = selected[0].getParentFile();
        List<File> files = Arrays.asList(selected);

        runTask("Parsing " + files.size() + (files.size() == 1 ? " file..." : " files..."), () -> {
            List<ParsedTable> parsed = new ArrayList<>(files.size());
            for (File f : files) {
                parsed.add(datasetService.parseFile(f));
            }
            return parsed;
        }, parsedTables -> handleParsedTables(parsedTables, append));
    }

    private void handleParsedTables(List<ParsedTable> parsedTables, boolean append) {
        boolean needsDialog = parsedTables.size() > 1;
        if (!needsDialog && parsedTables.size() == 1) {
            ParsedTable single = parsedTables.get(0);
            boolean simpleTwoColumn = single.headers().size() == 2 && single.hasLabelSuggestion();
            if (!simpleTwoColumn) {
                needsDialog = true;
            }
        }

        List<FileImportSpec> specs;
        if (needsDialog) {
            DatasetImportDialog dialog = new DatasetImportDialog(this, parsedTables);
            dialog.setVisible(true);
            if (!dialog.isConfirmed()) {
                statusLabel.setText("Import cancelled");
                return;
            }
            specs = dialog.getImportSpecs();
        } else {
            ParsedTable t = parsedTables.get(0);
            specs = List.of(new FileImportSpec(t, t.suggestedTextColumn(), t.suggestedLabelColumn(), null));
        }

        runTask("Building dataset...", () -> {
            DatasetLoadResult existing = append ? datasetResult : null;
            return datasetService.buildDataset(specs, existing);
        }, result -> {
            datasetResult = result;
            renderDatasetSummary(result);
            updateHeaderAndButtons(false);
            statusLabel.setText("Loaded " + result.totalRecords() + " records");
        });
    }

    private void importArticleFromFile() {
        JFileChooser chooser = new JFileChooser(lastDirectory);
        chooser.setAcceptAllFileFilterUsed(true);
        chooser.addChoosableFileFilter(new FileNameExtensionFilter(
                "Text & Documents (.txt, .md, .docx, .csv, .json, .arff)",
                "txt", "md", "docx", "csv", "json", "jsonl", "xlsx", "arff"
        ));
        if (chooser.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) {
            return;
        }
        File file = chooser.getSelectedFile();
        lastDirectory = file.getParentFile();

        runTask("Reading " + file.getName() + "...", () -> datasetService.extractArticleText(file), text -> {
            articleArea.setText(text);
            articleArea.setCaretPosition(0);
            statusLabel.setText("Imported " + file.getName());
        });
    }

    private void trainModel() {
        if (datasetResult == null) {
            showError("Load a dataset first.");
            return;
        }

        runTask("Training Random Forest...", () -> {
            modelService.train(datasetResult.instances());
            return datasetResult;
        }, result -> {
            renderDatasetSummary(result);
            updateHeaderAndButtons(false);
            statusLabel.setText("Model trained on " + result.totalRecords() + " records");
        });
    }

    private void evaluateModel() {
        if (datasetResult == null) {
            showError("Load a dataset first.");
            return;
        }

        runTask("Running cross-validation...", () -> modelService.evaluate(datasetResult.instances()), metrics -> {
            renderEvaluation(metrics);
            updateHeaderAndButtons(false);
            statusLabel.setText(String.format(Locale.ROOT, "Cross-validation complete (%.1f%% accuracy)", metrics.accuracy() * 100));
        });
    }

    private void analyzeArticle() {
        if (!modelService.isTrained()) {
            showError("Train or load a model first.");
            return;
        }

        String text = articleArea.getText().trim();
        if (text.isEmpty()) {
            showError("Paste or import a news article first.");
            articleArea.requestFocusInWindow();
            return;
        }

        runTask("Scoring article...", () -> modelService.predict(text), prediction -> {
            renderPrediction(prediction);
            statusLabel.setText("Classification complete");
        });
    }

    private void saveModel() {
        if (!modelService.isTrained()) {
            showError("Train a model first.");
            return;
        }

        JFileChooser chooser = new JFileChooser(lastDirectory);
        chooser.setSelectedFile(new File(lastDirectory, "fake-news-model.model"));
        if (chooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) {
            return;
        }

        File file = chooser.getSelectedFile();
        lastDirectory = file.getParentFile();
        runTask("Saving model...", () -> {
            modelService.save(file);
            return file.getName();
        }, savedName -> statusLabel.setText("Saved model to " + savedName));
    }

    private void loadModel() {
        JFileChooser chooser = new JFileChooser(lastDirectory);
        chooser.setAcceptAllFileFilterUsed(true);
        chooser.addChoosableFileFilter(new FileNameExtensionFilter("Model files (.model)", "model"));
        if (chooser.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) {
            return;
        }

        File file = chooser.getSelectedFile();
        lastDirectory = file.getParentFile();
        runTask("Loading model...", () -> {
            modelService.load(file);
            return modelService.getClassLabels();
        }, labels -> {
            updateHeaderAndButtons(false);
            statusLabel.setText("Model loaded (" + String.join(", ", labels) + ")");
        });
    }

    private void renderDatasetSummary(DatasetLoadResult result) {
        datasetCardBody.removeAll();

        JPanel statsRow = new JPanel(new GridLayout(1, 2, Theme.SPACE_12, 0));
        statsRow.setOpaque(false);
        statsRow.setAlignmentX(LEFT_ALIGNMENT);
        statsRow.add(EditorialComponents.createStatTile(
                "Records",
                String.format(Locale.ROOT, "%,d", result.totalRecords()),
                result.fileNames().size() + (result.fileNames().size() == 1 ? " file" : " files")
        ));
        statsRow.add(EditorialComponents.createStatTile(
                "Classes",
                String.valueOf(result.distinctPopulatedClasses()),
                String.join(", ", result.classCounts().keySet())
        ));
        datasetCardBody.add(statsRow);
        datasetCardBody.add(Box.createVerticalStrut(Theme.SPACE_16));

        if (result.distinctPopulatedClasses() < 2) {
            RoundedPanel notice = new RoundedPanel(
                    new BorderLayout(Theme.SPACE_8, 0),
                    Theme.RADIUS_CONTROL,
                    Theme.WARNING_BG,
                    Theme.WARNING
            );
            notice.setBorder(new EmptyBorder(Theme.SPACE_12, Theme.SPACE_12, Theme.SPACE_12, Theme.SPACE_12));
            notice.setAlignmentX(LEFT_ALIGNMENT);
            JLabel warn = new JLabel("Only 1 class loaded. Click Add Files to upload another class before training.");
            warn.setFont(Theme.FONT_META);
            warn.setForeground(Theme.WARNING);
            notice.add(warn, BorderLayout.CENTER);
            datasetCardBody.add(notice);
            datasetCardBody.add(Box.createVerticalStrut(Theme.SPACE_16));
        }

        RoundedPanel distCard = new RoundedPanel(
                new BorderLayout(0, Theme.SPACE_12),
                Theme.RADIUS_CONTROL,
                Theme.BG_PAGE,
                Theme.HAIRLINE
        );
        distCard.setBorder(new EmptyBorder(Theme.SPACE_16, Theme.SPACE_16, Theme.SPACE_16, Theme.SPACE_16));
        distCard.setAlignmentX(LEFT_ALIGNMENT);

        JLabel distTitle = new JLabel("Class distribution");
        distTitle.setFont(Theme.FONT_SECTION);
        distTitle.setForeground(Theme.TEXT_PRIMARY);
        distCard.add(distTitle, BorderLayout.NORTH);

        JPanel bars = new JPanel();
        bars.setLayout(new BoxLayout(bars, BoxLayout.Y_AXIS));
        bars.setOpaque(false);

        int total = Math.max(1, result.totalRecords());
        for (Map.Entry<String, Integer> entry : result.classCounts().entrySet()) {
            String label = entry.getKey();
            int count = entry.getValue();
            double ratio = (double) count / total;
            bars.add(buildBreakdownRow(label, count + " (" + String.format(Locale.ROOT, "%.1f%%", ratio * 100) + ")", ratio, Theme.semanticColorForLabel(label)));
            bars.add(Box.createVerticalStrut(Theme.SPACE_8));
        }
        distCard.add(bars, BorderLayout.CENTER);

        JLabel filesMeta = new JLabel("Sources: " + String.join(", ", result.fileNames()));
        filesMeta.setFont(Theme.FONT_META);
        filesMeta.setForeground(Theme.TEXT_MUTED);
        distCard.add(filesMeta, BorderLayout.SOUTH);

        datasetCardBody.add(distCard);
        datasetCardBody.revalidate();
        datasetCardBody.repaint();
        analysisCards.show(analysisDeck, CARD_DATASET);
    }

    private void renderPrediction(NewsPrediction prediction) {
        predictionCardBody.removeAll();

        Color fg = Theme.semanticColorForLabel(prediction.label());
        Color bg = Theme.semanticBgForLabel(prediction.label());

        RoundedPanel verdictCard = new RoundedPanel(
                new BorderLayout(Theme.SPACE_12, Theme.SPACE_8),
                Theme.RADIUS_CONTROL,
                bg,
                new Color(fg.getRed(), fg.getGreen(), fg.getBlue(), 64)
        );
        verdictCard.setBorder(new EmptyBorder(Theme.SPACE_20, Theme.SPACE_20, Theme.SPACE_20, Theme.SPACE_20));
        verdictCard.setAlignmentX(LEFT_ALIGNMENT);

        JLabel eyebrow = new JLabel("Predicted classification");
        eyebrow.setFont(Theme.FONT_META);
        eyebrow.setForeground(Theme.TEXT_SECONDARY);

        JPanel verdictRow = new JPanel(new BorderLayout());
        verdictRow.setOpaque(false);
        JLabel labelComp = new JLabel(prediction.label().toUpperCase(Locale.ROOT), VectorIcons.statusDot(fg), JLabel.LEFT);
        labelComp.setIconTextGap(Theme.SPACE_8);
        labelComp.setFont(Theme.FONT_VERDICT);
        labelComp.setForeground(fg);

        JLabel confComp = new JLabel(String.format(Locale.ROOT, "%.1f%% confidence", prediction.confidence() * 100));
        confComp.setFont(Theme.FONT_SECTION);
        confComp.setForeground(Theme.TEXT_PRIMARY);

        verdictRow.add(labelComp, BorderLayout.WEST);
        verdictRow.add(confComp, BorderLayout.EAST);

        verdictCard.add(eyebrow, BorderLayout.NORTH);
        verdictCard.add(verdictRow, BorderLayout.CENTER);
        predictionCardBody.add(verdictCard);
        predictionCardBody.add(Box.createVerticalStrut(Theme.SPACE_16));

        RoundedPanel distCard = new RoundedPanel(
                new BorderLayout(0, Theme.SPACE_12),
                Theme.RADIUS_CONTROL,
                Theme.BG_PAGE,
                Theme.HAIRLINE
        );
        distCard.setBorder(new EmptyBorder(Theme.SPACE_16, Theme.SPACE_16, Theme.SPACE_16, Theme.SPACE_16));
        distCard.setAlignmentX(LEFT_ALIGNMENT);

        JLabel distTitle = new JLabel("Class probability distribution");
        distTitle.setFont(Theme.FONT_SECTION);
        distTitle.setForeground(Theme.TEXT_PRIMARY);
        distCard.add(distTitle, BorderLayout.NORTH);

        JPanel bars = new JPanel();
        bars.setLayout(new BoxLayout(bars, BoxLayout.Y_AXIS));
        bars.setOpaque(false);
        for (Map.Entry<String, Double> entry : prediction.classProbabilities().entrySet()) {
            double prob = entry.getValue();
            String right = String.format(Locale.ROOT, "%.2f%%", prob * 100);
            bars.add(buildBreakdownRow(entry.getKey(), right, prob, Theme.semanticColorForLabel(entry.getKey())));
            bars.add(Box.createVerticalStrut(Theme.SPACE_8));
        }
        distCard.add(bars, BorderLayout.CENTER);

        int words = prediction.text().trim().split("\\s+").length;
        JLabel note = new JLabel(words + " words analyzed  ·  TF-IDF + Random Forest (200 trees)");
        note.setFont(Theme.FONT_META);
        note.setForeground(Theme.TEXT_MUTED);
        distCard.add(note, BorderLayout.SOUTH);

        predictionCardBody.add(distCard);
        predictionCardBody.revalidate();
        predictionCardBody.repaint();
        analysisCards.show(analysisDeck, CARD_PREDICTION);
    }

    private void renderEvaluation(ModelMetrics metrics) {
        evaluationCardBody.removeAll();

        JLabel subtitle = new JLabel(metrics.folds() + "-fold cross-validation across " + metrics.totalInstances() + " records");
        subtitle.setFont(Theme.FONT_META);
        subtitle.setForeground(Theme.TEXT_SECONDARY);
        subtitle.setAlignmentX(LEFT_ALIGNMENT);
        evaluationCardBody.add(subtitle);
        evaluationCardBody.add(Box.createVerticalStrut(Theme.SPACE_12));

        JPanel grid = new JPanel(new GridLayout(2, 2, Theme.SPACE_12, Theme.SPACE_12));
        grid.setOpaque(false);
        grid.setAlignmentX(LEFT_ALIGNMENT);
        grid.add(EditorialComponents.createStatTile("Accuracy", String.format(Locale.ROOT, "%.1f%%", metrics.accuracy() * 100), null));
        grid.add(EditorialComponents.createStatTile("Precision", String.format(Locale.ROOT, "%.3f", metrics.precision()), "Weighted"));
        grid.add(EditorialComponents.createStatTile("Recall", String.format(Locale.ROOT, "%.3f", metrics.recall()), "Weighted"));
        grid.add(EditorialComponents.createStatTile("F1 score", String.format(Locale.ROOT, "%.3f", metrics.f1Score()), "Weighted"));
        evaluationCardBody.add(grid);
        evaluationCardBody.add(Box.createVerticalStrut(Theme.SPACE_16));

        RoundedPanel rawPanel = new RoundedPanel(
                new BorderLayout(0, Theme.SPACE_8),
                Theme.RADIUS_CONTROL,
                Theme.BG_PAGE,
                Theme.HAIRLINE
        );
        rawPanel.setBorder(new EmptyBorder(Theme.SPACE_12, Theme.SPACE_16, Theme.SPACE_12, Theme.SPACE_16));
        rawPanel.setAlignmentX(LEFT_ALIGNMENT);

        JLabel rawTitle = new JLabel("Weka evaluation summary");
        rawTitle.setFont(Theme.FONT_META);
        rawTitle.setForeground(Theme.TEXT_MUTED);

        JTextArea rawSummary = new JTextArea(metrics.summary().trim());
        rawSummary.setEditable(false);
        rawSummary.setFont(Theme.FONT_MONO);
        rawSummary.setForeground(Theme.TEXT_PRIMARY);
        rawSummary.setBackground(Theme.BG_PAGE);
        rawSummary.setBorder(null);

        rawPanel.add(rawTitle, BorderLayout.NORTH);
        rawPanel.add(rawSummary, BorderLayout.CENTER);
        evaluationCardBody.add(rawPanel);

        evaluationCardBody.revalidate();
        evaluationCardBody.repaint();
        analysisCards.show(analysisDeck, CARD_EVALUATION);
    }

    private JPanel buildBreakdownRow(String label, String valueText, double ratio, Color barColor) {
        JPanel row = new JPanel(new BorderLayout(0, Theme.SPACE_4));
        row.setOpaque(false);

        JPanel top = new JPanel(new BorderLayout());
        top.setOpaque(false);

        JLabel left = new JLabel(label);
        left.setFont(Theme.FONT_BODY);
        left.setForeground(Theme.TEXT_PRIMARY);

        JLabel right = new JLabel(valueText);
        right.setFont(Theme.FONT_MONO);
        right.setForeground(Theme.TEXT_SECONDARY);

        top.add(left, BorderLayout.WEST);
        top.add(right, BorderLayout.EAST);

        ProportionBar bar = new ProportionBar(ratio, barColor);
        row.add(top, BorderLayout.NORTH);
        row.add(bar, BorderLayout.CENTER);
        return row;
    }

    private <T> void runTask(String message, Task<T> task, Consumer<T> onSuccess) {
        statusLabel.setText(message);
        progressBar.setIndeterminate(true);
        updateHeaderAndButtons(true);

        new SwingWorker<T, Void>() {
            @Override
            protected T doInBackground() throws Exception {
                return task.run();
            }

            @Override
            protected void done() {
                progressBar.setIndeterminate(false);
                try {
                    T result = get();
                    onSuccess.accept(result);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    showError("Operation interrupted.");
                } catch (ExecutionException e) {
                    Throwable cause = e.getCause();
                    showError(cause == null ? e.getMessage() : cause.getMessage());
                } finally {
                    updateHeaderAndButtons(false);
                }
            }
        }.execute();
    }

    private void updateHeaderAndButtons(boolean busy) {
        boolean hasDataset = datasetResult != null;
        boolean canTrain = hasDataset && datasetResult.distinctPopulatedClasses() >= 2;
        boolean isTrained = modelService.isTrained();

        loadDatasetBtn.setEnabled(!busy);
        addFilesBtn.setEnabled(!busy && hasDataset);
        trainBtn.setEnabled(!busy && canTrain);
        evaluateBtn.setEnabled(!busy && canTrain);
        saveModelBtn.setEnabled(!busy && isTrained);
        loadModelBtn.setEnabled(!busy);
        importArticleBtn.setEnabled(!busy);
        clearBtn.setEnabled(!busy);
        analyzeBtn.setEnabled(!busy && isTrained);

        String dsText = hasDataset
                ? datasetResult.totalRecords() + " records"
                : "none";
        String modelText = isTrained
                ? "trained (" + String.join(", ", modelService.getClassLabels()) + ")"
                : "untrained";
        headerStateLabel.setText("Dataset: " + dsText + "  ·  Model: " + modelText);

        Color dotColor = busy ? Theme.WARNING : (isTrained ? Theme.POSITIVE : (hasDataset ? Theme.ACCENT : Theme.TEXT_MUTED));
        statusDotLabel.setIcon(VectorIcons.statusDot(dotColor));
    }

    private void showError(String message) {
        statusLabel.setText("Error");
        JOptionPane.showMessageDialog(this, message, "Error", JOptionPane.ERROR_MESSAGE);
    }

    @FunctionalInterface
    private interface Task<T> {
        T run() throws Exception;
    }
}
