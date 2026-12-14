package com.est.grademanagement.repository;

import com.est.grademanagement.entity.Deliberation;
import com.est.grademanagement.enums.DeliberationStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface DeliberationRepository extends JpaRepository<Deliberation, Long> {
    Optional<Deliberation> findByStudentIdAndSemesterId(Long studentId, Long semesterId);
    List<Deliberation> findByStudentId(Long studentId);
    List<Deliberation> findBySemesterId(Long semesterId);
    boolean existsBySemesterId(Long semesterId);
    List<Deliberation> findBySemesterIdAndStatus(Long semesterId, DeliberationStatus status);

    @Query("""
            SELECT d FROM Deliberation d
            JOIN FETCH d.student s
            JOIN FETCH s.group g
            JOIN FETCH g.department
            WHERE d.semester.id = :semesterId
            """)
    List<Deliberation> findBySemesterIdWithStudentGroup(@Param("semesterId") Long semesterId);

    @Query("""
            SELECT d FROM Deliberation d
            JOIN FETCH d.student s
            JOIN FETCH s.group g
            JOIN FETCH g.department dept
            WHERE dept.id = :departmentId
            """)
    List<Deliberation> findByDepartmentId(@Param("departmentId") Long departmentId);

    @Modifying(clearAutomatically = true)
    @Query("DELETE FROM Deliberation d WHERE d.semester.id = :semesterId")
    void deleteBySemesterId(@Param("semesterId") Long semesterId);

    @Modifying(clearAutomatically = true)
    @Query("DELETE FROM Deliberation d WHERE d.semester.id IN (SELECT s.id FROM Semester s WHERE s.academicYear.id = :yearId)")
    void deleteAllByAcademicYearId(@Param("yearId") Long yearId);
}
