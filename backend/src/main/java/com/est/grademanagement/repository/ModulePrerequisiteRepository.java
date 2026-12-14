package com.est.grademanagement.repository;

import com.est.grademanagement.entity.ModulePrerequisite;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ModulePrerequisiteRepository extends JpaRepository<ModulePrerequisite, Long> {
    List<ModulePrerequisite> findByModuleId(Long moduleId);
    List<ModulePrerequisite> findByRequiredModuleId(Long moduleId);

    @Modifying(clearAutomatically = true)
    @Query("DELETE FROM ModulePrerequisite mp WHERE mp.module.id IN (SELECT m.id FROM Module m WHERE m.semester.id IN (SELECT s.id FROM Semester s WHERE s.academicYear.id = :yearId)) OR mp.requiredModule.id IN (SELECT m.id FROM Module m WHERE m.semester.id IN (SELECT s.id FROM Semester s WHERE s.academicYear.id = :yearId))")
    void deleteAllByAcademicYearId(@Param("yearId") Long yearId);
}
