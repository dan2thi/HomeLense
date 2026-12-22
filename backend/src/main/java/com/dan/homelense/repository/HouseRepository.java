package com.dan.homelense.repository;

import com.dan.homelense.entity.House;
import org.springframework.data.jpa.repository.JpaRepository;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import java.util.List;
import java.util.Optional;

public interface HouseRepository extends JpaRepository<House, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<House> findForUpdateById(long id);

    @Lock(LockModeType.PESSIMISTIC_READ)
    Optional<House> findForReadById(long id);

    @Lock(LockModeType.PESSIMISTIC_READ)
    List<House> findByConfiguredTrueOrderById();
}
