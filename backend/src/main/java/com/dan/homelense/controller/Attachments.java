package com.dan.homelense.controller;

import com.dan.homelense.dto.Attachment;
import com.dan.homelense.dto.Upload;
import java.io.IOException;
import java.util.Objects;
import org.springframework.http.*;
import org.springframework.web.multipart.MultipartFile;

final class Attachments {
    private Attachments() {}

    static Upload upload(MultipartFile file) throws IOException {
        if (file == null || file.isEmpty()) return null;
        return new Upload(Objects.toString(file.getContentType(), ""), file.getBytes());
    }

    static ResponseEntity<byte[]> download(Attachment file) {
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_OCTET_STREAM)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(file.name(), java.nio.charset.StandardCharsets.UTF_8).build().toString())
                .body(file.content());
    }

    static ResponseEntity<byte[]> serve(Attachment file, Integer previewPage) {
        return previewPage == null ? download(file) : AttachmentPreview.render(file, previewPage);
    }
}
