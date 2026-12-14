package com.est.grademanagement.repository;

import com.est.grademanagement.entity.DeliberationPV;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface DeliberationPVRepository extends JpaRepository<DeliberationPV, Long> {
    Optional<DeliberationPV> findByDeliberationId(Long deliberationId);

    @Modifying(clearAutomatically = true)
    @Query("DELETE FROM DeliberationPV pv WHERE pv.deliberation.id = :deliberationId")
    void deleteByDeliberationId(@Param("deliberationId") Long deliberationId);

    @Modifying(clearAutomatically = true)
    @Query("DELETE FROM DeliberationPV pv WHERE pv.deliberation.id IN (SELECT d.id FROM Deliberation d WHERE d.semester.id = :semesterId)")
    void deleteAllBySemesterId(@Param("semesterId") Long semesterId);

    @Modifying(clearAutomatically = true)
    @Query("DELETE FROM DeliberationPV pv WHERE pv.deliberation.id IN (SELECT d.id FROM Deliberation d WHERE d.semester.id IN (SELECT s.id FROM Semester s WHERE s.academicYear.id = :yearId))")
    void deleteAllByAcademicYearId(@Param("yearId") Long yearId);
}
