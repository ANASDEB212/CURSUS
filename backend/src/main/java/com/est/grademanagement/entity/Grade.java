package com.est.grademanagement.entity;

import com.est.grademanagement.enums.GradeStatus;
import jakarta.persistence.*;
import lombok.*;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "grades",
       uniqueConstraints = @UniqueConstraint(columnNames = {"student_id", "module_id"}),
       indexes = {
           @Index(name = "idx_grade_module_id", columnList = "module_id"),
           @Index(name = "idx_grade_status",    columnList = "status")
       })
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@EntityListeners(AuditingEntityListener.class)
public class Grade {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "student_id", nullable = false)
    private Student student;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "module_id", nullable = false)
    private Module module;

    @Column(name = "cc_grade", precision = 4, scale = 2)
    private BigDecimal ccGrade;

    @Column(name = "tp_grade", precision = 4, scale = 2)
    private BigDecimal tpGrade;

    @Column(name = "ef_grade", precision = 4, scale = 2)
    private BigDecimal efGrade;

    @Column(name = "nf_normal", precision = 4, scale = 2)
    private BigDecimal nfNormal;

    @Column(name = "retake_grade", precision = 4, scale = 2)
    private BigDecimal retakeGrade;

    @Column(name = "nf_final", precision = 4, scale = 2)
    private BigDecimal nfFinal;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    @Builder.Default
    private GradeStatus status = GradeStatus.VALIDATED;

    @Column(name = "is_retake_done", nullable = false)
    @Builder.Default
    private Boolean isRetakeDone = false;

    @Version
    private Long version;

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @LastModifiedDate
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}
