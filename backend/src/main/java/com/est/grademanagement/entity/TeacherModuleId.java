package com.est.grademanagement.entity;

import lombok.*;

import java.io.Serializable;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode
public class TeacherModuleId implements Serializable {
    private Long teacher;
    private Long module;
    private Long group;
}
