package com.fake_news_detection.model;

import java.util.Map;

public record NewsPrediction(
        String label,
        double confidence,
        String text,
        Map<String, Double> classProbabilities
) {
}
