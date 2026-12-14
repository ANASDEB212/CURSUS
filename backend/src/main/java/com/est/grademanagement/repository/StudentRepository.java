package com.est.grademanagement.repository;

import com.est.grademanagement.entity.Student;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface StudentRepository extends JpaRepository<Student, Long> {
    Optional<Student> findByCne(String cne);
    Optional<Student> findByUserId(Long userId);
    List<Student> findByGroupId(Long groupId);
    List<Student> findByAcademicYearId(Long academicYearId);
    boolean existsByGroupId(Long groupId);
    long countByGroupId(Long groupId);

    @Query("""
            SELECT COUNT(s) FROM Student s
            WHERE s.group.id = :groupId
            AND NOT EXISTS (
                SELECT g FROM Grade g
                WHERE g.student.id = s.id
                AND g.module.id = :moduleId
                AND g.nfFinal IS NOT NULL
            )
            """)
    long countStudentsWithoutGradeForModule(@Param("groupId") Long groupId,
                                            @Param("moduleId") Long moduleId);
    boolean existsByCne(String cne);
    boolean existsByCin(String cin);
    boolean existsByPhone(String phone);
    boolean existsByCinAndIdNot(String cin, Long id);
    boolean existsByPhoneAndIdNot(String phone, Long id);

    @Query("SELECT s FROM Student s WHERE s.group.department.id = :departmentId")
    List<Student> findByDepartmentId(Long departmentId);

    @Query("""
            SELECT s FROM Student s
            WHERE s.group.department.id = :departmentId
            AND s.academicYear.id = :academicYearId
            """)
    List<Student> findByDepartmentIdAndAcademicYearId(Long departmentId, Long academicYearId);

    @Query("SELECT DISTINCT s FROM Student s WHERE s.academicYear.id = :yearId OR (s.group IS NOT NULL AND s.group.academicYear.id = :yearId)")
    List<Student> findAllStudentsByAcademicYearId(@Param("yearId") Long yearId);

    @Query("SELECT s.user.id FROM Student s WHERE s.academicYear.id = :yearId")
    List<Long> findUserIdsByAcademicYearId(@Param("yearId") Long yearId);

    @Query("SELECT s.user.id FROM Student s WHERE s.group.id IN (SELECT g.id FROM StudentGroup g WHERE g.academicYear.id = :yearId)")
    List<Long> findUserIdsByGroupAcademicYearId(@Param("yearId") Long yearId);

    @Modifying(clearAutomatically = true)
    @Query("DELETE FROM Student s WHERE s.academicYear.id = :yearId")
    void deleteAllByAcademicYearId(@Param("yearId") Long yearId);

    @Modifying(clearAutomatically = true)
    @Query("DELETE FROM Student s WHERE s.group.id IN (SELECT g.id FROM StudentGroup g WHERE g.academicYear.id = :yearId)")
    void deleteAllByGroupAcademicYearId(@Param("yearId") Long yearId);
}
