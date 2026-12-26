package com.dan.homelense.controller;
import com.dan.homelense.dto.*;
import com.dan.homelense.service.UtilityBillService;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.http.ResponseEntity;
import java.io.IOException;

@RestController
@RequestMapping("/api/utility")
public class UtilityBillController {
    private final UtilityBillService service;
    public UtilityBillController(UtilityBillService service) { this.service=service; }
    @PostMapping("/preview")
    public UtilityBillInput preview(@RequestParam long houseId, @RequestParam MultipartFile file) throws IOException {
        return service.preview(houseId,Attachments.upload(file));
    }
    @PostMapping
    public void save(@RequestParam long houseId,@RequestParam long rev,
                     @ModelAttribute UtilityBillInput input,@RequestParam(required=false) MultipartFile file) throws IOException {
        service.save(houseId,rev,input,file==null?null:new NamedUpload(file.getOriginalFilename(),Attachments.upload(file)));
    }
    @PostMapping("/{id}/delete")
    public void delete(@RequestParam long houseId,@RequestParam long rev,@PathVariable long id) {
        service.delete(houseId,rev,id);
    }
    @GetMapping("/{id}/file")
    public ResponseEntity<byte[]> file(@RequestParam long houseId, @PathVariable long id,
                                        @RequestParam(required = false) Integer previewPage) {
        return Attachments.serve(service.download(houseId, id), previewPage);
    }
}
