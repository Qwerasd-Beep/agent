package com.lawagent.document;

import com.itextpdf.kernel.font.PdfFont;
import com.itextpdf.kernel.font.PdfFontFactory;
import com.itextpdf.kernel.pdf.PdfDocument;
import com.itextpdf.kernel.pdf.PdfWriter;
import com.itextpdf.layout.Document;
import com.itextpdf.layout.element.Paragraph;
import com.lawagent.common.ApiException;
import com.lawagent.material.FileStorageService;
import org.apache.poi.xwpf.usermodel.ParagraphAlignment;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;
import org.apache.poi.xwpf.usermodel.XWPFRun;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

@Service
public class DocumentFileService {

    private final FileStorageService storageService;

    public DocumentFileService(FileStorageService storageService) {
        this.storageService = storageService;
    }

    public GeneratedPaths generate(UUID userId, UUID caseId, UUID documentId,
                                   String title, String content) {
        String base = Path.of(userId.toString(), caseId.toString(), "documents", documentId.toString()).toString();
        String docxRelative = base + ".docx";
        String pdfRelative = base + ".pdf";
        Path docx = storageService.safeResolve(docxRelative);
        Path pdf = storageService.safeResolve(pdfRelative);
        try {
            Files.createDirectories(docx.getParent());
            writeDocx(docx, title, content);
            writePdf(pdf, title, content);
            return new GeneratedPaths(docxRelative, pdfRelative);
        } catch (Exception exception) {
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "DOCUMENT_EXPORT_FAILED",
                    "文书文件生成失败");
        }
    }

    private void writeDocx(Path path, String title, String content) throws Exception {
        try (XWPFDocument document = new XWPFDocument();
             OutputStream output = Files.newOutputStream(path)) {
            XWPFParagraph titleParagraph = document.createParagraph();
            titleParagraph.setAlignment(ParagraphAlignment.CENTER);
            XWPFRun titleRun = titleParagraph.createRun();
            titleRun.setBold(true);
            titleRun.setFontSize(20);
            titleRun.setFontFamily("宋体");
            titleRun.setText(title);

            for (String section : content.split("\\R\\R+")) {
                if (section.isBlank()) {
                    continue;
                }
                XWPFParagraph paragraph = document.createParagraph();
                paragraph.setSpacingBetween(1.5);
                XWPFRun run = paragraph.createRun();
                run.setFontFamily("宋体");
                run.setFontSize(12);
                String[] lines = section.split("\\R");
                for (int index = 0; index < lines.length; index++) {
                    if (index > 0) {
                        run.addBreak();
                    }
                    run.setText(lines[index]);
                }
            }
            document.write(output);
        }
    }

    private void writePdf(Path path, String title, String content) throws Exception {
        try (PdfWriter writer = new PdfWriter(path.toString());
             PdfDocument pdf = new PdfDocument(writer);
             Document document = new Document(pdf)) {
            PdfFont font = PdfFontFactory.createFont("STSongStd-Light", "UniGB-UCS2-H");
            document.setFont(font);
            document.add(new Paragraph(title)
                    .setFont(font)
                    .setFontSize(20)
                    .setTextAlignment(com.itextpdf.layout.properties.TextAlignment.CENTER));
            document.add(new Paragraph(content).setFontSize(12).setMultipliedLeading(1.5f));
        }
    }

    public record GeneratedPaths(String docxPath, String pdfPath) {
    }
}
