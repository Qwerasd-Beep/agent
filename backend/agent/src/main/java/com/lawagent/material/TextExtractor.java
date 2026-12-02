package com.lawagent.material;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.poi.xwpf.extractor.XWPFWordExtractor;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.springframework.stereotype.Component;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;

@Component
public class TextExtractor {

    private static final int MAX_EXTRACTED_CHARS = 120_000;

    public String extract(Path path, String contentType, String fileName) {
        try {
            String text;
            if ("application/pdf".equalsIgnoreCase(contentType) || fileName.toLowerCase().endsWith(".pdf")) {
                try (PDDocument document = Loader.loadPDF(path.toFile())) {
                    text = new PDFTextStripper().getText(document);
                }
            } else {
                try (InputStream input = Files.newInputStream(path);
                     XWPFDocument document = new XWPFDocument(input);
                     XWPFWordExtractor extractor = new XWPFWordExtractor(document)) {
                    text = extractor.getText();
                }
            }
            String normalized = text == null ? "" : text.replace("\u0000", "").trim();
            return normalized.length() > MAX_EXTRACTED_CHARS
                    ? normalized.substring(0, MAX_EXTRACTED_CHARS)
                    : normalized;
        } catch (Exception exception) {
            return "";
        }
    }
}
