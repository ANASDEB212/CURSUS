package com.est.grademanagement.repository;

import com.est.grademanagement.entity.StudentGroup;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface StudentGroupRepository extends JpaRepository<StudentGroup, Long> {
    List<StudentGroup> findByDepartmentId(Long departmentId);
    List<StudentGroup> findByAcademicYearId(Long academicYearId);

    @Query("SELECT g.academicYear.id FROM StudentGroup g WHERE g.id = :groupId")
    Optional<Long> findAcademicYearIdByGroupId(@Param("groupId") Long groupId);

    @Modifying(clearAutomatically = true)
    @Query("DELETE FROM StudentGroup g WHERE g.academicYear.id = :yearId")
    void deleteAllByAcademicYearId(@Param("yearId") Long yearId);
}
