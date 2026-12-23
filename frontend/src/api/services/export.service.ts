import api from '../axios.config'

const downloadBlob = (data: Blob, filename: string) => {
  const url = window.URL.createObjectURL(data)
  const a = document.createElement('a')
  a.href = url
  a.download = filename
  a.click()
  window.URL.revokeObjectURL(url)
}

async function blobGet(url: string, filename: string, params?: Record<string, string | number>) {
  const token = localStorage.getItem('accessToken')
  const headers: Record<string, string> = {}
  if (token) headers['Authorization'] = `Bearer ${token}`

  const query = params
    ? '?' + new URLSearchParams(Object.entries(params).map(([k, v]) => [k, String(v)])).toString()
    : ''

  const res = await fetch(`/api${url}${query}`, { headers })

  if (!res.ok) {
    let msg = 'Erreur lors du téléchargement'
    try {
      const json = await res.json()
      msg = json.message ?? msg
    } catch {}
    throw new Error(msg)
  }

  const blob = await res.blob()
  downloadBlob(blob, filename)
}

export const exportService = {
  groupGradesExcel: (groupId: number, moduleId: number) =>
    blobGet(`/export/grades/group/${groupId}`, `notes_groupe_${groupId}.xlsx`, { moduleId }),

  deliberationPdf: (deliberationId: number) =>
    blobGet(`/export/deliberation/${deliberationId}`, `pv_deliberation_${deliberationId}.pdf`),

  transcriptPdf: (studentId: number) =>
    blobGet(`/export/transcript/${studentId}`, `releve_notes_${studentId}.pdf`),

  transcriptPdfBySemester: (studentId: number, semesterId: number) =>
    blobGet(
      `/export/transcript/${studentId}/semester/${semesterId}`,
      `releve_sem_${semesterId}_etudiant_${studentId}.pdf`,
    ),

  rankingExcel: (departmentId: number, semesterId: number) =>
    blobGet(`/export/ranking/${departmentId}`, `classement_dept_${departmentId}.xlsx`, { semesterId }),

  claimsExcel: (semesterId: number) =>
    blobGet(`/export/claims/${semesterId}`, `reclamations_sem_${semesterId}.xlsx`),

  teachersExcel: () =>
    blobGet('/export/teachers', 'enseignants.xlsx'),

  studentsExcel: async (params?: { groupId?: number; departmentId?: number }) => {
    const filename = params?.groupId
      ? `etudiants_groupe_${params.groupId}.xlsx`
      : params?.departmentId
      ? `etudiants_filiere_${params.departmentId}.xlsx`
      : 'etudiants.xlsx'
    return blobGet('/export/students', filename, params as Record<string, number>)
  },
}
