package com.dan.homelense.repository;

import com.dan.homelense.entity.ServiceEntry;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import java.util.List;
import java.util.Optional;

public interface ServiceEntryRepository extends JpaRepository<ServiceEntry, Long> {
    @Modifying
    @Query("delete from ServiceEntry rowData where rowData.houseId = ?1")
    void deleteForHouse(long houseId);

    Optional<ServiceEntry> findByIdAndHouseId(long id, long houseId);
    boolean existsByHouseIdAndTaskId(long houseId, long taskId);
    List<ServiceEntry> findByHouseIdOrderByDoneDescIdDesc(long houseId);
}
