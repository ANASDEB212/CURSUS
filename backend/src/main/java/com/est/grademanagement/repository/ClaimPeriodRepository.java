package com.est.grademanagement.repository;

import com.est.grademanagement.entity.ClaimPeriod;
import com.est.grademanagement.enums.GradePeriodType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ClaimPeriodRepository extends JpaRepository<ClaimPeriod, Long> {
    List<ClaimPeriod> findByIsActiveTrue();
    Optional<ClaimPeriod> findBySemesterIdAndIsActiveTrue(Long semesterId);
    Optional<ClaimPeriod> findBySemesterIdAndTypeAndIsActiveTrue(Long semesterId, GradePeriodType type);
    List<ClaimPeriod> findBySemesterId(Long semesterId);

    @Modifying(clearAutomatically = true)
    @Query("DELETE FROM ClaimPeriod cp WHERE cp.semester.id IN (SELECT s.id FROM Semester s WHERE s.academicYear.id = :yearId)")
    void deleteAllByAcademicYearId(@Param("yearId") Long yearId);
}
