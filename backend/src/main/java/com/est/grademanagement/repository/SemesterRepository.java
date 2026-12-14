package com.est.grademanagement.repository;

import com.est.grademanagement.entity.Semester;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SemesterRepository extends JpaRepository<Semester, Long> {
    List<Semester> findByAcademicYearId(Long academicYearId);
    boolean existsByAcademicYearIdAndNumber(Long academicYearId, Integer number);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT s FROM Semester s WHERE s.id = :id")
    Optional<Semester> findByIdForUpdate(@Param("id") Long id);

    @Modifying(clearAutomatically = true)
    @Query("DELETE FROM Semester s WHERE s.academicYear.id = :yearId")
    void deleteAllByAcademicYearId(@Param("yearId") Long yearId);
}
