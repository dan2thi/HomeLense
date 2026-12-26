package com.dan.homelense.controller;

import com.dan.homelense.service.RecordService;
import com.dan.homelense.dto.RecordRequest;
import com.dan.homelense.dto.NamedUpload;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.http.ResponseEntity;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
public class RecordController {
    private final RecordService service;

    public RecordController(RecordService service) {
        this.service = service;
    }

    @PostMapping("/record")
    public void save(@RequestParam(defaultValue = "1") long houseId, @RequestParam long rev,
                     @ModelAttribute RecordRequest input,
                     @RequestParam(required = false) MultipartFile file,
                     @RequestParam(required = false) List<MultipartFile> attachments) throws IOException {
        var uploads = new ArrayList<NamedUpload>();
        if (attachments != null) {
            for (MultipartFile attachment : attachments) {
                uploads.add(new NamedUpload(attachment.getOriginalFilename(), Attachments.upload(attachment)));
            }
        }
        service.save(houseId, rev, input, Attachments.upload(file), uploads);
    }

    @GetMapping("/record/{id}/file")
    public ResponseEntity<byte[]> download(@RequestParam(defaultValue = "1") long houseId,
                                           @PathVariable long id, @RequestParam(required = false) Integer previewPage) {
        return Attachments.serve(service.download(houseId, id), previewPage);
    }

    @GetMapping("/record/{id}/file/{attachmentId}")
    public ResponseEntity<byte[]> downloadAttachment(@RequestParam long houseId, @PathVariable long id,
                                                       @PathVariable long attachmentId,
                                                       @RequestParam(required = false) Integer previewPage) {
        return Attachments.serve(service.downloadAttachment(houseId, id, attachmentId), previewPage);
    }
}
