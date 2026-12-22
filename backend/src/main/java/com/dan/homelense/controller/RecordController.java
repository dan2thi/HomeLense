package com.dan.homelense.controller;

import com.dan.homelense.service.RecordService;
import com.dan.homelense.dto.RecordRequest;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.http.ResponseEntity;
import java.io.IOException;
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
                     @RequestParam(required = false) MultipartFile file) throws IOException {
        service.save(houseId, rev, input, Attachments.upload(file));
    }

    @GetMapping("/record/{id}/file")
    public ResponseEntity<byte[]> download(@RequestParam(defaultValue = "1") long houseId,
                                           @PathVariable long id) {
        return Attachments.download(service.download(houseId, id));
    }
}
