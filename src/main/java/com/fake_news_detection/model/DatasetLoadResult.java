package com.fake_news_detection.model;

import weka.core.Instances;

import java.util.List;
import java.util.Map;

/**
 * Summary of one or more dataset files loaded and merged into Weka Instances.
 */
public record DatasetLoadResult(
        Instances instances,
        List<String> fileNames,
        Map<String, Integer> classCounts,
        String textAttributeName,
        String classAttributeName
) {
    public int totalRecords() {
        return instances.numInstances();
    }

    public int distinctPopulatedClasses() {
        int count = 0;
        for (Integer value : classCounts.values()) {
            if (value != null && value > 0) {
                count++;
            }
        }
        return count;
    }
}
