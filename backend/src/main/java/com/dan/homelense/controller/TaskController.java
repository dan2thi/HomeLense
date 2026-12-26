package com.dan.homelense.controller;

import com.dan.homelense.service.TaskService;
import com.dan.homelense.dto.TaskRequest;
import com.dan.homelense.dto.Completion;
import com.dan.homelense.dto.NamedUpload;
import java.util.ArrayList;
import java.util.List;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.http.ResponseEntity;
import java.io.IOException;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
public class TaskController {
    private final TaskService service;

    public TaskController(TaskService service) {
        this.service = service;
    }

    @PostMapping("/task")
    public void save(@RequestParam(defaultValue = "1") long houseId,
                     @RequestParam long rev, @RequestBody TaskRequest input) {
        service.save(houseId, rev, input);
    }

    @PostMapping("/task/{id}/delete")
    public void delete(@RequestParam long houseId, @RequestParam long rev, @PathVariable long id) {
        service.delete(houseId, rev, id);
    }

    @PostMapping("/complete/{id}")
    public void complete(@RequestParam(defaultValue = "1") long houseId, @RequestParam long rev,
                         @PathVariable long id, @ModelAttribute Completion completion,
                         @RequestParam(required = false) MultipartFile file,
                         @RequestParam(required = false) List<MultipartFile> attachments) throws IOException {
        var uploads = new ArrayList<NamedUpload>();
        if (attachments != null) {
            for (MultipartFile attachment : attachments) {
                uploads.add(new NamedUpload(attachment.getOriginalFilename(), Attachments.upload(attachment)));
            }
        }
        service.completeWithAttachments(houseId, rev, id, completion, Attachments.upload(file), uploads);
    }

    @PostMapping("/undo/{id}")
    public void undo(@RequestParam(defaultValue = "1") long houseId,
                     @RequestParam long rev, @PathVariable long id) {
        service.undo(houseId, rev, id);
    }

    @GetMapping("/files/{id}")
    public ResponseEntity<byte[]> file(@RequestParam(defaultValue = "1") long houseId,
                                       @PathVariable long id, @RequestParam(required = false) Integer previewPage) {
        return Attachments.serve(service.file(houseId, id), previewPage);
    }

    @GetMapping("/files/{entryId}/{attachmentId}")
    public ResponseEntity<byte[]> attachment(@RequestParam(defaultValue = "1") long houseId,
                                             @PathVariable long entryId, @PathVariable long attachmentId,
                                             @RequestParam(required = false) Integer previewPage) {
        return Attachments.serve(service.attachment(houseId, entryId, attachmentId), previewPage);
    }
}
