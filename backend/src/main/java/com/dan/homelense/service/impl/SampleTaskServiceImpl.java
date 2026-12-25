package com.dan.homelense.service.impl;

import com.dan.homelense.dto.SampleTaskRequest;
import com.dan.homelense.entity.SampleTask;
import com.dan.homelense.repository.SampleTaskRepository;
import com.dan.homelense.service.SampleTaskService;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@Transactional
public class SampleTaskServiceImpl implements SampleTaskService {
    private final SampleTaskRepository tasks;

    public SampleTaskServiceImpl(SampleTaskRepository tasks) {
        this.tasks = tasks;
    }

    @Override
    @Transactional(readOnly = true)
    public List<SampleTask> list() {
        return tasks.findAllByOrderByTitleAscIdAsc();
    }

    @Override
    public void save(SampleTaskRequest input) {
        SampleTask task = input.id() == null ? new SampleTask() : forChange(input.id(), input.revision());
        task.title = Rules.name(input.title());
        if (input.intervalCount() != null || input.unitName() != null) {
            Rules.frequency(input.intervalCount(), input.unitName());
        }
        task.intervalCount = input.intervalCount();
        task.unitName = input.unitName();
        String text = input.notesFormat() == null && input.notes() != null ? input.notes().strip() : input.notes();
        var notes = FormattedNotes.validate(text, input.notesFormat());
        task.notes = notes.text();
        task.notesFormat = notes.format();
        tasks.save(task);
    }

    @Override
    public void delete(long id, Long revision) {
        tasks.delete(forChange(id, revision));
    }

    private SampleTask forChange(long id, Long revision) {
        Rules.check(revision != null && revision >= 0, "A sample task revision is required.");
        SampleTask task = tasks.findForUpdateById(id).orElseThrow(Rules::missing);
        if (task.revision != revision) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Refresh to see the latest data.");
        }
        return task;
    }
}
