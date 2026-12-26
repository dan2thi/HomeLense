package com.dan.homelense.controller;

import com.dan.homelense.dto.SampleTaskDeleteRequest;
import com.dan.homelense.dto.SampleTaskRequest;
import com.dan.homelense.entity.SampleTask;
import com.dan.homelense.entity.ReferenceList;
import com.dan.homelense.service.SampleTaskService;
import java.util.List;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/sample-tasks")
public class SampleTaskController {
    private final SampleTaskService service;

    public SampleTaskController(SampleTaskService service) {
        this.service = service;
    }

    @GetMapping
    public List<SampleTask> list(@RequestParam(defaultValue = "SAMPLE") ReferenceList list) {
        return service.list(list);
    }

    @PostMapping
    public void save(@RequestParam(defaultValue = "SAMPLE") ReferenceList list, @RequestBody SampleTaskRequest input) {
        service.save(list, input);
    }

    @PostMapping("/{id}/delete")
    public void delete(@RequestParam(defaultValue = "SAMPLE") ReferenceList list,
                       @PathVariable long id, @RequestBody SampleTaskDeleteRequest input) {
        service.delete(list, id, input.revision());
    }
}
