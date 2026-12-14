package com.est.grademanagement.repository;

import com.est.grademanagement.entity.TeacherModule;
import com.est.grademanagement.entity.TeacherModuleId;
import com.est.grademanagement.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface TeacherModuleRepository extends JpaRepository<TeacherModule, TeacherModuleId> {

    @Query("SELECT tm FROM TeacherModule tm WHERE tm.teacher.id = :teacherId")
    List<TeacherModule> findByTeacherId(Long teacherId);

    @Query("SELECT tm FROM TeacherModule tm WHERE tm.module.id = :moduleId")
    List<TeacherModule> findByModuleId(Long moduleId);

    @Query("SELECT tm FROM TeacherModule tm WHERE tm.teacher.id = :teacherId AND tm.module.id = :moduleId")
    List<TeacherModule> findByTeacherIdAndModuleId(Long teacherId, Long moduleId);

    @Query("SELECT tm FROM TeacherModule tm WHERE tm.module.id = :moduleId AND tm.group.id = :groupId")
    List<TeacherModule> findByModuleIdAndGroupId(@Param("moduleId") Long moduleId, @Param("groupId") Long groupId);

    @Query("SELECT COUNT(tm) > 0 FROM TeacherModule tm WHERE tm.module.id = :moduleId AND tm.group.id = :groupId")
    boolean existsByModuleIdAndGroupId(@Param("moduleId") Long moduleId, @Param("groupId") Long groupId);

    boolean existsByTeacherUserIdAndModuleIdAndGroupId(Long userId, Long moduleId, Long groupId);

    @Query("SELECT DISTINCT tm.teacher.user FROM TeacherModule tm WHERE tm.module.id IN :moduleIds")
    List<User> findDistinctUsersByModuleIds(@Param("moduleIds") List<Long> moduleIds);

    @Query("""
            SELECT DISTINCT tm.module.id, tm.group.id,
                            tm.module.name, tm.group.name,
                            tm.module.department.id, tm.module.department.name
            FROM TeacherModule tm
            WHERE tm.module.id IN :moduleIds
            """)
    List<Object[]> findDistinctModuleGroupPairs(@Param("moduleIds") List<Long> moduleIds);

    @Query("""
            SELECT DISTINCT tm.module.id, tm.group.id,
                            tm.module.name, tm.group.name,
                            tm.module.department.id, tm.module.department.name
            FROM TeacherModule tm
            WHERE tm.module.id IN :moduleIds
            AND EXISTS (
                SELECT s FROM Student s
                WHERE s.group.id = tm.group.id
                AND NOT EXISTS (
                    SELECT g FROM Grade g
                    WHERE g.student.id = s.id
                    AND g.module.id = tm.module.id
                    AND g.nfFinal IS NOT NULL
                )
            )
            """)
    List<Object[]> findIncompleteModuleGroupPairs(@Param("moduleIds") List<Long> moduleIds);

    @Modifying(clearAutomatically = true)
    @Query("DELETE FROM TeacherModule tm WHERE tm.module.id IN (SELECT m.id FROM Module m WHERE m.semester.id IN (SELECT s.id FROM Semester s WHERE s.academicYear.id = :yearId))")
    void deleteAllByAcademicYearId(@Param("yearId") Long yearId);
}
