package com.dan.homelense.repository;
import com.dan.homelense.entity.RoomColor;
import org.springframework.data.jpa.repository.*;
import java.util.List;

public interface RoomColorRepository extends JpaRepository<RoomColor, Long> {
    @Query("select c from RoomColor c where c.roomId in (select r.id from PaintRoom r where r.houseId = ?1) order by c.sortOrder, c.id")
    List<RoomColor> findForHouse(long houseId);
    @Modifying @Query("delete from RoomColor c where c.roomId = ?1")
    void deleteForRoom(long roomId);
    boolean existsByPaintId(long paintId);
}
