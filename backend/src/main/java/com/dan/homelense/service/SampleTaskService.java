package com.dan.homelense.service;

import com.dan.homelense.dto.SampleTaskRequest;
import com.dan.homelense.entity.SampleTask;
import com.dan.homelense.entity.ReferenceList;
import java.util.List;

public interface SampleTaskService {
    List<SampleTask> list(ReferenceList taskList);
    void save(ReferenceList taskList, SampleTaskRequest input);
    void delete(ReferenceList taskList, long id, Long revision);
}
