import { Routes, Route, Navigate } from 'react-router-dom'
import { lazy, Suspense } from 'react'
import { Spin } from 'antd'
import ProtectedRoute from './ProtectedRoute'
import AppLayout from '@/components/layout/AppLayout'
import { Role } from '@/types/enums'
import ClaimGate from '@/components/claim/ClaimGate'

const Login = lazy(() => import('@/pages/auth/Login'))
const Dashboard = lazy(() => import('@/pages/dashboard/Dashboard'))
const NotFound = lazy(() => import('@/pages/errors/NotFound'))
const Unauthorized = lazy(() => import('@/pages/errors/Unauthorized'))

const StudentList = lazy(() => import('@/pages/student/StudentList'))
const StudentTranscript = lazy(() => import('@/pages/student/StudentTranscript'))
const TeacherList = lazy(() => import('@/pages/teacher/TeacherList'))
const TeacherModules = lazy(() => import('@/pages/admin/TeacherModules'))
const GradeManagement = lazy(() => import('@/pages/grade/GradeManagement'))
const MyGrades = lazy(() => import('@/pages/grade/MyGrades'))
const MyTranscript = lazy(() => import('@/pages/student/MyTranscript'))
const DeliberationList = lazy(() => import('@/pages/deliberation/DeliberationList'))
const ClaimList = lazy(() => import('@/pages/claim/ClaimList'))
const ClaimPeriodAdmin = lazy(() => import('@/pages/claim/ClaimPeriodAdmin'))
const MyClaims = lazy(() => import('@/pages/claim/MyClaims'))
const StatsDashboard = lazy(() => import('@/pages/statistics/StatsDashboard'))
const RankingPage = lazy(() => import('@/pages/statistics/RankingPage'))
const MyProfile = lazy(() => import('@/pages/profile/MyProfile'))
const AcademicYearList = lazy(() => import('@/pages/admin/AcademicYearList'))
const DepartmentList = lazy(() => import('@/pages/admin/DepartmentList'))
const ModuleList = lazy(() => import('@/pages/admin/ModuleList'))
const SemesterList = lazy(() => import('@/pages/admin/SemesterList'))
const AuditLog = lazy(() => import('@/pages/admin/AuditLog'))
const GroupList = lazy(() => import('@/pages/admin/GroupList'))
const GradePeriodList = lazy(() => import('@/pages/admin/GradePeriodList'))
const MyResults = lazy(() => import('@/pages/student/MyResults'))

const loader = (
  <div style={{ display: 'flex', justifyContent: 'center', padding: 80 }}>
    <Spin size="large" />
  </div>
)

const ADMIN = [Role.ROLE_ADMIN]
const ADMIN_HEAD = [Role.ROLE_ADMIN, Role.ROLE_HEAD_OF_DEPARTMENT]
const ADMIN_HEAD_TEACHER = [Role.ROLE_ADMIN, Role.ROLE_HEAD_OF_DEPARTMENT, Role.ROLE_TEACHER]
const HEAD_TEACHER = [Role.ROLE_HEAD_OF_DEPARTMENT, Role.ROLE_TEACHER]

export default function AppRoutes() {
  return (
    <Suspense fallback={loader}>
      <Routes>
        <Route path="/login" element={<Login />} />
        <Route path="/unauthorized" element={<Unauthorized />} />

        <Route
          element={
            <ProtectedRoute>
              <AppLayout />
            </ProtectedRoute>
          }
        >
          <Route index element={<Navigate to="/dashboard" replace />} />
          <Route path="/dashboard" element={<Dashboard />} />
          <Route path="/profile" element={<MyProfile />} />

          {/* Admin */}
          <Route path="/students" element={
            <ProtectedRoute allowedRoles={ADMIN_HEAD_TEACHER}><StudentList /></ProtectedRoute>
          } />
          <Route path="/students/:id/transcript" element={
            <ProtectedRoute allowedRoles={ADMIN_HEAD}><StudentTranscript /></ProtectedRoute>
          } />
          <Route path="/teachers" element={
            <ProtectedRoute allowedRoles={ADMIN}><TeacherList /></ProtectedRoute>
          } />
          <Route path="/teachers/:teacherId/modules" element={
            <ProtectedRoute allowedRoles={ADMIN}><TeacherModules /></ProtectedRoute>
          } />
          <Route path="/academic-years" element={
            <ProtectedRoute allowedRoles={ADMIN}><AcademicYearList /></ProtectedRoute>
          } />
          <Route path="/departments" element={
            <ProtectedRoute allowedRoles={ADMIN}><DepartmentList /></ProtectedRoute>
          } />
          <Route path="/modules" element={
            <ProtectedRoute allowedRoles={ADMIN}><ModuleList /></ProtectedRoute>
          } />
          <Route path="/semesters" element={
            <ProtectedRoute allowedRoles={ADMIN}><SemesterList /></ProtectedRoute>
          } />
          <Route path="/audit" element={
            <ProtectedRoute allowedRoles={ADMIN}><AuditLog /></ProtectedRoute>
          } />
          <Route path="/groups" element={
            <ProtectedRoute allowedRoles={ADMIN}><GroupList /></ProtectedRoute>
          } />
          <Route path="/grade-periods" element={
            <ProtectedRoute allowedRoles={ADMIN}><GradePeriodList /></ProtectedRoute>
          } />

          {/* Teacher */}
          <Route path="/grades" element={
            <ProtectedRoute allowedRoles={ADMIN_HEAD_TEACHER}><GradeManagement /></ProtectedRoute>
          } />

          {/* Head */}
          <Route path="/deliberations" element={
            <ProtectedRoute allowedRoles={ADMIN_HEAD}><DeliberationList /></ProtectedRoute>
          } />
          <Route path="/claims" element={
            <ProtectedRoute allowedRoles={ADMIN}>
              <ClaimGate><ClaimPeriodAdmin /></ClaimGate>
            </ProtectedRoute>
          } />
          <Route path="/claims/staff" element={
            <ProtectedRoute allowedRoles={HEAD_TEACHER}>
              <ClaimGate mode="claim-period"><ClaimList /></ClaimGate>
            </ProtectedRoute>
          } />
          <Route path="/stats" element={
            <ProtectedRoute allowedRoles={ADMIN_HEAD}><StatsDashboard /></ProtectedRoute>
          } />
          <Route path="/rankings" element={
            <ProtectedRoute allowedRoles={ADMIN_HEAD}><RankingPage /></ProtectedRoute>
          } />

          {/* Student */}
          <Route path="/my-grades" element={
            <ProtectedRoute allowedRoles={[Role.ROLE_STUDENT]}><MyGrades /></ProtectedRoute>
          } />
          <Route path="/my-transcript" element={
            <ProtectedRoute allowedRoles={[Role.ROLE_STUDENT]}><MyTranscript /></ProtectedRoute>
          } />
          <Route path="/my-claims" element={
            <ProtectedRoute allowedRoles={[Role.ROLE_STUDENT]}>
              <ClaimGate mode="claim-period"><MyClaims /></ClaimGate>
            </ProtectedRoute>
          } />
          <Route path="/my-results" element={
            <ProtectedRoute allowedRoles={[Role.ROLE_STUDENT]}><MyResults /></ProtectedRoute>
          } />
        </Route>

        <Route path="*" element={<NotFound />} />
      </Routes>
    </Suspense>
  )
}
