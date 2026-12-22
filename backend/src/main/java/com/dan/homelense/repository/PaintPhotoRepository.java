package com.dan.homelense.repository;
import com.dan.homelense.entity.PaintPhoto;
import com.dan.homelense.dto.PaintPhotoInfo;
import org.springframework.data.jpa.repository.*;
import java.util.List;
import java.util.Optional;

public interface PaintPhotoRepository extends JpaRepository<PaintPhoto, Long> {
    @Query("select new com.dan.homelense.dto.PaintPhotoInfo(p.id, p.paintId, p.fileName) from PaintPhoto p where p.paintId in (select a.id from Paint a where a.houseId = ?1) order by p.id")
    List<PaintPhotoInfo> findMetadataForHouse(long houseId);
    Optional<PaintPhoto> findByIdAndPaintId(long id, long paintId);
    long countByPaintId(long paintId);
}
