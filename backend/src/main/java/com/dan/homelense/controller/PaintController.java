package com.dan.homelense.controller;

import com.dan.homelense.dto.*;
import com.dan.homelense.service.PaintService;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

@RestController
@RequestMapping("/api")
public class PaintController {
    private final PaintService service;
    public PaintController(PaintService service) { this.service = service; }

    @PostMapping("/paint-room")
    public void saveRoom(@RequestParam long houseId, @RequestParam long rev, @RequestBody PaintRoomRequest input) {
        service.saveRoom(houseId, rev, input);
    }
    @PostMapping("/paint")
    public void savePaint(@RequestParam long houseId, @RequestParam long rev, @ModelAttribute PaintRequest input,
                          @RequestParam(required = false) List<MultipartFile> photos) throws IOException {
        service.savePaint(houseId, rev, input, uploads(photos));
    }
    @PostMapping("/paint-room/{id}/colors")
    public void map(@RequestParam long houseId, @RequestParam long rev, @PathVariable long id,
                    @RequestBody List<RoomColorRequest> input) { service.mapColors(houseId, rev, id, input); }
    @PostMapping("/paint-room/{id}/delete")
    public void deleteRoom(@RequestParam long houseId, @RequestParam long rev, @PathVariable long id) {
        service.deleteRoom(houseId, rev, id);
    }
    @PostMapping("/paint/{id}/delete")
    public void deletePaint(@RequestParam long houseId, @RequestParam long rev, @PathVariable long id) {
        service.deletePaint(houseId, rev, id);
    }
    @PostMapping("/paint/{id}/photos")
    public void addPhotos(@RequestParam long houseId, @RequestParam long rev, @PathVariable long id,
                          @RequestParam List<MultipartFile> photos) throws IOException {
        service.addPhotos(houseId, rev, id, uploads(photos));
    }
    @PostMapping("/paint/{id}/photos/{photoId}/delete")
    public void deletePhoto(@RequestParam long houseId, @RequestParam long rev, @PathVariable long id,
                            @PathVariable long photoId) { service.deletePhoto(houseId, rev, id, photoId); }
    @GetMapping("/paint/{id}/photos/{photoId}")
    public ResponseEntity<byte[]> photo(@RequestParam long houseId, @PathVariable long id, @PathVariable long photoId) {
        var photo = service.photo(houseId, id, photoId);
        return ResponseEntity.ok().contentType(MediaType.parseMediaType(photo.mediaType)).body(photo.bytes);
    }
    private static List<NamedUpload> uploads(List<MultipartFile> photos) throws IOException {
        var result = new ArrayList<NamedUpload>();
        if (photos != null) for (var file : photos) result.add(new NamedUpload(file.getOriginalFilename(), Attachments.upload(file)));
        return result;
    }
}
