package com.fake_news_detection.service;

import com.fake_news_detection.model.ModelMetrics;
import com.fake_news_detection.model.NewsPrediction;
import weka.classifiers.Evaluation;
import weka.classifiers.meta.FilteredClassifier;
import weka.classifiers.trees.RandomForest;
import weka.core.Attribute;
import weka.core.DenseInstance;
import weka.core.Instance;
import weka.core.Instances;
import weka.core.SerializationHelper;
import weka.core.Utils;
import weka.filters.unsupervised.attribute.StringToWordVector;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

public class ModelService {

    private static final String BUNDLE_HEADER = "FND_MODEL_V2";

    private FilteredClassifier model;
    private Instances structure;
    private Attribute textAttribute;

    public void train(Instances data) throws Exception {
        validateDataset(data);
        textAttribute = findTextAttribute(data);

        FilteredClassifier trained = createClassifier();
        trained.buildClassifier(data);

        model = trained;
        structure = new Instances(data, 0);
    }

    public ModelMetrics evaluate(Instances data) throws Exception {
        validateDataset(data);

        Evaluation evaluation = new Evaluation(data);
        int folds = Math.max(2, Math.min(10, data.numInstances()));
        evaluation.crossValidateModel(createClassifier(), data, folds, new Random(42));

        // If no active model has been trained yet, also fit on the dataset so Predict works right away.
        if (!isTrained()) {
            train(data);
        }

        return new ModelMetrics(
                evaluation.pctCorrect() / 100.0,
                evaluation.weightedPrecision(),
                evaluation.weightedRecall(),
                evaluation.weightedFMeasure(),
                folds,
                data.numInstances(),
                evaluation.toSummaryString()
        );
    }

    public NewsPrediction predict(String text) throws Exception {
        ensureTrained();

        double[] values = new double[structure.numAttributes()];
        Arrays.fill(values, Utils.missingValue());

        Instance instance = new DenseInstance(1.0, values);
        instance.setDataset(structure);
        instance.setValue(textAttribute, text);

        double index = model.classifyInstance(instance);
        double[] distribution = model.distributionForInstance(instance);
        int bestIndex = (int) index;

        Map<String, Double> probabilities = new LinkedHashMap<>();
        Attribute classAttr = structure.classAttribute();
        for (int i = 0; i < classAttr.numValues(); i++) {
            double prob = i < distribution.length ? distribution[i] : 0.0;
            probabilities.put(classAttr.value(i), prob);
        }

        double confidence = bestIndex >= 0 && bestIndex < distribution.length ? distribution[bestIndex] : 0.0;
        String label = classAttr.value(bestIndex);

        return new NewsPrediction(label, confidence, text, probabilities);
    }

    public void save(File file) throws Exception {
        ensureTrained();
        try (ObjectOutputStream out = new ObjectOutputStream(
                new GZIPOutputStream(new BufferedOutputStream(new FileOutputStream(file)))
        )) {
            out.writeUTF(BUNDLE_HEADER);
            out.writeObject(model);
            out.writeObject(structure);
        }
    }

    public void load(File file) throws Exception {
        if (tryLoadBundled(file)) {
            return;
        }
        // Backward compatibility with legacy two-file saves (*.model + *.model.structure).
        File structureFile = new File(file.getAbsolutePath() + ".structure");
        if (!structureFile.exists()) {
            throw new IllegalArgumentException(
                    "Model schema file missing (" + structureFile.getName()
                            + "). Re-save the model using the current version."
            );
        }
        model = (FilteredClassifier) SerializationHelper.read(file.getAbsolutePath());
        structure = (Instances) SerializationHelper.read(structureFile.getAbsolutePath());
        textAttribute = findTextAttribute(structure);
    }

    public boolean isTrained() {
        return model != null && structure != null && textAttribute != null;
    }

    public List<String> getClassLabels() {
        if (!isTrained()) {
            return List.of();
        }
        Attribute classAttr = structure.classAttribute();
        List<String> labels = new ArrayList<>(classAttr.numValues());
        for (int i = 0; i < classAttr.numValues(); i++) {
            labels.add(classAttr.value(i));
        }
        return labels;
    }

    private boolean tryLoadBundled(File file) {
        try (ObjectInputStream in = new ObjectInputStream(
                new GZIPInputStream(new BufferedInputStream(new FileInputStream(file)))
        )) {
            String header = in.readUTF();
            if (!BUNDLE_HEADER.equals(header)) {
                return false;
            }
            FilteredClassifier loadedModel = (FilteredClassifier) in.readObject();
            Instances loadedStructure = (Instances) in.readObject();
            Attribute loadedTextAttr = findTextAttribute(loadedStructure);
            this.model = loadedModel;
            this.structure = loadedStructure;
            this.textAttribute = loadedTextAttr;
            return true;
        } catch (Exception ignored) {
            return false;
        }
    }

    private FilteredClassifier createClassifier() {
        StringToWordVector filter = new StringToWordVector();
        filter.setLowerCaseTokens(true);
        filter.setWordsToKeep(5000);
        filter.setMinTermFreq(1);
        filter.setIDFTransform(true);
        filter.setTFTransform(true);
        filter.setStopwordsHandler(new weka.core.stopwords.Rainbow());

        RandomForest forest = new RandomForest();
        forest.setNumIterations(200);
        forest.setNumExecutionSlots(Math.max(1, Runtime.getRuntime().availableProcessors() - 1));

        FilteredClassifier classifier = new FilteredClassifier();
        classifier.setFilter(filter);
        classifier.setClassifier(forest);
        return classifier;
    }

    private void validateDataset(Instances data) {
        if (data == null || data.numInstances() < 2) {
            throw new IllegalArgumentException("At least 2 records are required to train or evaluate.");
        }
        if (data.classIndex() < 0 || !data.classAttribute().isNominal()) {
            throw new IllegalArgumentException("Dataset must have a nominal class attribute.");
        }
        Set<String> populated = new LinkedHashSet<>();
        for (int i = 0; i < data.numInstances(); i++) {
            Instance inst = data.instance(i);
            if (!inst.classIsMissing()) {
                populated.add(inst.stringValue(data.classAttribute()));
            }
        }
        if (populated.size() < 2) {
            String only = populated.isEmpty() ? "none" : populated.iterator().next();
            throw new IllegalArgumentException(
                    "At least 2 distinct class labels are required (found only: " + only
                            + "). Load or add another file with a different label."
            );
        }
    }

    private void ensureTrained() {
        if (!isTrained()) {
            throw new IllegalStateException("Train or load a model first.");
        }
    }

    private Attribute findTextAttribute(Instances data) {
        for (int i = 0; i < data.numAttributes(); i++) {
            if (data.attribute(i).isString()) {
                return data.attribute(i);
            }
        }
        for (int i = 0; i < data.numAttributes(); i++) {
            if (i != data.classIndex()) {
                return data.attribute(i);
            }
        }
        throw new IllegalArgumentException("Text attribute not found.");
    }
}
