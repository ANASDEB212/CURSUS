-- EST Grade Management System - Full Database Schema
-- MySQL 8.0

CREATE DATABASE IF NOT EXISTS est_grades CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE est_grades;

-- ============================================================
-- AUTHENTICATION
-- ============================================================
CREATE TABLE IF NOT EXISTS users (
    id         BIGINT AUTO_INCREMENT PRIMARY KEY,
    username   VARCHAR(50)  NOT NULL UNIQUE,
    password   VARCHAR(255) NOT NULL,
    email      VARCHAR(100) NOT NULL UNIQUE,
    role       ENUM('ROLE_ADMIN','ROLE_HEAD_OF_DEPARTMENT','ROLE_TEACHER','ROLE_STUDENT') NOT NULL,
    enabled    BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
);

-- ============================================================
-- ACADEMIC STRUCTURE
-- ============================================================
CREATE TABLE IF NOT EXISTS academic_years (
    id         BIGINT AUTO_INCREMENT PRIMARY KEY,
    label      VARCHAR(20)  NOT NULL,
    start_date DATE         NOT NULL,
    end_date   DATE         NOT NULL,
    is_current BOOLEAN      NOT NULL DEFAULT FALSE,
    status     ENUM('UPCOMING','ACTIVE','ARCHIVED') NOT NULL DEFAULT 'UPCOMING',
    created_at TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS teachers (
    id         BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id    BIGINT       NOT NULL UNIQUE,
    first_name VARCHAR(50)  NOT NULL,
    last_name  VARCHAR(50)  NOT NULL,
    speciality VARCHAR(100),
    grade      VARCHAR(50),
    phone      VARCHAR(20),
    created_at TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS departments (
    id               BIGINT AUTO_INCREMENT PRIMARY KEY,
    name             VARCHAR(100) NOT NULL,
    code             VARCHAR(20)  NOT NULL UNIQUE,
    head_teacher_id  BIGINT,
    academic_year_id BIGINT       NOT NULL,
    created_at       TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at       TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    FOREIGN KEY (head_teacher_id)  REFERENCES teachers(id) ON DELETE SET NULL,
    FOREIGN KEY (academic_year_id) REFERENCES academic_years(id)
);

CREATE TABLE IF NOT EXISTS `groups` (
    id               BIGINT AUTO_INCREMENT PRIMARY KEY,
    name             VARCHAR(50) NOT NULL,
    department_id    BIGINT      NOT NULL,
    academic_year_id BIGINT      NOT NULL,
    created_at       TIMESTAMP   NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at       TIMESTAMP   NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    FOREIGN KEY (department_id)    REFERENCES departments(id),
    FOREIGN KEY (academic_year_id) REFERENCES academic_years(id)
);

CREATE TABLE IF NOT EXISTS students (
    id               BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id          BIGINT      NOT NULL UNIQUE,
    cne              VARCHAR(20) NOT NULL UNIQUE,
    cin              VARCHAR(20),
    first_name       VARCHAR(50) NOT NULL,
    last_name        VARCHAR(50) NOT NULL,
    birth_date       DATE,
    group_id         BIGINT,
    academic_year_id BIGINT,
    created_at       TIMESTAMP   NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at       TIMESTAMP   NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    FOREIGN KEY (user_id)          REFERENCES users(id) ON DELETE CASCADE,
    FOREIGN KEY (group_id)         REFERENCES `groups`(id) ON DELETE SET NULL,
    FOREIGN KEY (academic_year_id) REFERENCES academic_years(id)
);

CREATE TABLE IF NOT EXISTS semesters (
    id               BIGINT AUTO_INCREMENT PRIMARY KEY,
    name             VARCHAR(50) NOT NULL,
    number           INT         NOT NULL,
    academic_year_id BIGINT      NOT NULL,
    start_date       DATE,
    end_date         DATE,
    created_at       TIMESTAMP   NOT NULL DEFAULT CURRENT_TIMESTAMP,
    results_published_at DATETIME,
    CONSTRAINT uk_semesters_academic_year_number UNIQUE (academic_year_id, number),
    FOREIGN KEY (academic_year_id) REFERENCES academic_years(id)
);

CREATE TABLE IF NOT EXISTS modules (
    id            BIGINT         AUTO_INCREMENT PRIMARY KEY,
    name          VARCHAR(100)   NOT NULL,
    code          VARCHAR(20)    NOT NULL UNIQUE,
    coef_module   DECIMAL(4,2)   NOT NULL,
    coef_cc       DECIMAL(4,2)   NOT NULL DEFAULT 0.40,
    coef_tp       DECIMAL(4,2)   NOT NULL DEFAULT 0.20,
    coef_ef       DECIMAL(4,2)   NOT NULL DEFAULT 0.60,
    has_tp        BOOLEAN        NOT NULL DEFAULT FALSE,
    department_id BIGINT         NOT NULL,
    semester_id   BIGINT         NOT NULL,
    created_at    TIMESTAMP      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at    TIMESTAMP      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    FOREIGN KEY (department_id) REFERENCES departments(id),
    FOREIGN KEY (semester_id)   REFERENCES semesters(id)
);

-- ============================================================
-- TEACHING ASSIGNMENTS
-- ============================================================
CREATE TABLE IF NOT EXISTS teacher_modules (
    teacher_id BIGINT NOT NULL,
    module_id  BIGINT NOT NULL,
    group_id   BIGINT NOT NULL,
    PRIMARY KEY (teacher_id, module_id, group_id),
    FOREIGN KEY (teacher_id) REFERENCES teachers(id) ON DELETE CASCADE,
    FOREIGN KEY (module_id)  REFERENCES modules(id)  ON DELETE CASCADE,
    FOREIGN KEY (group_id)   REFERENCES `groups`(id) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS module_prerequisites (
    id                   BIGINT AUTO_INCREMENT PRIMARY KEY,
    module_id            BIGINT        NOT NULL,
    required_module_id   BIGINT        NOT NULL,
    min_grade_required   DECIMAL(4,2)  NOT NULL DEFAULT 10.00,
    FOREIGN KEY (module_id)          REFERENCES modules(id) ON DELETE CASCADE,
    FOREIGN KEY (required_module_id) REFERENCES modules(id) ON DELETE CASCADE
);

-- ============================================================
-- GRADES
-- ============================================================
CREATE TABLE IF NOT EXISTS grades (
    id             BIGINT AUTO_INCREMENT PRIMARY KEY,
    student_id     BIGINT       NOT NULL,
    module_id      BIGINT       NOT NULL,
    cc_grade       DECIMAL(4,2),
    tp_grade       DECIMAL(4,2),
    ef_grade       DECIMAL(4,2),
    nf_normal      DECIMAL(4,2),
    retake_grade   DECIMAL(4,2),
    nf_final       DECIMAL(4,2),
    status         ENUM('VALIDATED','RETAKE','FAILED') NOT NULL DEFAULT 'VALIDATED',
    is_retake_done BOOLEAN      NOT NULL DEFAULT FALSE,
    version        BIGINT       NOT NULL DEFAULT 0,
    created_at     TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at     TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uq_grade_student_module (student_id, module_id),
    INDEX idx_grade_student (student_id),
    INDEX idx_grade_module  (module_id),
    FOREIGN KEY (student_id) REFERENCES students(id) ON DELETE CASCADE,
    FOREIGN KEY (module_id)  REFERENCES modules(id)  ON DELETE CASCADE
);

-- ============================================================
-- DELIBERATIONS
-- ============================================================
CREATE TABLE IF NOT EXISTS deliberations (
    id               BIGINT AUTO_INCREMENT PRIMARY KEY,
    student_id       BIGINT         NOT NULL,
    semester_id      BIGINT         NOT NULL,
    semester_average DECIMAL(4,2),
    is_compensated   BOOLEAN        NOT NULL DEFAULT FALSE,
    result           ENUM('VALIDATED','COMPENSATED','FAILED'),
    status           ENUM('PENDING','IN_PROGRESS','VALIDATED','LOCKED') NOT NULL DEFAULT 'PENDING',
    deliberation_date DATE,
    validated_by     BIGINT,
    created_at       TIMESTAMP      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at       TIMESTAMP      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uq_deliberation_student_semester (student_id, semester_id),
    FOREIGN KEY (student_id)   REFERENCES students(id),
    FOREIGN KEY (semester_id)  REFERENCES semesters(id),
    FOREIGN KEY (validated_by) REFERENCES users(id) ON DELETE SET NULL
);

CREATE TABLE IF NOT EXISTS deliberation_pv (
    id               BIGINT AUTO_INCREMENT PRIMARY KEY,
    deliberation_id  BIGINT        NOT NULL,
    generated_at     TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    generated_by     BIGINT,
    content_snapshot JSON,
    signature_hash   VARCHAR(255),
    FOREIGN KEY (deliberation_id) REFERENCES deliberations(id) ON DELETE CASCADE,
    FOREIGN KEY (generated_by)    REFERENCES users(id) ON DELETE SET NULL
);

-- ============================================================
-- CLAIMS (RÉCLAMATIONS)
-- ============================================================
CREATE TABLE IF NOT EXISTS claim_periods (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    semester_id BIGINT    NOT NULL,
    type        ENUM('NORMAL','RETAKE') NOT NULL,
    open_date   TIMESTAMP NOT NULL,
    close_date  TIMESTAMP NOT NULL,
    is_active   BOOLEAN   NOT NULL DEFAULT FALSE,
    created_at  TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (semester_id) REFERENCES semesters(id)
);

CREATE TABLE IF NOT EXISTS claims (
    id                   BIGINT AUTO_INCREMENT PRIMARY KEY,
    student_id           BIGINT       NOT NULL,
    grade_id             BIGINT       NOT NULL,
    module_id            BIGINT       NOT NULL,
    semester_id          BIGINT       NOT NULL,
    type                 ENUM('CC','TP','EF','NF_CALCUL') NOT NULL,
    description          TEXT,
    requested_grade      DECIMAL(4,2),
    teacher_comment      TEXT,
    teacher_decision     ENUM('PENDING','ACCEPTED','REJECTED'),
    teacher_reviewed_at  TIMESTAMP,
    head_comment         TEXT,
    head_decision        ENUM('PENDING','ACCEPTED','REJECTED'),
    head_reviewed_at     TIMESTAMP,
    head_id              BIGINT,
    old_grade            DECIMAL(4,2),
    new_grade            DECIMAL(4,2),
    correction_applied_at TIMESTAMP,
    status               ENUM('PENDING','UNDER_REVIEW','ACCEPTED','REJECTED','CONFIRMED','REJECTED_FINAL','CLOSED') NOT NULL DEFAULT 'PENDING',
    claim_period_id      BIGINT,
    created_at           TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at           TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    FOREIGN KEY (student_id)      REFERENCES students(id),
    FOREIGN KEY (grade_id)        REFERENCES grades(id),
    FOREIGN KEY (module_id)       REFERENCES modules(id),
    FOREIGN KEY (semester_id)     REFERENCES semesters(id),
    FOREIGN KEY (head_id)         REFERENCES teachers(id) ON DELETE SET NULL,
    FOREIGN KEY (claim_period_id) REFERENCES claim_periods(id) ON DELETE SET NULL
);

-- ============================================================
-- GRADE PERIODS (saisie verrouillage)
-- ============================================================
CREATE TABLE IF NOT EXISTS grade_periods (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    semester_id BIGINT    NOT NULL,
    type        ENUM('NORMAL','RETAKE') NOT NULL DEFAULT 'NORMAL',
    open_date   TIMESTAMP NOT NULL,
    close_date  TIMESTAMP NOT NULL,
    is_locked   BOOLEAN   NOT NULL DEFAULT FALSE,
    created_at  TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE KEY uq_grade_period_semester_type (semester_id, type),
    FOREIGN KEY (semester_id) REFERENCES semesters(id)
);


-- ============================================================
-- NOTIFICATIONS
-- ============================================================
CREATE TABLE IF NOT EXISTS notifications (
    id         BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id    BIGINT        NOT NULL,
    type       ENUM('GRADE_ADDED','GRADE_PERIOD_OPEN','ACADEMIC_YEAR_ACTIVATED','MODULE_ASSIGNED',
                    'MODULE_UNASSIGNED','HEAD_ASSIGNED','HEAD_REMOVED','RETAKE_OPEN','DELIBERATION_DONE',
                    'CLAIM_PERIOD_OPEN','CLAIM_SUBMITTED','CLAIM_DECISION','CLAIM_CLOSED',
                    'GRADE_CORRECTED') NOT NULL,
    message    TEXT          NOT NULL,
    is_read    BOOLEAN       NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
);

-- ============================================================
-- AUDIT & IMPORT LOGS
-- ============================================================
CREATE TABLE IF NOT EXISTS audit_logs (
    id           BIGINT AUTO_INCREMENT PRIMARY KEY,
    entity_type  VARCHAR(50)  NOT NULL,
    entity_id    BIGINT       NOT NULL,
    action       ENUM('CREATE','UPDATE','DELETE') NOT NULL,
    old_value    JSON,
    new_value    JSON,
    performed_by BIGINT,
    performed_at TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    ip_address   VARCHAR(45),
    FOREIGN KEY (performed_by) REFERENCES users(id) ON DELETE SET NULL
);

CREATE TABLE IF NOT EXISTS import_logs (
    id            BIGINT AUTO_INCREMENT PRIMARY KEY,
    teacher_id    BIGINT        NOT NULL,
    module_id     BIGINT        NOT NULL,
    group_id      BIGINT        NOT NULL,
    filename      VARCHAR(255)  NOT NULL,
    total_rows    INT           NOT NULL DEFAULT 0,
    imported_rows INT           NOT NULL DEFAULT 0,
    error_rows    INT           NOT NULL DEFAULT 0,
    errors        JSON,
    imported_at   TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (teacher_id) REFERENCES teachers(id),
    FOREIGN KEY (module_id)  REFERENCES modules(id),
    FOREIGN KEY (group_id)   REFERENCES `groups`(id)
);
