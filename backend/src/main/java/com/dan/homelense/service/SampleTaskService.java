package com.dan.homelense.service;

import com.dan.homelense.dto.SampleTaskRequest;
import com.dan.homelense.entity.SampleTask;
import java.util.List;

public interface SampleTaskService {
    List<SampleTask> list();
    void save(SampleTaskRequest input);
    void delete(long id, Long revision);
}
