import { useQuery } from '@tanstack/react-query'
import { useAuth } from '@/contexts/AuthContext'
import { departmentService } from '@/api/services/department.service'
import { Role } from '@/types/enums'

export function useMyDepartment() {
  const { user } = useAuth()
  const isHead = user?.role === Role.ROLE_HEAD_OF_DEPARTMENT

  const { data: myDepartment, isLoading } = useQuery({
    queryKey: ['my-department'],
    queryFn: departmentService.getMyDepartment,
    enabled: isHead,
  })

  return { isHead, myDepartment: isHead ? myDepartment : null, isLoading }
}
