import { detectEnrollmentYear } from './cohortGradeAccess'

/** 2023 级学生登录后只保留课程内容和积分商城。 */
export function isLimited2023Student() {
  if (String(localStorage.getItem('role') || '').toUpperCase() !== 'STUDENT') return false
  return detectEnrollmentYear() === '2023'
}

const COURSE_PREFIXES = [
  '/student/lesson/',
  '/student/textbook/',
  '/student/school-ppt/',
  '/student/unit-quiz/',
  '/student/pretest/'
]

export function studentPathAllowed(path) {
  if (!isLimited2023Student()) return true
  const p = String(path || '')
  if (p === '/student/map' || p === '/student/mall' || p.startsWith('/student/mall/')) return true
  if (p === '/student/pbl' || p === '/student/interdisciplinary') return true
  return COURSE_PREFIXES.some((prefix) => p.startsWith(prefix))
}
