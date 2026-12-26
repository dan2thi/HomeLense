package com.dan.homelense.controller;

import com.dan.homelense.dto.Attachment;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import javax.imageio.ImageIO;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.rendering.PDFRenderer;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.server.ResponseStatusException;

final class AttachmentPreview {
    private static final int MAX_PAGE_EDGE = 1800;

    private AttachmentPreview() {}

    static ResponseEntity<byte[]> render(Attachment file, int page) {
        if (page < 1) throw invalidPage();
        byte[] bytes = file.content();
        if (startsWith(bytes, 137, 80, 78, 71, 13, 10, 26, 10)) {
            return image(bytes, MediaType.IMAGE_PNG, page);
        }
        if (startsWith(bytes, 255, 216, 255)) {
            return image(bytes, MediaType.IMAGE_JPEG, page);
        }
        String header = new String(bytes, 0, Math.min(bytes.length, 1024), StandardCharsets.ISO_8859_1);
        if (header.contains("%PDF-")) return pdf(bytes, page);
        throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT, "This file could not be previewed.");
    }

    private static ResponseEntity<byte[]> image(byte[] bytes, MediaType type, int page) {
        if (page != 1) throw invalidPage();
        return response(bytes, type, 1);
    }

    private static ResponseEntity<byte[]> pdf(byte[] bytes, int page) {
        try (var document = Loader.loadPDF(bytes)) {
            int pages = document.getNumberOfPages();
            if (page > pages) throw invalidPage();
            var box = document.getPage(page - 1).getCropBox();
            float edge = Math.max(box.getWidth(), box.getHeight());
            if (!Float.isFinite(edge) || edge <= 0) {
                throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT, "This PDF page could not be previewed.");
            }
            var renderer = new PDFRenderer(document);
            renderer.setSubsamplingAllowed(true);
            var output = new ByteArrayOutputStream();
            var image = renderer.renderImage(page - 1, Math.min(2, MAX_PAGE_EDGE / edge));
            try {
                ImageIO.write(image, "png", output);
                return response(output.toByteArray(), MediaType.IMAGE_PNG, pages);
            } finally {
                image.flush();
            }
        } catch (IOException | IllegalArgumentException e) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT, "This PDF could not be previewed.");
        }
    }

    private static ResponseEntity<byte[]> response(byte[] bytes, MediaType type, int pages) {
        return ResponseEntity.ok().contentType(type)
                .header("X-Preview-Pages", Integer.toString(pages))
                .body(bytes);
    }

    private static boolean startsWith(byte[] bytes, int... signature) {
        if (bytes.length < signature.length) return false;
        for (int i = 0; i < signature.length; i++) {
            if (Byte.toUnsignedInt(bytes[i]) != signature[i]) return false;
        }
        return true;
    }

    private static ResponseStatusException invalidPage() {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, "Choose a page within this file.");
    }
}
