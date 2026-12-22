package com.fake_news_detection.service;

import com.fake_news_detection.model.DatasetLoadResult;
import com.fake_news_detection.model.ParsedTable;
import weka.core.Attribute;
import weka.core.DenseInstance;
import weka.core.Instance;
import weka.core.Instances;

import java.io.File;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;

/**
 * Parses, maps, and merges single or multiple dataset files into Weka Instances.
 */
public class DatasetService {

    /**
     * Column and label mapping chosen for one parsed dataset file.
     * When labelColumnIndex is -1, fixedLabel is assigned to every row.
     */
    public record FileImportSpec(
            ParsedTable table,
            int textColumnIndex,
            int labelColumnIndex,
            String fixedLabel
    ) {
    }

    private record TextRecord(String text, String label) {
    }

    private final TabularFileParser parser = new TabularFileParser();

    public ParsedTable parseFile(File file) throws Exception {
        return parser.parse(file);
    }

    public String extractArticleText(File file) throws Exception {
        return parser.extractPlainText(file);
    }

    /**
     * Convenience loader for single files using automatic column detection.
     */
    public Instances load(File file) throws Exception {
        ParsedTable table = parseFile(file);
        if (!table.hasLabelSuggestion()) {
            throw new IllegalArgumentException(
                    "No class/label column found in " + file.getName()
                            + ". Assign a label during import or add a label column."
            );
        }
        FileImportSpec spec = new FileImportSpec(
                table,
                table.suggestedTextColumn(),
                table.suggestedLabelColumn(),
                null
        );
        return buildDataset(List.of(spec), null).instances();
    }

    /**
     * Builds unified Weka Instances from one or more mapped tables, optionally appending to an existing dataset.
     */
    public DatasetLoadResult buildDataset(List<FileImportSpec> specs, DatasetLoadResult existing) {
        if (specs == null || specs.isEmpty()) {
            throw new IllegalArgumentException("Select at least one dataset file.");
        }

        List<TextRecord> records = new ArrayList<>();
        LinkedHashSet<String> classValues = new LinkedHashSet<>();
        Map<String, Integer> classCounts = new LinkedHashMap<>();
        List<String> fileNames = new ArrayList<>();

        if (existing != null && existing.instances() != null) {
            Instances prev = existing.instances();
            Attribute prevText = findTextAttribute(prev);
            Attribute prevClass = prev.classAttribute();
            for (int i = 0; i < prev.numInstances(); i++) {
                Instance inst = prev.instance(i);
                if (!inst.isMissing(prevText) && !inst.isMissing(prevClass)) {
                    String text = inst.stringValue(prevText);
                    String label = inst.stringValue(prevClass);
                    records.add(new TextRecord(text, label));
                    classValues.add(label);
                    classCounts.merge(label, 1, Integer::sum);
                }
            }
            fileNames.addAll(existing.fileNames());
        }

        for (FileImportSpec spec : specs) {
            ParsedTable table = spec.table();
            fileNames.add(table.sourceFile().getName());

            int textCol = spec.textColumnIndex();
            int labelCol = spec.labelColumnIndex();
            String fixedLabel = spec.fixedLabel() != null ? spec.fixedLabel().trim() : "";

            if (textCol < 0 || textCol >= table.headers().size()) {
                throw new IllegalArgumentException("Invalid text column selected for " + table.sourceFile().getName());
            }
            if (labelCol < 0 && fixedLabel.isEmpty()) {
                throw new IllegalArgumentException("A label column or fixed class label is required for " + table.sourceFile().getName());
            }

            for (List<String> row : table.rows()) {
                String text = textCol < row.size() ? row.get(textCol).trim() : "";
                String label = labelCol >= 0 && labelCol < row.size()
                        ? row.get(labelCol).trim()
                        : fixedLabel;

                if (text.isEmpty() || label.isEmpty()) {
                    continue;
                }
                records.add(new TextRecord(text, label));
                classValues.add(label);
                classCounts.merge(label, 1, Integer::sum);
            }
        }

        if (records.isEmpty()) {
            throw new IllegalArgumentException("No valid text + label rows found across the selected files.");
        }

        ArrayList<Attribute> attributes = new ArrayList<>(2);
        Attribute textAttr = new Attribute("text", (List<String>) null);
        Attribute classAttr = new Attribute("class", new ArrayList<>(classValues));
        attributes.add(textAttr);
        attributes.add(classAttr);

        Instances dataset = new Instances("news_dataset", attributes, records.size());
        dataset.setClassIndex(1);

        for (TextRecord rec : records) {
            DenseInstance inst = new DenseInstance(2);
            inst.setDataset(dataset);
            inst.setValue(textAttr, rec.text());
            inst.setValue(classAttr, rec.label());
            dataset.add(inst);
        }

        return new DatasetLoadResult(dataset, fileNames, classCounts, "text", "class");
    }

    public Attribute findTextAttribute(Instances data) {
        for (int i = 0; i < data.numAttributes(); i++) {
            Attribute attribute = data.attribute(i);
            if (attribute.isString()) {
                return attribute;
            }
        }
        for (int i = 0; i < data.numAttributes(); i++) {
            if (i != data.classIndex()) {
                return data.attribute(i);
            }
        }
        return null;
    }
}
