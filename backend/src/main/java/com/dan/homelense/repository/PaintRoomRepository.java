package com.dan.homelense.repository;
import com.dan.homelense.entity.PaintRoom;
import org.springframework.data.jpa.repository.*;
import java.util.List;
import java.util.Optional;

public interface PaintRoomRepository extends JpaRepository<PaintRoom, Long> {
    Optional<PaintRoom> findByIdAndHouseId(long id, long houseId);
    List<PaintRoom> findByHouseIdOrderById(long houseId);
    @Modifying @Query("delete from PaintRoom p where p.houseId = ?1")
    void deleteForHouse(long houseId);
}
