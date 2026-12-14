package com.est.grademanagement.service;

import com.est.grademanagement.dto.request.CreateGroupRequest;
import com.est.grademanagement.dto.response.GroupResponse;
import com.est.grademanagement.dto.response.GroupSummaryResponse;
import com.est.grademanagement.entity.*;
import com.est.grademanagement.exception.ResourceNotFoundException;
import com.est.grademanagement.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class GroupService {

    private final StudentGroupRepository groupRepository;
    private final DepartmentRepository departmentRepository;
    private final AcademicYearRepository academicYearRepository;
    private final StudentRepository studentRepository;
    private final GradeRepository gradeRepository;
    private final DeliberationRepository deliberationRepository;
    private final DeliberationPVRepository deliberationPVRepository;
    private final AbsenceRepository absenceRepository;
    private final ClaimRepository claimRepository;
    private final NotificationRepository notificationRepository;
    private final UserRepository userRepository;
    private final AuditLogRepository auditLogRepository;

    public List<GroupResponse> getAll() {
        return groupRepository.findAll().stream().map(this::toResponse).toList();
    }

    public List<GroupResponse> getByDepartment(Long departmentId) {
        return groupRepository.findByDepartmentId(departmentId).stream().map(this::toResponse).toList();
    }

    public GroupSummaryResponse getSummary(Long groupId) {
        StudentGroup group = groupRepository.findById(groupId)
                .orElseThrow(() -> new ResourceNotFoundException("Group", groupId));

        List<Student> students = studentRepository.findByGroupId(groupId);
        List<Long> studentIds = students.stream().map(Student::getId).toList();

        int gradeCount = studentIds.stream()
                .mapToInt(id -> gradeRepository.findByStudentId(id).size())
                .sum();
        int deliberationCount = studentIds.stream()
                .mapToInt(id -> deliberationRepository.findByStudentId(id).size())
                .sum();
        int absenceCount = studentIds.stream()
                .mapToInt(id -> absenceRepository.findByStudentId(id).size())
                .sum();
        int claimCount = studentIds.stream()
                .mapToInt(id -> claimRepository.findByStudentId(id).size())
                .sum();

        return GroupSummaryResponse.builder()
                .groupId(group.getId())
                .groupName(group.getName())
                .studentCount(students.size())
                .gradeCount(gradeCount)
                .deliberationCount(deliberationCount)
                .absenceCount(absenceCount)
                .claimCount(claimCount)
                .build();
    }

    @Transactional
    public GroupResponse create(CreateGroupRequest request) {
        Department department = departmentRepository.findById(request.getDepartmentId())
                .orElseThrow(() -> new ResourceNotFoundException("Department", request.getDepartmentId()));
        AcademicYear year = academicYearRepository.findById(request.getAcademicYearId())
                .orElseThrow(() -> new ResourceNotFoundException("AcademicYear", request.getAcademicYearId()));

        StudentGroup group = StudentGroup.builder()
                .name(request.getName())
                .department(department)
                .academicYear(year)
                .build();

        return toResponse(groupRepository.save(group));
    }

    @Transactional
    public GroupResponse update(Long id, CreateGroupRequest request) {
        StudentGroup group = groupRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Group", id));
        group.setName(request.getName());
        return toResponse(groupRepository.save(group));
    }

    @Transactional
    public void delete(Long id) {
        StudentGroup group = groupRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Group", id));

        List<Student> students = studentRepository.findByGroupId(id);

        for (Student student : students) {
            Long studentId = student.getId();
            Long userId = student.getUser().getId();

            // Preserve audit history — unlink the user reference instead of deleting logs
            auditLogRepository.nullifyPerformedBy(userId);

            // Claims reference both student and grade — delete before grades
            claimRepository.deleteAll(claimRepository.findByStudentId(studentId));

            // Grades
            gradeRepository.deleteAll(gradeRepository.findByStudentId(studentId));

            // DeliberationPVs reference deliberations — delete PVs first
            List<Deliberation> deliberations = deliberationRepository.findByStudentId(studentId);
            for (Deliberation d : deliberations) {
                deliberationPVRepository.findByDeliberationId(d.getId())
                        .ifPresent(deliberationPVRepository::delete);
            }
            deliberationRepository.deleteAll(deliberations);

            // Absences and notifications
            absenceRepository.deleteAll(absenceRepository.findByStudentId(studentId));
            notificationRepository.deleteAll(
                    notificationRepository.findByUserIdOrderByCreatedAtDesc(userId));

            studentRepository.delete(student);
            userRepository.deleteById(userId);
        }

        groupRepository.delete(group);
    }

    private GroupResponse toResponse(StudentGroup g) {
        return GroupResponse.builder()
                .id(g.getId())
                .name(g.getName())
                .departmentId(g.getDepartment().getId())
                .departmentName(g.getDepartment().getName())
                .academicYearId(g.getAcademicYear().getId())
                .academicYearLabel(g.getAcademicYear().getLabel())
                .createdAt(g.getCreatedAt())
                .build();
    }
}
