package com.est.grademanagement.repository;

import com.est.grademanagement.entity.GradePeriod;
import com.est.grademanagement.enums.GradePeriodType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface GradePeriodRepository extends JpaRepository<GradePeriod, Long> {

    Optional<GradePeriod> findBySemesterIdAndType(Long semesterId, GradePeriodType type);

    @Query("""
            SELECT gp FROM GradePeriod gp
            WHERE gp.semester.id = :semesterId
            AND gp.type = :type
            AND gp.isLocked = false
            AND gp.openDate <= :now
            AND gp.closeDate >= :now
            """)
    Optional<GradePeriod> findOpenPeriod(Long semesterId, GradePeriodType type, LocalDateTime now);

    @Query("SELECT p FROM GradePeriod p JOIN FETCH p.semester WHERE p.isLocked = false")
    List<GradePeriod> findUnlockedWithSemester();

    @Query("""
            SELECT p FROM GradePeriod p JOIN FETCH p.semester
            WHERE p.isLocked = false AND p.openDate <= :now AND p.closeDate >= :now
            """)
    List<GradePeriod> findActiveWithSemester(LocalDateTime now);

    List<GradePeriod> findBySemesterId(Long semesterId);

    boolean existsByIsLockedTrue();

    @Modifying(clearAutomatically = true)
    @Query("DELETE FROM GradePeriod gp WHERE gp.semester.id IN (SELECT s.id FROM Semester s WHERE s.academicYear.id = :yearId)")
    void deleteAllByAcademicYearId(@Param("yearId") Long yearId);
}
