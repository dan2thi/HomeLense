package com.dan.homelense.controller;

import com.dan.homelense.service.HomeService;
import com.dan.homelense.dto.Profile;
import com.dan.homelense.dto.VehicleProfile;
import com.dan.homelense.dto.GroupRename;
import com.dan.homelense.dto.GroupDelete;
import com.dan.homelense.dto.HomeSnapshot;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api")
public class HomeController {
    private final HomeService service;

    public HomeController(HomeService service) {
        this.service = service;
    }

    @GetMapping("/homes")
    public List<HomeSnapshot> homes() {
        return service.homes();
    }

    @GetMapping("/state")
    public HomeSnapshot state(@RequestParam(defaultValue = "1") long houseId) {
        return service.state(houseId);
    }

    @DeleteMapping("/homes/{id}")
    @ResponseStatus(org.springframework.http.HttpStatus.NO_CONTENT)
    public void delete(@PathVariable long id, @RequestParam long rev) {
        service.delete(id, rev);
    }

    @PostMapping("/homes")
    public Map<String, Long> add(@RequestBody Profile profile) {
        return Map.of("id", service.add(profile));
    }

    @PostMapping("/vehicles")
    public Map<String, Long> addVehicle(@RequestBody VehicleProfile profile) {
        return Map.of("id", service.addVehicle(profile));
    }

    @PostMapping("/vehicle")
    public void updateVehicle(@RequestParam long houseId, @RequestParam long rev, @RequestBody VehicleProfile profile) {
        service.updateVehicle(houseId, rev, profile);
    }

    @PostMapping("/home/group/rename")
    public void renameGroup(@RequestParam long houseId, @RequestParam long rev, @RequestBody GroupRename request) {
        service.renameGroup(houseId, rev, request);
    }

    @PostMapping("/home/group/delete")
    public void deleteGroup(@RequestParam long houseId, @RequestParam long rev, @RequestBody GroupDelete request) {
        service.deleteGroup(houseId, rev, request);
    }

    @PostMapping("/home/group/icon")
    public void saveGroupIcon(@RequestParam long houseId, @RequestParam long rev,
                              @RequestParam String groupName, @RequestParam MultipartFile file) throws IOException {
        service.saveGroupIcon(houseId, rev, groupName, Attachments.upload(file));
    }

    @GetMapping(value = "/home/group/icon/{id}", produces = MediaType.IMAGE_PNG_VALUE)
    public byte[] groupIcon(@RequestParam long houseId, @PathVariable long id) {
        return service.groupIcon(houseId, id);
    }

    @PostMapping("/home")
    public void update(@RequestParam(defaultValue = "1") long houseId,
                       @RequestParam long rev, @RequestBody Profile profile) {
        service.update(houseId, rev, profile);
    }
}
