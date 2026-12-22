package com.fake_news_detection.model;

import java.io.File;
import java.util.List;

/**
 * Intermediate tabular representation parsed from any supported dataset file.
 */
public record ParsedTable(
        File sourceFile,
        String format,
        List<String> headers,
        List<List<String>> rows,
        int suggestedTextColumn,
        int suggestedLabelColumn
) {
    public boolean hasLabelSuggestion() {
        return suggestedLabelColumn >= 0 && suggestedLabelColumn < headers.size();
    }
}
