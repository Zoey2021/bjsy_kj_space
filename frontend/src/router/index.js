import { createRouter, createWebHistory } from 'vue-router'
import { accountScope, SCOPE_KECHUANG } from '../utils/schoolCourseAccess'
import { landingPath } from '../utils/landing'
import { studentPathAllowed } from '../utils/studentModuleAccess'

const routes = [
  { path: '/login', component: () => import('../views/Login.vue') },
  {
    path: '/student',
    component: () => import('../layouts/StudentLayout.vue'),
    meta: { role: 'STUDENT' },
    children: [
      { path: 'map', component: () => import('../views/student/CourseMap.vue') },
      { path: 'pbl', component: () => import('../views/student/PblStudentWorkspace.vue') },
      { path: 'interdisciplinary', component: () => import('../views/student/InterdisciplinaryStudentWorkspace.vue') },
      { path: 'textbook/:gradeId', component: () => import('../views/student/TextbookOutline.vue') },
      { path: 'school-ppt/:id', component: () => import('../views/school/SchoolPptLesson.vue') },
      { path: 'lesson/:id', component: () => import('../views/student/LessonDetail.vue') },
      { path: 'unit-quiz/:lessonId/advice', component: () => import('../views/student/UnitQuizAdvice.vue') },
      { path: 'unit-quiz/:lessonId', component: () => import('../views/student/UnitQuizStudent.vue') },
      { path: 'records', component: () => import('../views/student/MyRecords.vue') },
      { path: 'profile', component: () => import('../views/student/StudentProfilePage.vue') },
      { path: 'ai-lab', component: () => import('../views/student/AiLab.vue') },
      { path: 'ai-lab/:hall', component: () => import('../views/student/AiLabHall.vue') },
      { path: 'ai', redirect: '/student/ai-lab' },
      { path: 'tech-space', component: () => import('../views/student/TechSpace.vue') },
      { path: 'tech-space/scratch', component: () => import('../views/student/ScratchCommunity.vue') },
      { path: 'tech-space/scratch/:id', component: () => import('../views/student/ScratchProjectDetail.vue') },
      { path: 'tech-space/mystery', component: () => import('../views/student/TechMystery.vue') },
      { path: 'python-lab', component: () => import('../views/student/PythonLab.vue') },
      { path: 'mall', component: () => import('../views/student/PointsMall.vue') },
      { path: 'park', component: () => import('../views/student/StudyPark.vue') },
      { path: 'pretest/g4', component: () => import('../views/student/PretestG4.vue') },
      { path: 'pretest/g6', component: () => import('../views/student/PretestG6.vue') }
    ]
  },
  {
    path: '/teacher',
    component: () => import('../layouts/TeacherLayout.vue'),
    meta: { role: 'TEACHER' },
    children: [
      { path: '', redirect: '/teacher/course-map' },
      { path: 'course-map', component: () => import('../views/teacher/TeacherCourseMap.vue') },
      { path: 'pretest/g4', component: () => import('../views/teacher/TeacherPretestG4.vue') },
      { path: 'pretest/g4/paper', component: () => import('../views/teacher/TeacherPretestG4Paper.vue') },
      { path: 'pretest/g6', component: () => import('../views/teacher/TeacherPretestG6.vue') },
      { path: 'pretest/g6/paper', component: () => import('../views/teacher/TeacherPretestG6Paper.vue') },
      { path: 'pbl', component: () => import('../views/teacher/PblTeacherWorkspace.vue') },
      { path: 'interdisciplinary', component: () => import('../views/teacher/InterdisciplinaryTeacherWorkspace.vue') },
      { path: 'course-map/grade/:gradeId', component: () => import('../views/teacher/TeacherTextbookHub.vue') },
      { path: 'school-ppt/:id', component: () => import('../views/school/SchoolPptLesson.vue') },
      { path: 'lesson/:id', component: () => import('../views/student/LessonDetail.vue'), meta: { teacherPreview: true } },
      { path: 'unit-quiz/:lessonId', component: () => import('../views/teacher/UnitQuizTeacher.vue') },
      { path: 'tech-world', component: () => import('../views/teacher/StudentViewHub.vue') },
      { path: 'tech-world/scratch', component: () => import('../views/teacher/ScratchReview.vue') },
      { path: 'python-lab', component: () => import('../views/student/PythonLab.vue') },
      { path: 'tech-world/mall', component: () => import('../views/student/PointsMall.vue') },
      { path: 'tech-world/park', component: () => import('../views/student/StudyPark.vue') },
      { path: 'tech-world/mystery', component: () => import('../views/student/TechMystery.vue') },
      { path: 'student-view', redirect: '/teacher/tech-world' },
      { path: 'student-view/mall', redirect: '/teacher/tech-world/mall' },
      { path: 'student-view/park', redirect: '/teacher/tech-world/park' },
      { path: 'activity-editor', component: () => import('../views/teacher/ActivityEditorHub.vue') },
      { path: 'activity-editor/grade/:gradeId', component: () => import('../views/teacher/TeacherGradeManage.vue') },
      { path: 'scaffold-workbench', component: () => import('../views/teacher/ScaffoldWorkbench.vue') },
      { path: 'ai-lab', component: () => import('../views/teacher/TeacherAiLab.vue') },
      { path: 'dashboard', component: () => import('../views/teacher/ClassDashboard.vue') },
      { path: 'ai-evaluation', component: () => import('../views/teacher/AiEvaluation.vue') },
      { path: 'learning-insights', component: () => import('../views/teacher/LearningInsights.vue') },
      { path: 'points', component: () => import('../views/teacher/PointsManage.vue') },
      { path: 'park-settings', component: () => import('../views/teacher/ParkSettings.vue') },
      { path: 'settings', component: () => import('../views/teacher/TeacherSettings.vue') },
      { path: 'lesson/:lessonId/stats', component: () => import('../views/teacher/LessonStats.vue') },
      { path: 'course-editor', redirect: '/teacher/activity-editor' },
      { path: 'matrix', redirect: { path: '/teacher/dashboard', query: { tab: 'matrix' } } },
      { path: 'ranking', redirect: { path: '/teacher/points', query: { tab: 'ranking' } } }
    ]
  },
  {
    path: '/admin',
    component: () => import('../layouts/AdminLayout.vue'),
    meta: { role: 'ADMIN' },
    children: [
      { path: 'users', component: () => import('../views/admin/UserManage.vue') }
    ]
  },
  { path: '/portal', redirect: '/login' },
  { path: '/', redirect: '/login' }
]

const router = createRouter({
  history: createWebHistory(),
  routes
})

// 路由守卫：未登录跳转登录页，角色不匹配跳转对应首页
router.beforeEach((to, from, next) => {
  if (to.meta.public) return next()
  const token = localStorage.getItem('token')
  const role = localStorage.getItem('role')

  const mustChangePassword = localStorage.getItem('mustChangePassword') === '1'
  if (mustChangePassword && token) {
    if (to.path !== '/login') return next('/login')
    return next()
  }
  if (to.path === '/portal') {
    return next(token && role ? landingPath() : '/login')
  }
  if (to.path === '/login' || to.path === '/') {
    if (token && role) return next(landingPath())
    if (to.path === '/') return next('/login')
    return next()
  }
  if (!token) return next('/login')

  const need = to.meta.role
  const roles = to.meta.roles
  const roleOk = !need && !roles
    || need === role
    || (need === 'TEACHER' && role === 'ADMIN')
    || (Array.isArray(roles) && roles.includes(role))
  if (!roleOk) return next(landingPath())

  if (role === 'STUDENT' && to.path.startsWith('/student') && !studentPathAllowed(to.path)) {
    return next('/student/map')
  }
  if (role === 'TEACHER' && accountScope() === SCOPE_KECHUANG && to.path.startsWith('/teacher')) {
    const allowed = to.path === '/teacher/course-map'
      || to.path.startsWith('/teacher/course-map/grade/')
      || to.path.startsWith('/teacher/school-ppt/')
    if (!allowed) return next('/teacher/course-map')
  }
  next()
})

export default router
