package com.dan.homelense.controller;

import com.dan.homelense.service.HomeService;
import com.dan.homelense.dto.Profile;
import com.dan.homelense.dto.AreaRename;
import com.dan.homelense.dto.HomeSnapshot;
import java.util.List;
import java.util.Map;
import org.springframework.web.bind.annotation.*;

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

    @PostMapping("/home/area/rename")
    public void renameArea(@RequestParam long houseId, @RequestParam long rev, @RequestBody AreaRename request) {
        service.renameArea(houseId, rev, request);
    }

    @PostMapping("/home")
    public void update(@RequestParam(defaultValue = "1") long houseId,
                       @RequestParam long rev, @RequestBody Profile profile) {
        service.update(houseId, rev, profile);
    }
}
