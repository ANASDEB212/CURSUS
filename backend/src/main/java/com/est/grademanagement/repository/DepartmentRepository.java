package com.est.grademanagement.repository;

import com.est.grademanagement.entity.Department;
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
public interface DepartmentRepository extends JpaRepository<Department, Long> {
    Optional<Department> findByCode(String code);
    List<Department> findByAcademicYearId(Long academicYearId);
    boolean existsByCode(String code);
    Optional<Department> findByHeadTeacherId(Long headTeacherId);
    boolean existsByHeadTeacherId(Long headTeacherId);
    boolean existsByHeadTeacherIdAndIdNot(Long headTeacherId, Long departmentId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT d FROM Department d WHERE d.id = :id")
    Optional<Department> findByIdForHeadChange(@Param("id") Long id);

    @Modifying(clearAutomatically = true)
    @Query("DELETE FROM Department d WHERE d.academicYear.id = :yearId")
    void deleteAllByAcademicYearId(@Param("yearId") Long yearId);
}
