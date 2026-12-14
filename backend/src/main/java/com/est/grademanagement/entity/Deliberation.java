package com.est.grademanagement.entity;

import com.est.grademanagement.enums.DeliberationResult;
import com.est.grademanagement.enums.DeliberationStatus;
import com.est.grademanagement.entity.base.AuditableEntity;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDate;

@Entity
@Table(name = "deliberations",
       uniqueConstraints = @UniqueConstraint(columnNames = {"student_id", "semester_id"}),
       indexes = {
           @Index(name = "idx_delib_semester_id", columnList = "semester_id"),
           @Index(name = "idx_delib_status",      columnList = "status")
       })
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Deliberation extends AuditableEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "student_id", nullable = false)
    private Student student;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "semester_id", nullable = false)
    private Semester semester;

    @Column(name = "semester_average", precision = 4, scale = 2)
    private BigDecimal semesterAverage;

    @Column(name = "is_compensated", nullable = false)
    @Builder.Default
    private Boolean isCompensated = false;

    @Enumerated(EnumType.STRING)
    private DeliberationResult result;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    @Builder.Default
    private DeliberationStatus status = DeliberationStatus.PENDING;

    @Column(name = "deliberation_date")
    private LocalDate deliberationDate;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "validated_by")
    private User validatedBy;
}
