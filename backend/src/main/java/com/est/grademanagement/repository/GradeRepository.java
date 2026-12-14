package com.est.grademanagement.repository;

import com.est.grademanagement.entity.Grade;
import com.est.grademanagement.enums.GradeStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface GradeRepository extends JpaRepository<Grade, Long> {

    Optional<Grade> findByStudentIdAndModuleId(Long studentId, Long moduleId);

    @Query("SELECT g.module.semester.id FROM Grade g WHERE g.id = :gradeId")
    Optional<Long> findSemesterIdByGradeId(@Param("gradeId") Long gradeId);

    List<Grade> findByStudentId(Long studentId);

    List<Grade> findByModuleId(Long moduleId);

    @Query("""
            SELECT g FROM Grade g
            WHERE g.student.id = :studentId
            AND g.module.semester.id = :semesterId
            """)
    List<Grade> findByStudentIdAndSemesterId(Long studentId, Long semesterId);

    @Query("""
            SELECT g FROM Grade g
            WHERE g.module.semester.id = :semesterId
            AND g.status = :status
            """)
    List<Grade> findBySemesterIdAndStatus(Long semesterId, GradeStatus status);

    boolean existsByStudentIdAndModuleId(Long studentId, Long moduleId);

    @Query("SELECT COUNT(g) > 0 FROM Grade g WHERE g.module.id = :moduleId AND g.student.group.id = :groupId")
    boolean existsByModuleIdAndGroupId(@Param("moduleId") Long moduleId, @Param("groupId") Long groupId);

    @Query("SELECT COUNT(g) FROM Grade g WHERE g.module.id = :moduleId AND g.student.group.id = :groupId")
    long countByModuleIdAndGroupId(@Param("moduleId") Long moduleId, @Param("groupId") Long groupId);

    @Query("SELECT g FROM Grade g WHERE g.module.id = :moduleId AND g.student.group.id = :groupId")
    List<Grade> findByModuleIdAndGroupId(@Param("moduleId") Long moduleId, @Param("groupId") Long groupId);

    @Modifying(clearAutomatically = true)
    @Query("DELETE FROM Grade g WHERE g.module.id = :moduleId AND g.student.group.id = :groupId")
    int deleteByModuleIdAndGroupId(@Param("moduleId") Long moduleId, @Param("groupId") Long groupId);

    @Modifying(clearAutomatically = true)
    @Query("DELETE FROM Grade g WHERE g.module.id IN (SELECT m.id FROM Module m WHERE m.semester.id IN (SELECT s.id FROM Semester s WHERE s.academicYear.id = :yearId))")
    void deleteAllByAcademicYearId(@Param("yearId") Long yearId);

    @Query("SELECT g FROM Grade g WHERE g.student.group.id = :groupId")
    List<Grade> findByGroupId(@Param("groupId") Long groupId);

    @Query("SELECT g FROM Grade g WHERE g.module.semester.id = :semesterId")
    List<Grade> findAllBySemesterId(Long semesterId);

    @Query("SELECT g FROM Grade g WHERE g.module.department.id = :departmentId")
    List<Grade> findAllByDepartmentId(Long departmentId);

    @Query("""
            SELECT g FROM Grade g
            WHERE g.module.semester.id = :semesterId
            AND g.student.group.id = :groupId
            """)
    List<Grade> findBySemesterIdAndGroupId(Long semesterId, Long groupId);
}
