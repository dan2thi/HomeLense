package com.dan.homelense.repository;
import com.dan.homelense.entity.UtilityBill;
import org.springframework.data.jpa.repository.*;
import java.util.List;
import java.util.Optional;
import java.time.LocalDate;

public interface UtilityBillRepository extends JpaRepository<UtilityBill, Long> {
    Optional<UtilityBill> findByIdAndHouseId(long id, long houseId);
    List<UtilityBill> findByHouseIdOrderByPeriodEndDescIdDesc(long houseId);
    Optional<UtilityBill> findByHouseIdAndKindAndPeriodStartAndPeriodEnd(long houseId, String kind, LocalDate start, LocalDate end);
    @Modifying @Query("delete from UtilityBill b where b.houseId = ?1")
    void deleteForHouse(long houseId);
}
