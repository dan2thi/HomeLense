package com.dan.homelense.repository;

import com.dan.homelense.dto.RecordAttachmentInfo;
import com.dan.homelense.entity.RecordAttachment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import java.util.List;
import java.util.Optional;

public interface RecordAttachmentRepository extends JpaRepository<RecordAttachment, Long> {
    Optional<RecordAttachment> findByIdAndRecordId(long id, long recordId);
    long countByRecordId(long recordId);

    @Query("""
            select new com.dan.homelense.dto.RecordAttachmentInfo(a.id, a.recordId, a.fileName)
            from RecordAttachment a where a.recordId in
                (select r.id from HomeRecord r where r.houseId = ?1) order by a.id
            """)
    List<RecordAttachmentInfo> findMetadataForHouse(long houseId);
}
