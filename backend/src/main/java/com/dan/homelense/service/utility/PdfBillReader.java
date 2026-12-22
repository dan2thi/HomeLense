package com.dan.homelense.service.utility;

import com.dan.homelense.dto.Upload;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.stereotype.Component;
import java.io.IOException;

@Component
public class PdfBillReader {
    public static final int MAX_BYTES = 5 * 1024 * 1024;
    public PDDocument open(Upload upload) throws IOException {
        if (upload == null || upload.content() == null || upload.content().length < 5 ||
                upload.content().length > MAX_BYTES || !java.util.Arrays.equals(
                    java.util.Arrays.copyOf(upload.content(),5), new byte[]{'%', 'P', 'D', 'F', '-'}))
            throw new IllegalArgumentException("Choose a valid PDF bill up to 5 MB.");
        PDDocument doc = Loader.loadPDF(upload.content());
        if (doc.isEncrypted() || doc.getNumberOfPages() < 1 || doc.getNumberOfPages() > 20) {
            doc.close();
            throw new IllegalArgumentException("Choose an unlocked PDF bill with 1 to 20 pages.");
        }
        return doc;
    }
    public String text(Upload upload) throws IOException {
        try (var doc = open(upload)) {
            PDFTextStripper reader = new PDFTextStripper();
            reader.setSortByPosition(true);
            String text = reader.getText(doc);
            if (text.isBlank()) throw new IllegalArgumentException("No readable PDF text. Enter the bill manually.");
            if (text.length() > 200_000) throw new IllegalArgumentException("Bill has too much text. Enter the bill manually.");
            return text;
        }
    }
}
