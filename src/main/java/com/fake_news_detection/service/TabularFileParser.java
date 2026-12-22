package com.fake_news_detection.service;

import com.fake_news_detection.model.ParsedTable;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;
import weka.core.Attribute;
import weka.core.Instance;
import weka.core.Instances;
import weka.core.converters.ConverterUtils.DataSource;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * Pure-Java parser for ARFF, XRFF, CSV, TSV, JSON, JSONL, XLSX, DOCX, and TXT datasets.
 */
public class TabularFileParser {

    private static final Set<String> TEXT_HINTS = Set.of(
            "text", "article", "content", "body", "news", "headline",
            "title", "statement", "claim", "message", "summary", "description"
    );

    private static final Set<String> LABEL_HINTS = Set.of(
            "class", "label", "target", "verdict", "category", "fake",
            "is_fake", "isfake", "truth", "status", "rating", "sentiment", "output"
    );

    public ParsedTable parse(File file) throws Exception {
        if (file == null || !file.exists() || !file.isFile()) {
            throw new IllegalArgumentException("File does not exist: " + file);
        }

        String ext = extensionOf(file.getName());
        return switch (ext) {
            case "arff", "xrff" -> parseWekaFile(file, ext.toUpperCase(Locale.ROOT));
            case "csv" -> parseDelimited(file, ',', "CSV");
            case "tsv" -> parseDelimited(file, '\t', "TSV");
            case "json" -> parseJson(file);
            case "jsonl", "ndjson" -> parseJsonLines(file);
            case "xlsx" -> parseXlsx(file);
            case "docx" -> parseDocx(file);
            case "txt", "md", "log" -> parseTextFile(file);
            default -> parseAutoDetect(file);
        };
    }

    public String extractPlainText(File file) throws Exception {
        String ext = extensionOf(file.getName());
        if ("docx".equals(ext)) {
            return readDocxText(file);
        }
        if ("xlsx".equals(ext) || "csv".equals(ext) || "tsv".equals(ext)
                || "json".equals(ext) || "jsonl".equals(ext) || "ndjson".equals(ext)
                || "arff".equals(ext) || "xrff".equals(ext)) {
            ParsedTable table = parse(file);
            int textCol = Math.max(0, table.suggestedTextColumn());
            StringBuilder sb = new StringBuilder();
            for (List<String> row : table.rows()) {
                if (textCol < row.size()) {
                    String cell = row.get(textCol).trim();
                    if (!cell.isEmpty()) {
                        if (!sb.isEmpty()) {
                            sb.append("\n\n");
                        }
                        sb.append(cell);
                    }
                }
            }
            return sb.toString();
        }
        return stripBom(Files.readString(file.toPath(), StandardCharsets.UTF_8)).trim();
    }

    private ParsedTable parseAutoDetect(File file) throws Exception {
        String raw = stripBom(Files.readString(file.toPath(), StandardCharsets.UTF_8));
        String trimmed = raw.trim();
        if (trimmed.isEmpty()) {
            throw new IllegalArgumentException("File is empty: " + file.getName());
        }
        if (trimmed.startsWith("@relation") || trimmed.startsWith("@RELATION")) {
            return parseWekaFile(file, "ARFF");
        }
        if (trimmed.startsWith("{") || trimmed.startsWith("[")) {
            try {
                return parseJsonContent(file, trimmed);
            } catch (Exception ignored) {
                return parseJsonLinesContent(file, raw);
            }
        }
        char detectedDelimiter = detectDelimiter(raw);
        if (detectedDelimiter != '\0') {
            return parseDelimitedContent(file, raw, detectedDelimiter, "Delimited");
        }
        return parseTextContent(file, raw, "Text");
    }

    private ParsedTable parseWekaFile(File file, String format) throws Exception {
        Instances data = new DataSource(file.getAbsolutePath()).getDataSet();
        if (data.numAttributes() == 0 || data.numInstances() == 0) {
            throw new IllegalArgumentException("Dataset has no attributes or records: " + file.getName());
        }

        List<String> headers = new ArrayList<>(data.numAttributes());
        for (int i = 0; i < data.numAttributes(); i++) {
            headers.add(data.attribute(i).name());
        }

        List<List<String>> rows = new ArrayList<>(data.numInstances());
        for (int r = 0; r < data.numInstances(); r++) {
            Instance inst = data.instance(r);
            List<String> row = new ArrayList<>(data.numAttributes());
            for (int c = 0; c < data.numAttributes(); c++) {
                if (inst.isMissing(c)) {
                    row.add("");
                } else {
                    Attribute attr = data.attribute(c);
                    if (attr.isString() || attr.isNominal()) {
                        row.add(inst.stringValue(c));
                    } else {
                        row.add(Double.toString(inst.value(c)));
                    }
                }
            }
            rows.add(row);
        }

        int textCol = -1;
        for (int i = 0; i < data.numAttributes(); i++) {
            if (data.attribute(i).isString()) {
                textCol = i;
                break;
            }
        }
        int labelCol = data.classIndex() >= 0 ? data.classIndex() : -1;
        if (labelCol < 0 && data.numAttributes() >= 2 && data.attribute(data.numAttributes() - 1).isNominal()) {
            labelCol = data.numAttributes() - 1;
        }
        return buildTableWithSuggestions(file, format, headers, rows, textCol, labelCol);
    }

    private ParsedTable parseDelimited(File file, char defaultDelimiter, String format) throws IOException {
        String content = stripBom(Files.readString(file.toPath(), StandardCharsets.UTF_8));
        char delimiter = defaultDelimiter;
        if (defaultDelimiter == ',') {
            char sniffed = detectDelimiter(content);
            if (sniffed != '\0') {
                delimiter = sniffed;
            }
        }
        return parseDelimitedContent(file, content, delimiter, format);
    }

    private ParsedTable parseDelimitedContent(File file, String content, char delimiter, String format) {
        List<List<String>> rawRows = parseCsvRecords(content, delimiter);
        if (rawRows.isEmpty()) {
            throw new IllegalArgumentException("No rows found in " + file.getName());
        }

        List<String> firstRow = rawRows.get(0);
        boolean firstIsHeader = looksLikeHeader(firstRow, rawRows.size() > 1 ? rawRows.get(1) : null);

        List<String> headers;
        int startIndex;
        if (firstIsHeader) {
            headers = normalizeHeaders(firstRow);
            startIndex = 1;
        } else {
            headers = new ArrayList<>(firstRow.size());
            for (int i = 0; i < firstRow.size(); i++) {
                headers.add("column_" + (i + 1));
            }
            startIndex = 0;
        }

        int colCount = headers.size();
        List<List<String>> rows = new ArrayList<>();
        for (int i = startIndex; i < rawRows.size(); i++) {
            List<String> row = rawRows.get(i);
            if (isAllBlank(row)) {
                continue;
            }
            List<String> normalized = new ArrayList<>(colCount);
            for (int c = 0; c < colCount; c++) {
                normalized.add(c < row.size() ? row.get(c).trim() : "");
            }
            rows.add(normalized);
        }

        if (rows.isEmpty()) {
            throw new IllegalArgumentException("No data rows found in " + file.getName());
        }
        return buildTableWithSuggestions(file, format, headers, rows, -1, -1);
    }

    private ParsedTable parseJson(File file) throws IOException {
        String content = stripBom(Files.readString(file.toPath(), StandardCharsets.UTF_8)).trim();
        if (content.isEmpty()) {
            throw new IllegalArgumentException("JSON file is empty: " + file.getName());
        }
        try {
            return parseJsonContent(file, content);
        } catch (IllegalArgumentException ex) {
            // Fall back to JSON Lines if someone saved NDJSON with a .json extension.
            return parseJsonLinesContent(file, content);
        }
    }

    private ParsedTable parseJsonLines(File file) throws IOException {
        String content = stripBom(Files.readString(file.toPath(), StandardCharsets.UTF_8));
        return parseJsonLinesContent(file, content);
    }

    private ParsedTable parseJsonContent(File file, String content) {
        Object parsed = new SimpleJsonParser(content).parseValue();
        List<?> records = extractRecordList(parsed);
        if (records == null || records.isEmpty()) {
            throw new IllegalArgumentException("No JSON records found in " + file.getName());
        }
        return rowsFromObjects(file, "JSON", records);
    }

    private ParsedTable parseJsonLinesContent(File file, String content) {
        List<Object> records = new ArrayList<>();
        String[] lines = content.split("\\R");
        for (String line : lines) {
            String trimmed = line.trim();
            if (trimmed.isEmpty()) {
                continue;
            }
            records.add(new SimpleJsonParser(trimmed).parseValue());
        }
        if (records.isEmpty()) {
            throw new IllegalArgumentException("No JSONL records found in " + file.getName());
        }
        return rowsFromObjects(file, "JSONL", records);
    }

    @SuppressWarnings("unchecked")
    private List<?> extractRecordList(Object root) {
        if (root instanceof List<?> list) {
            return list;
        }
        if (root instanceof Map<?, ?> map) {
            for (String key : List.of("data", "articles", "records", "rows", "items", "news")) {
                Object candidate = map.get(key);
                if (candidate instanceof List<?> list) {
                    return list;
                }
            }
            for (Object value : map.values()) {
                if (value instanceof List<?> list && !list.isEmpty()) {
                    return list;
                }
            }
            return List.of(map);
        }
        return Collections.emptyList();
    }

    @SuppressWarnings("unchecked")
    private ParsedTable rowsFromObjects(File file, String format, List<?> records) {
        LinkedHashSet<String> keySet = new LinkedHashSet<>();
        List<Map<String, Object>> objects = new ArrayList<>();

        for (Object item : records) {
            if (item instanceof Map<?, ?> map) {
                Map<String, Object> typed = new LinkedHashMap<>();
                for (Map.Entry<?, ?> entry : map.entrySet()) {
                    String key = String.valueOf(entry.getKey());
                    keySet.add(key);
                    typed.put(key, entry.getValue());
                }
                objects.add(typed);
            } else if (item instanceof List<?> list) {
                Map<String, Object> typed = new LinkedHashMap<>();
                for (int i = 0; i < list.size(); i++) {
                    String key = "column_" + (i + 1);
                    keySet.add(key);
                    typed.put(key, list.get(i));
                }
                objects.add(typed);
            }
        }

        if (objects.isEmpty() || keySet.isEmpty()) {
            throw new IllegalArgumentException("Unsupported JSON structure in " + file.getName());
        }

        List<String> headers = new ArrayList<>(keySet);
        List<List<String>> rows = new ArrayList<>(objects.size());
        for (Map<String, Object> obj : objects) {
            List<String> row = new ArrayList<>(headers.size());
            for (String header : headers) {
                row.add(stringifyJsonValue(obj.get(header)));
            }
            if (!isAllBlank(row)) {
                rows.add(row);
            }
        }
        return buildTableWithSuggestions(file, format, headers, rows, -1, -1);
    }

    private ParsedTable parseXlsx(File file) throws Exception {
        try (ZipFile zip = new ZipFile(file)) {
            List<String> sharedStrings = readSharedStrings(zip);
            String sheetPath = resolveFirstSheetPath(zip);
            ZipEntry sheetEntry = zip.getEntry(sheetPath);
            if (sheetEntry == null) {
                throw new IllegalArgumentException("No worksheet found inside " + file.getName());
            }

            Document doc = parseXml(zip.getInputStream(sheetEntry));
            NodeList rowNodes = doc.getElementsByTagName("row");
            List<List<String>> rawRows = new ArrayList<>();
            int maxCols = 0;

            for (int i = 0; i < rowNodes.getLength(); i++) {
                Element rowEl = (Element) rowNodes.item(i);
                NodeList cellNodes = rowEl.getElementsByTagName("c");
                Map<Integer, String> cellsByCol = new LinkedHashMap<>();
                int fallbackCol = 0;

                for (int c = 0; c < cellNodes.getLength(); c++) {
                    Element cellEl = (Element) cellNodes.item(c);
                    String ref = cellEl.getAttribute("r");
                    int colIndex = ref != null && !ref.isEmpty() ? columnIndexFromRef(ref) : fallbackCol;
                    fallbackCol = colIndex + 1;
                    maxCols = Math.max(maxCols, colIndex + 1);
                    cellsByCol.put(colIndex, readXlsxCellValue(cellEl, sharedStrings));
                }

                if (!cellsByCol.isEmpty()) {
                    List<String> row = new ArrayList<>(Collections.nCopies(maxCols, ""));
                    for (Map.Entry<Integer, String> entry : cellsByCol.entrySet()) {
                        while (row.size() <= entry.getKey()) {
                            row.add("");
                        }
                        row.set(entry.getKey(), entry.getValue().trim());
                    }
                    if (!isAllBlank(row)) {
                        rawRows.add(row);
                    }
                }
            }

            if (rawRows.isEmpty()) {
                throw new IllegalArgumentException("Worksheet is empty: " + file.getName());
            }

            List<String> firstRow = rawRows.get(0);
            boolean firstIsHeader = looksLikeHeader(firstRow, rawRows.size() > 1 ? rawRows.get(1) : null);
            List<String> headers = new ArrayList<>(maxCols);
            int startRow = firstIsHeader ? 1 : 0;
            for (int c = 0; c < maxCols; c++) {
                String candidate = firstIsHeader && c < firstRow.size() ? firstRow.get(c).trim() : "";
                headers.add(candidate.isEmpty() ? "column_" + (c + 1) : candidate);
            }
            headers = normalizeHeaders(headers);

            List<List<String>> rows = new ArrayList<>();
            for (int r = startRow; r < rawRows.size(); r++) {
                List<String> src = rawRows.get(r);
                List<String> padded = new ArrayList<>(maxCols);
                for (int c = 0; c < maxCols; c++) {
                    padded.add(c < src.size() ? src.get(c) : "");
                }
                if (!isAllBlank(padded)) {
                    rows.add(padded);
                }
            }
            if (rows.isEmpty()) {
                throw new IllegalArgumentException("No data rows found in " + file.getName());
            }
            return buildTableWithSuggestions(file, "XLSX", headers, rows, -1, -1);
        }
    }

    private ParsedTable parseDocx(File file) throws Exception {
        String text = readDocxText(file);
        if (text.isBlank()) {
            throw new IllegalArgumentException("Document is empty: " + file.getName());
        }
        return parseTextContent(file, text, "DOCX");
    }

    private String readDocxText(File file) throws Exception {
        try (ZipFile zip = new ZipFile(file)) {
            ZipEntry entry = zip.getEntry("word/document.xml");
            if (entry == null) {
                throw new IllegalArgumentException("Invalid DOCX archive: " + file.getName());
            }
            Document doc = parseXml(zip.getInputStream(entry));
            NodeList paragraphs = doc.getElementsByTagName("w:p");
            if (paragraphs.getLength() == 0) {
                paragraphs = doc.getElementsByTagName("p");
            }
            StringBuilder out = new StringBuilder();
            for (int i = 0; i < paragraphs.getLength(); i++) {
                String line = paragraphs.item(i).getTextContent().trim();
                if (!line.isEmpty()) {
                    if (!out.isEmpty()) {
                        out.append('\n');
                    }
                    out.append(line);
                }
            }
            return out.toString();
        }
    }

    private ParsedTable parseTextFile(File file) throws IOException {
        String content = stripBom(Files.readString(file.toPath(), StandardCharsets.UTF_8));
        char detected = detectDelimiter(content);
        if (detected == '\t' || detected == '|') {
            return parseDelimitedContent(file, content, detected, "Text");
        }
        return parseTextContent(file, content, "Text");
    }

    private ParsedTable parseTextContent(File file, String content, String format) {
        List<List<String>> rows = new ArrayList<>();
        String[] lines = content.split("\\R");
        for (String line : lines) {
            String trimmed = line.trim();
            if (!trimmed.isEmpty()) {
                rows.add(List.of(trimmed));
            }
        }
        if (rows.isEmpty()) {
            throw new IllegalArgumentException("File has no readable text lines: " + file.getName());
        }
        return buildTableWithSuggestions(file, format, List.of("text"), rows, 0, -1);
    }

    private ParsedTable buildTableWithSuggestions(
            File file,
            String format,
            List<String> headers,
            List<List<String>> rows,
            int explicitTextCol,
            int explicitLabelCol
    ) {
        int colCount = headers.size();
        int labelCol = explicitLabelCol;
        if (labelCol < 0 && colCount >= 2) {
            labelCol = detectLabelColumn(headers, rows);
        }

        int textCol = explicitTextCol;
        if (textCol < 0) {
            textCol = detectTextColumn(headers, rows, labelCol);
        }

        return new ParsedTable(file, format, headers, rows, textCol, labelCol);
    }

    private int detectLabelColumn(List<String> headers, List<List<String>> rows) {
        for (int c = 0; c < headers.size(); c++) {
            String normalized = headers.get(c).trim().toLowerCase(Locale.ROOT);
            if (LABEL_HINTS.contains(normalized)) {
                return c;
            }
        }

        int sampleLimit = Math.min(rows.size(), 500);
        int bestCol = -1;
        double bestScore = -1.0;

        for (int c = headers.size() - 1; c >= 0; c--) {
            Set<String> distinct = new LinkedHashSet<>();
            double totalLen = 0.0;
            int nonEmpty = 0;
            for (int r = 0; r < sampleLimit; r++) {
                String val = rows.get(r).get(c).trim();
                if (!val.isEmpty()) {
                    distinct.add(val.toLowerCase(Locale.ROOT));
                    totalLen += val.length();
                    nonEmpty++;
                }
            }
            if (nonEmpty == 0) {
                continue;
            }
            double avgLen = totalLen / nonEmpty;
            if (distinct.size() >= 2 && distinct.size() <= 15 && avgLen <= 32.0) {
                double score = (c == headers.size() - 1 ? 2.0 : 1.0) / Math.max(1.0, avgLen);
                if (score > bestScore) {
                    bestScore = score;
                    bestCol = c;
                }
            }
        }
        return bestCol;
    }

    private int detectTextColumn(List<String> headers, List<List<String>> rows, int labelCol) {
        for (int c = 0; c < headers.size(); c++) {
            if (c == labelCol) {
                continue;
            }
            String normalized = headers.get(c).trim().toLowerCase(Locale.ROOT);
            if (TEXT_HINTS.contains(normalized)) {
                // Prefer "text"/"article"/"content" over "title" if both exist
                if (normalized.equals("title") || normalized.equals("headline")) {
                    continue;
                }
                return c;
            }
        }

        int sampleLimit = Math.min(rows.size(), 250);
        int bestCol = 0;
        double maxAvgLen = -1.0;
        for (int c = 0; c < headers.size(); c++) {
            if (c == labelCol) {
                continue;
            }
            double sum = 0.0;
            for (int r = 0; r < sampleLimit; r++) {
                sum += rows.get(r).get(c).length();
            }
            double avg = sampleLimit > 0 ? sum / sampleLimit : 0.0;
            if (avg > maxAvgLen) {
                maxAvgLen = avg;
                bestCol = c;
            }
        }
        return bestCol;
    }

    private List<List<String>> parseCsvRecords(String content, char delimiter) {
        List<List<String>> records = new ArrayList<>();
        List<String> currentRow = new ArrayList<>();
        StringBuilder field = new StringBuilder();
        boolean inQuotes = false;

        int len = content.length();
        for (int i = 0; i < len; i++) {
            char ch = content.charAt(i);
            if (inQuotes) {
                if (ch == '"') {
                    if (i + 1 < len && content.charAt(i + 1) == '"') {
                        field.append('"');
                        i++;
                    } else {
                        inQuotes = false;
                    }
                } else {
                    field.append(ch);
                }
            } else {
                if (ch == '"') {
                    inQuotes = true;
                } else if (ch == delimiter) {
                    currentRow.add(field.toString());
                    field.setLength(0);
                } else if (ch == '\r') {
                    if (i + 1 < len && content.charAt(i + 1) == '\n') {
                        i++;
                    }
                    currentRow.add(field.toString());
                    field.setLength(0);
                    records.add(currentRow);
                    currentRow = new ArrayList<>();
                } else if (ch == '\n') {
                    currentRow.add(field.toString());
                    field.setLength(0);
                    records.add(currentRow);
                    currentRow = new ArrayList<>();
                } else {
                    field.append(ch);
                }
            }
        }

        if (field.length() > 0 || !currentRow.isEmpty()) {
            currentRow.add(field.toString());
            records.add(currentRow);
        }
        return records;
    }

    private char detectDelimiter(String content) {
        List<String> sampleLines = new ArrayList<>();
        String[] lines = content.split("\\R", 12);
        for (String line : lines) {
            if (!line.trim().isEmpty()) {
                sampleLines.add(line);
            }
            if (sampleLines.size() >= 8) {
                break;
            }
        }
        if (sampleLines.isEmpty()) {
            return '\0';
        }

        char[] candidates = {',', '\t', ';', '|'};
        char best = '\0';
        int bestScore = 0;

        for (char d : candidates) {
            int firstCount = countOutsideQuotes(sampleLines.get(0), d);
            if (firstCount <= 0) {
                continue;
            }
            boolean consistent = true;
            for (int i = 1; i < sampleLines.size(); i++) {
                int count = countOutsideQuotes(sampleLines.get(i), d);
                if (count != firstCount && sampleLines.size() <= 3) {
                    consistent = false;
                }
            }
            int score = firstCount * (consistent ? 10 : 1);
            if (score > bestScore) {
                bestScore = score;
                best = d;
            }
        }
        return best;
    }

    private int countOutsideQuotes(String line, char delimiter) {
        boolean inQuotes = false;
        int count = 0;
        for (int i = 0; i < line.length(); i++) {
            char ch = line.charAt(i);
            if (ch == '"') {
                inQuotes = !inQuotes;
            } else if (!inQuotes && ch == delimiter) {
                count++;
            }
        }
        return count;
    }

    private boolean looksLikeHeader(List<String> firstRow, List<String> secondRow) {
        if (secondRow == null) {
            return false;
        }
        for (String cell : firstRow) {
            String norm = cell.trim().toLowerCase(Locale.ROOT);
            if (TEXT_HINTS.contains(norm) || LABEL_HINTS.contains(norm) || norm.equals("id")) {
                return true;
            }
        }
        double firstAvg = firstRow.stream().mapToInt(s -> s.trim().length()).average().orElse(0);
        double secondAvg = secondRow.stream().mapToInt(s -> s.trim().length()).average().orElse(0);
        return firstRow.size() >= 2 && firstAvg <= 24 && secondAvg > firstAvg * 1.5;
    }

    private List<String> normalizeHeaders(List<String> rawHeaders) {
        List<String> result = new ArrayList<>(rawHeaders.size());
        Set<String> seen = new LinkedHashSet<>();
        for (int i = 0; i < rawHeaders.size(); i++) {
            String base = rawHeaders.get(i).trim();
            if (base.isEmpty()) {
                base = "column_" + (i + 1);
            }
            String candidate = base;
            int suffix = 2;
            while (!seen.add(candidate)) {
                candidate = base + "_" + suffix++;
            }
            result.add(candidate);
        }
        return result;
    }

    private boolean isAllBlank(List<String> row) {
        for (String cell : row) {
            if (cell != null && !cell.isBlank()) {
                return false;
            }
        }
        return true;
    }

    private List<String> readSharedStrings(ZipFile zip) throws Exception {
        ZipEntry entry = zip.getEntry("xl/sharedStrings.xml");
        if (entry == null) {
            return Collections.emptyList();
        }
        Document doc = parseXml(zip.getInputStream(entry));
        NodeList siNodes = doc.getElementsByTagName("si");
        List<String> strings = new ArrayList<>(siNodes.getLength());
        for (int i = 0; i < siNodes.getLength(); i++) {
            strings.add(siNodes.item(i).getTextContent());
        }
        return strings;
    }

    private String resolveFirstSheetPath(ZipFile zip) throws Exception {
        ZipEntry rels = zip.getEntry("xl/_rels/workbook.xml.rels");
        if (rels != null) {
            Document doc = parseXml(zip.getInputStream(rels));
            NodeList list = doc.getElementsByTagName("Relationship");
            for (int i = 0; i < list.getLength(); i++) {
                Element el = (Element) list.item(i);
                String type = el.getAttribute("Type");
                String target = el.getAttribute("Target");
                if (type.endsWith("/worksheet") && !target.isEmpty()) {
                    String normalized = target.startsWith("/") ? target.substring(1) : "xl/" + target;
                    if (zip.getEntry(normalized) != null) {
                        return normalized;
                    }
                }
            }
        }
        return "xl/worksheets/sheet1.xml";
    }

    private String readXlsxCellValue(Element cellEl, List<String> sharedStrings) {
        String type = cellEl.getAttribute("t");
        if ("inlineStr".equals(type)) {
            NodeList isNodes = cellEl.getElementsByTagName("is");
            if (isNodes.getLength() > 0) {
                return isNodes.item(0).getTextContent();
            }
        }
        NodeList vNodes = cellEl.getElementsByTagName("v");
        if (vNodes.getLength() == 0) {
            return "";
        }
        String raw = vNodes.item(0).getTextContent();
        if ("s".equals(type)) {
            try {
                int idx = Integer.parseInt(raw.trim());
                return idx >= 0 && idx < sharedStrings.size() ? sharedStrings.get(idx) : "";
            } catch (NumberFormatException ignored) {
                return raw;
            }
        }
        if ("b".equals(type)) {
            return "1".equals(raw.trim()) ? "true" : "false";
        }
        return raw;
    }

    private int columnIndexFromRef(String ref) {
        int col = 0;
        for (int i = 0; i < ref.length(); i++) {
            char ch = ref.charAt(i);
            if (Character.isLetter(ch)) {
                col = col * 26 + (Character.toUpperCase(ch) - 'A' + 1);
            } else {
                break;
            }
        }
        return Math.max(0, col - 1);
    }

    private Document parseXml(InputStream stream) throws Exception {
        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
        factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
        factory.setExpandEntityReferences(false);
        return factory.newDocumentBuilder().parse(stream);
    }

    private String stringifyJsonValue(Object value) {
        if (value == null) {
            return "";
        }
        if (value instanceof String s) {
            return s.trim();
        }
        if (value instanceof Number || value instanceof Boolean) {
            return String.valueOf(value);
        }
        if (value instanceof List<?> list) {
            StringBuilder sb = new StringBuilder();
            for (Object item : list) {
                String str = stringifyJsonValue(item);
                if (!str.isEmpty()) {
                    if (!sb.isEmpty()) {
                        sb.append(' ');
                    }
                    sb.append(str);
                }
            }
            return sb.toString();
        }
        if (value instanceof Map<?, ?> map) {
            StringBuilder sb = new StringBuilder();
            for (Object item : map.values()) {
                String str = stringifyJsonValue(item);
                if (!str.isEmpty()) {
                    if (!sb.isEmpty()) {
                        sb.append(' ');
                    }
                    sb.append(str);
                }
            }
            return sb.toString();
        }
        return String.valueOf(value).trim();
    }

    private String stripBom(String text) {
        if (text != null && !text.isEmpty() && text.charAt(0) == '\uFEFF') {
            return text.substring(1);
        }
        return text;
    }

    private String extensionOf(String name) {
        int dot = name.lastIndexOf('.');
        if (dot < 0 || dot == name.length() - 1) {
            return "";
        }
        return name.substring(dot + 1).toLowerCase(Locale.ROOT);
    }

    /**
     * Minimal recursive-descent JSON parser with zero external dependencies.
     */
    private static final class SimpleJsonParser {
        private final String src;
        private int pos;

        SimpleJsonParser(String src) {
            this.src = src;
        }

        Object parseValue() {
            skipWhitespace();
            if (pos >= src.length()) {
                throw new IllegalArgumentException("Unexpected end of JSON input.");
            }
            char ch = src.charAt(pos);
            return switch (ch) {
                case '{' -> parseObject();
                case '[' -> parseArray();
                case '"' -> parseString();
                case 't', 'f' -> parseBoolean();
                case 'n' -> parseNull();
                default -> parseNumber();
            };
        }

        private Map<String, Object> parseObject() {
            expect('{');
            Map<String, Object> map = new LinkedHashMap<>();
            skipWhitespace();
            if (peek('}')) {
                pos++;
                return map;
            }
            while (true) {
                skipWhitespace();
                String key = parseString();
                skipWhitespace();
                expect(':');
                Object val = parseValue();
                map.put(key, val);
                skipWhitespace();
                if (peek(',')) {
                    pos++;
                } else if (peek('}')) {
                    pos++;
                    break;
                } else {
                    throw new IllegalArgumentException("Malformed JSON object at position " + pos);
                }
            }
            return map;
        }

        private List<Object> parseArray() {
            expect('[');
            List<Object> list = new ArrayList<>();
            skipWhitespace();
            if (peek(']')) {
                pos++;
                return list;
            }
            while (true) {
                list.add(parseValue());
                skipWhitespace();
                if (peek(',')) {
                    pos++;
                } else if (peek(']')) {
                    pos++;
                    break;
                } else {
                    throw new IllegalArgumentException("Malformed JSON array at position " + pos);
                }
            }
            return list;
        }

        private String parseString() {
            expect('"');
            StringBuilder sb = new StringBuilder();
            while (pos < src.length()) {
                char ch = src.charAt(pos++);
                if (ch == '"') {
                    return sb.toString();
                }
                if (ch == '\\') {
                    if (pos >= src.length()) {
                        throw new IllegalArgumentException("Unterminated JSON escape at position " + pos);
                    }
                    char esc = src.charAt(pos++);
                    switch (esc) {
                        case '"', '\\', '/' -> sb.append(esc);
                        case 'b' -> sb.append('\b');
                        case 'f' -> sb.append('\f');
                        case 'n' -> sb.append('\n');
                        case 'r' -> sb.append('\r');
                        case 't' -> sb.append('\t');
                        case 'u' -> {
                            if (pos + 4 > src.length()) {
                                throw new IllegalArgumentException("Invalid unicode escape at position " + pos);
                            }
                            sb.append((char) Integer.parseInt(src.substring(pos, pos + 4), 16));
                            pos += 4;
                        }
                        default -> sb.append(esc);
                    }
                } else {
                    sb.append(ch);
                }
            }
            throw new IllegalArgumentException("Unterminated JSON string.");
        }

        private Boolean parseBoolean() {
            if (src.startsWith("true", pos)) {
                pos += 4;
                return Boolean.TRUE;
            }
            if (src.startsWith("false", pos)) {
                pos += 5;
                return Boolean.FALSE;
            }
            throw new IllegalArgumentException("Invalid boolean at position " + pos);
        }

        private Object parseNull() {
            if (src.startsWith("null", pos)) {
                pos += 4;
                return null;
            }
            throw new IllegalArgumentException("Invalid null literal at position " + pos);
        }

        private String parseNumber() {
            int start = pos;
            while (pos < src.length()) {
                char ch = src.charAt(pos);
                if (Character.isDigit(ch) || ch == '-' || ch == '+' || ch == '.' || ch == 'e' || ch == 'E') {
                    pos++;
                } else {
                    break;
                }
            }
            if (pos == start) {
                throw new IllegalArgumentException("Unexpected character '" + src.charAt(pos) + "' at position " + pos);
            }
            return src.substring(start, pos);
        }

        private void skipWhitespace() {
            while (pos < src.length() && Character.isWhitespace(src.charAt(pos))) {
                pos++;
            }
        }

        private void expect(char expected) {
            skipWhitespace();
            if (pos >= src.length() || src.charAt(pos) != expected) {
                throw new IllegalArgumentException("Expected '" + expected + "' at position " + pos);
            }
            pos++;
        }

        private boolean peek(char ch) {
            return pos < src.length() && src.charAt(pos) == ch;
        }
    }
}
