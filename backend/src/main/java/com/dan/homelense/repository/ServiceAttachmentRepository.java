package com.dan.homelense.repository;

import com.dan.homelense.dto.ServiceAttachmentInfo;
import com.dan.homelense.entity.ServiceAttachment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import java.util.List;
import java.util.Optional;

public interface ServiceAttachmentRepository extends JpaRepository<ServiceAttachment, Long> {
    Optional<ServiceAttachment> findByIdAndEntryId(long id, long entryId);

    @Query("select new com.dan.homelense.dto.ServiceAttachmentInfo(a.id, a.entryId, a.fileName) "
            + "from ServiceAttachment a where a.entryId in "
            + "(select e.id from ServiceEntry e where e.houseId = ?1) order by a.id")
    List<ServiceAttachmentInfo> findMetadataForHouse(long houseId);
}
