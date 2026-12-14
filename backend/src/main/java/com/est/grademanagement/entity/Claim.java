package com.est.grademanagement.entity;

import com.est.grademanagement.enums.ClaimStatus;
import com.est.grademanagement.enums.ClaimType;
import com.est.grademanagement.entity.base.AuditableEntity;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "claims")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Claim extends AuditableEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "student_id", nullable = false)
    private Student student;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "grade_id", nullable = false)
    private Grade grade;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "module_id", nullable = false)
    private Module module;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "semester_id", nullable = false)
    private Semester semester;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ClaimType type;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Column(name = "requested_grade", precision = 4, scale = 2)
    private BigDecimal requestedGrade;

    @Column(name = "teacher_comment", columnDefinition = "TEXT")
    private String teacherComment;

    @Column(name = "teacher_decision", length = 20)
    private String teacherDecision;

    @Column(name = "teacher_reviewed_at")
    private LocalDateTime teacherReviewedAt;

    @Column(name = "head_comment", columnDefinition = "TEXT")
    private String headComment;

    @Column(name = "head_decision", length = 20)
    private String headDecision;

    @Column(name = "head_reviewed_at")
    private LocalDateTime headReviewedAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "head_id")
    private Teacher head;

    @Column(name = "old_grade", precision = 4, scale = 2)
    private BigDecimal oldGrade;

    @Column(name = "new_grade", precision = 4, scale = 2)
    private BigDecimal newGrade;

    @Column(name = "correction_applied_at")
    private LocalDateTime correctionAppliedAt;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    @Builder.Default
    private ClaimStatus status = ClaimStatus.PENDING;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "claim_period_id")
    private ClaimPeriod claimPeriod;
}
