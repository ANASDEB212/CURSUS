package com.est.grademanagement.entity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;

@Entity
@Table(name = "module_prerequisites")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ModulePrerequisite {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "module_id", nullable = false)
    private Module module;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "required_module_id", nullable = false)
    private Module requiredModule;

    @Column(name = "min_grade_required", nullable = false, precision = 4, scale = 2)
    @Builder.Default
    private BigDecimal minGradeRequired = new BigDecimal("10.00");
}
