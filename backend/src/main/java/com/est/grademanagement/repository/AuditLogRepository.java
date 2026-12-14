package com.est.grademanagement.repository;

import com.est.grademanagement.entity.AuditLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;

@Repository
public interface AuditLogRepository extends JpaRepository<AuditLog, Long> {
    List<AuditLog> findByEntityTypeAndEntityId(String entityType, Long entityId);
    List<AuditLog> findByPerformedById(Long userId);

    @Modifying
    @Query("UPDATE AuditLog a SET a.performedBy = null WHERE a.performedBy.id = :userId")
    void nullifyPerformedBy(@Param("userId") Long userId);

    @Modifying(clearAutomatically = true)
    @Query("UPDATE AuditLog a SET a.performedBy = null WHERE a.performedBy.id IN :userIds")
    void nullifyPerformedByIds(@Param("userIds") Collection<Long> userIds);
}
