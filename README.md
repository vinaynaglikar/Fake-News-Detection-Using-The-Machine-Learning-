# Fake News Classifier

A Java desktop workbench using Weka, TF-IDF (`StringToWordVector`), and Random Forest for text classification across multiple dataset formats.

## Features

- Multi-format dataset import (`.arff`, `.xrff`, `.csv`, `.tsv`, `.json`, `.jsonl`, `.xlsx`, `.txt`, `.docx`, and auto-detected delimited files)
- Multi-file upload and merging (append separate class files such as `fake.csv` + `real.csv` with per-file fixed labels or mapped columns)
- Automatic text and class column detection with interactive column mapping and preview
- Single-article import from `.txt`, `.md`, `.docx`, `.csv`, `.json`, or `.arff` files
- TF-IDF text vectorization with Rainbow stop-word filtering and 200-tree Random Forest classification
- 10-fold cross-validation evaluation (Accuracy, Precision, Recall, F1 score)
- Single-file bundled model persistence (with backward compatibility for legacy `.model` + `.structure` files)
- Non-blocking Swing UI with background `SwingWorker` tasks

## Dataset formats

Upload either labeled tabular files or separate per-class files:

- **ARFF / XRFF**: Any file with a string text attribute and nominal class attribute
- **CSV / TSV**: Comma, tab, semicolon, or pipe-delimited tables (quoted multiline fields supported)
- **JSON / JSONL**: Arrays of objects, wrapped objects (`{"data": [...]}` / `{"articles": [...]}`), or newline-delimited JSON
- **Excel (`.xlsx`)**: First worksheet with header row or positional columns
- **Plain text (`.txt`, `.md`)**: One record per line, or delimited rows; assign a fixed label on import if unlabeled

## Run

Install Java 17+ and Maven.

```bash
mvn clean compile
mvn exec:java
```
