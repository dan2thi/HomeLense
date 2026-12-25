package com.dan.homelense.repository;

import com.dan.homelense.entity.Appliance;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import java.util.List;
import java.util.Optional;

public interface ApplianceRepository extends JpaRepository<Appliance, Long> {
    @Modifying
    @Query("delete from Appliance rowData where rowData.houseId = ?1")
    void deleteForHouse(long houseId);

    Optional<Appliance> findByIdAndHouseId(long id, long houseId);
    boolean existsByHouseIdAndGroupNameIgnoreCase(long houseId, String groupName);
    List<Appliance> findByHouseIdOrderByName(long houseId);
}
