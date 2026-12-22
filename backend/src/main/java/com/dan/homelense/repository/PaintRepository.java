package com.dan.homelense.repository;
import com.dan.homelense.entity.Paint;
import org.springframework.data.jpa.repository.*;
import java.util.List;
import java.util.Optional;

public interface PaintRepository extends JpaRepository<Paint, Long> {
    Optional<Paint> findByIdAndHouseId(long id, long houseId);
    List<Paint> findByHouseIdOrderById(long houseId);
    @Modifying @Query("delete from Paint p where p.houseId = ?1")
    void deleteForHouse(long houseId);
}
