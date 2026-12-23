export interface Teacher {
  id: number
  firstName: string
  lastName: string
  email?: string
  username?: string
  speciality?: string
  grade?: string
  phone?: string
  enabled?: boolean
}

export interface CreateTeacherRequest {
  firstName: string
  lastName: string
  speciality?: string
  grade?: string
  phone?: string
  username: string
  email: string
  password: string
}

export interface UpdateTeacherRequest {
  firstName: string
  lastName: string
  speciality?: string
  grade?: string
  phone?: string
}

export interface TeacherModuleAssignment {
  teacherId: number
  teacherFirstName: string
  teacherLastName: string
  moduleId: number
  moduleName: string
  moduleCode: string
  semesterId: number
  semesterName: string
  groupId: number
  groupName: string
}

export interface UpdateTeacherModuleRequest {
  teacherId: number
  oldModuleId: number
  oldGroupId: number
  newModuleId: number
  newGroupId: number
}

export interface TeacherSummary {
  teacherId: number
  teacherName: string
  headOfDepartmentName: string | null
  moduleCount: number
  departmentGroupCount: number
  departmentStudentCount: number
}
