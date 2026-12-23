package com.dan.homelense.repository;

import com.dan.homelense.dto.GroupIconInfo;
import com.dan.homelense.entity.GroupIcon;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface GroupIconRepository extends JpaRepository<GroupIcon, Long> {
    List<GroupIconInfo> findByHouseIdOrderById(long houseId);
    Optional<GroupIcon> findByIdAndHouseId(long id, long houseId);

    @Query("""
            select a.groupName from Appliance a where a.houseId = ?1
            union all
            select t.groupName from Chore t where t.houseId = ?1 and t.applianceId is null
            """)
    List<String> findGroupNames(long houseId);
}
