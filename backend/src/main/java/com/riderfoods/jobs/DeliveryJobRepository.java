package com.riderfoods.jobs;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface DeliveryJobRepository extends JpaRepository<DeliveryJobRecord, String> {
    List<DeliveryJobRecord> findByStatusOrderByReceivedAtDesc(String status);

    List<DeliveryJobRecord> findAllByOrderByReceivedAtDesc();

    List<DeliveryJobRecord> findByAssignedRiderIdAndStatusOrderByReceivedAtDesc(String riderId, String status);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select job from DeliveryJobRecord job where job.id = :id")
    Optional<DeliveryJobRecord> findByIdForUpdate(@Param("id") String id);
}
