package com.dan.homelense.repository;
import com.dan.homelense.entity.UtilityBillFile;
import org.springframework.data.jpa.repository.*;

public interface UtilityBillFileRepository extends JpaRepository<UtilityBillFile, Long> {
    @Query("select count(f) from UtilityBillFile f where f.fileHash = ?2 and f.id in (select b.id from UtilityBill b where b.houseId = ?1)")
    long countMatchingFile(long houseId, String hash);
}
