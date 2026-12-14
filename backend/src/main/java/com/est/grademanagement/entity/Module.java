package com.est.grademanagement.entity;

import com.est.grademanagement.entity.base.AuditableEntity;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;

@Entity
@Table(name = "modules",
       indexes = {
           @Index(name = "idx_module_semester_id",   columnList = "semester_id"),
           @Index(name = "idx_module_department_id", columnList = "department_id")
       })
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Module extends AuditableEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(nullable = false, unique = true, length = 20)
    private String code;

    @Column(name = "coef_module", nullable = false, precision = 4, scale = 2)
    private BigDecimal coefModule;

    @Column(name = "coef_cc", nullable = false, precision = 4, scale = 2)
    @Builder.Default
    private BigDecimal coefCc = new BigDecimal("0.40");

    @Column(name = "coef_tp", nullable = false, precision = 4, scale = 2)
    @Builder.Default
    private BigDecimal coefTp = new BigDecimal("0.20");

    @Column(name = "coef_ef", nullable = false, precision = 4, scale = 2)
    @Builder.Default
    private BigDecimal coefEf = new BigDecimal("0.60");

    @Column(name = "has_tp", nullable = false)
    @Builder.Default
    private Boolean hasTp = false;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "department_id", nullable = false)
    private Department department;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "semester_id", nullable = false)
    private Semester semester;
}
