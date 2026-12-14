package com.est.grademanagement.repository;

import com.est.grademanagement.entity.ImportLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ImportLogRepository extends JpaRepository<ImportLog, Long> {
    List<ImportLog> findByTeacherId(Long teacherId);
    List<ImportLog> findByModuleId(Long moduleId);
    List<ImportLog> findByGroupId(Long groupId);

    @Modifying(clearAutomatically = true)
    @Query("DELETE FROM ImportLog il WHERE il.group.id IN (SELECT g.id FROM StudentGroup g WHERE g.academicYear.id = :yearId)")
    void deleteAllByGroupAcademicYearId(@Param("yearId") Long yearId);

    @Modifying(clearAutomatically = true)
    @Query("DELETE FROM ImportLog il WHERE il.module.id IN (SELECT m.id FROM Module m WHERE m.semester.id IN (SELECT s.id FROM Semester s WHERE s.academicYear.id = :yearId))")
    void deleteAllByModuleAcademicYearId(@Param("yearId") Long yearId);
}
