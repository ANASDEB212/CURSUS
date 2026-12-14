package com.est.grademanagement.repository;

import com.est.grademanagement.entity.Claim;
import com.est.grademanagement.enums.ClaimStatus;
import com.est.grademanagement.enums.ClaimType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ClaimRepository extends JpaRepository<Claim, Long> {
    List<Claim> findByStudentId(Long studentId);
    List<Claim> findByModuleId(Long moduleId);
    List<Claim> findBySemesterId(Long semesterId);
    List<Claim> findByStatus(ClaimStatus status);
    @Query("SELECT c.type FROM Claim c WHERE c.student.id = :studentId AND c.module.id = :moduleId")
    List<ClaimType> findTypesByStudentAndModule(@Param("studentId") Long studentId,
                                               @Param("moduleId") Long moduleId);

    long countByStatus(ClaimStatus status);
    List<Claim> findByClaimPeriodId(Long claimPeriodId);


    @Query("SELECT c FROM Claim c WHERE c.module.id IN :moduleIds AND c.status = :status")
    List<Claim> findByModuleIdInAndStatus(@Param("moduleIds") List<Long> moduleIds,
                                          @Param("status") ClaimStatus status);

    @Modifying(clearAutomatically = true)
    @Query("DELETE FROM Claim c WHERE c.semester.id IN (SELECT s.id FROM Semester s WHERE s.academicYear.id = :yearId)")
    void deleteAllByAcademicYearId(@Param("yearId") Long yearId);
}
