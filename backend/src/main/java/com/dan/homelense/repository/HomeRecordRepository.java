package com.dan.homelense.repository;

import com.dan.homelense.entity.HomeRecord;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import java.util.List;
import java.util.Optional;

public interface HomeRecordRepository extends JpaRepository<HomeRecord, Long> {
    @Modifying
    @Query("delete from HomeRecord rowData where rowData.houseId = ?1")
    void deleteForHouse(long houseId);

    Optional<HomeRecord> findByIdAndHouseId(long id, long houseId);
    List<HomeRecord> findByHouseIdOrderByRecordedDescIdDesc(long houseId);
}
