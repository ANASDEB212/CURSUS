package com.est.grademanagement.repository;

import com.est.grademanagement.entity.Module;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ModuleRepository extends JpaRepository<Module, Long> {
    Optional<Module> findByCode(String code);
    List<Module> findByDepartmentId(Long departmentId);
    List<Module> findBySemesterId(Long semesterId);
    boolean existsByCode(String code);

    @Modifying(clearAutomatically = true)
    @Query("DELETE FROM Module m WHERE m.semester.id IN (SELECT s.id FROM Semester s WHERE s.academicYear.id = :yearId)")
    void deleteAllByAcademicYearId(@Param("yearId") Long yearId);
}
