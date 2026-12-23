export interface Module {
  id: number
  name: string
  code: string
  coefModule: number
  coefCc: number
  coefTp?: number
  coefEf: number
  hasTp: boolean
  departmentId: number
  departmentName?: string
  semesterId: number
  semesterName?: string
}

export interface CreateModuleRequest {
  name: string
  code: string
  coefModule: number
  coefCc: number
  coefTp?: number
  coefEf: number
  hasTp: boolean
  departmentId: number
  semesterId: number
}
