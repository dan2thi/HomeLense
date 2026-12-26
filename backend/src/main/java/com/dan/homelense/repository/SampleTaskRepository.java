package com.dan.homelense.repository;

import com.dan.homelense.entity.SampleTask;
import com.dan.homelense.entity.ReferenceList;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

public interface SampleTaskRepository extends JpaRepository<SampleTask, Long> {
    List<SampleTask> findByTaskListOrderByTitleAscIdAsc(ReferenceList taskList);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<SampleTask> findForUpdateByIdAndTaskList(long id, ReferenceList taskList);
}
