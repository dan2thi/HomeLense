package com.dan.homelense.repository;

import com.dan.homelense.entity.Chore;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import java.util.List;
import java.util.Optional;

public interface ChoreRepository extends JpaRepository<Chore, Long> {
    @Modifying
    @Query("delete from Chore rowData where rowData.houseId = ?1")
    void deleteForHouse(long houseId);

    Optional<Chore> findByIdAndHouseId(long id, long houseId);
    boolean existsByHouseIdAndGroupNameIgnoreCase(long houseId, String groupName);
    List<Chore> findByHouseIdAndApplianceId(long houseId, long applianceId);
    List<Chore> findByHouseIdOrderByDueAscTitleAsc(long houseId);
}
