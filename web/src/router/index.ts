import { createRouter, createWebHistory, type RouteRecordRaw } from 'vue-router'
import { useAuthStore } from '@/stores/auth'

/**
 * 路由采用静态注册 + 角色守卫。
 * 后端已提供菜单树接口；当前保留静态注册，避免菜单种子缺项导致演示页面空白。
 */
const ADMIN_ROLES = [
  'ADMIN',
  'ACADEMIC',
  'SECRETARY',
  'SUPER_ADMIN',
  'ACADEMIC_ADMIN',
  'DEPT_SECRETARY'
]

const routes: RouteRecordRaw[] = [
  {
    path: '/login',
    name: 'Login',
    component: () => import('@/views/LoginView.vue'),
    meta: { public: true, title: '登录' }
  },
  {
    path: '/',
    component: () => import('@/layouts/PortalLayout.vue'),
    redirect: '/portal/profile',
    children: [
      {
        path: 'portal/profile',
        name: 'Profile',
        component: () => import('@/views/portal/ProfileView.vue'),
        meta: { title: '个人信息', roles: ['STUDENT', 'TEACHER'] }
      },
      {
        path: 'portal/program',
        name: 'Program',
        component: () => import('@/views/portal/ProgramView.vue'),
        meta: { title: '培养计划', roles: ['STUDENT'] }
      },
      {
        path: 'portal/credit-ledger',
        name: 'CreditLedger',
        component: () => import('@/views/portal/CreditLedgerView.vue'),
        meta: { title: '学分账本', roles: ['STUDENT'] }
      },
      {
        path: 'portal/study-progress',
        name: 'StudyProgress',
        component: () => import('@/views/portal/StudyProgressView.vue'),
        meta: { title: '学业进度', roles: ['STUDENT'] }
      },
      {
        path: 'portal/enrollment',
        redirect: '/portal/enrollment/select'
      },
      {
        path: 'portal/enrollment/select',
        name: 'EnrollmentSelect',
        component: () => import('@/views/portal/enrollment/SelectView.vue'),
        meta: { title: '选课中心', roles: ['STUDENT'] }
      },
      {
        path: 'portal/enrollment/my',
        name: 'EnrollmentMySelections',
        component: () => import('@/views/portal/enrollment/MySelectionsView.vue'),
        meta: { title: '我的选课', roles: ['STUDENT'] }
      },
      {
        path: 'portal/enrollment/timetable',
        name: 'EnrollmentTimetable',
        component: () => import('@/views/portal/enrollment/TimetableView.vue'),
        meta: { title: '我的课表', roles: ['STUDENT'] }
      },
      {
        path: 'portal/enrollment/retake',
        name: 'EnrollmentRetake',
        component: () => import('@/views/portal/enrollment/RetakeView.vue'),
        meta: { title: '重修申请', roles: ['STUDENT'] }
      },
      {
        path: 'portal/enrollment/fees',
        name: 'EnrollmentFees',
        component: () => import('@/views/portal/enrollment/EnrollmentFeesView.vue'),
        meta: { title: '账单教材', roles: ['STUDENT'] }
      },
      {
        path: 'portal/grades',
        name: 'MyGrades',
        component: () => import('@/views/portal/grade/MyGradesView.vue'),
        meta: { title: '我的成绩', roles: ['STUDENT'] }
      },
      {
        path: 'portal/grades/detail',
        name: 'MyGradeDetail',
        component: () => import('@/views/portal/grade/GradeDetailView.vue'),
        meta: { title: '成绩明细', roles: ['STUDENT'] }
      },
      {
        path: 'portal/eval',
        name: 'MyEval',
        component: () => import('@/views/portal/grade/MyEvalView.vue'),
        meta: { title: '我的评教', roles: ['STUDENT'] }
      },
      {
        path: 'portal/exams',
        name: 'MyExams',
        component: () => import('@/views/portal/exam/MyExamsView.vue'),
        meta: { title: '我的考试', roles: ['STUDENT'] }
      },
      {
        path: 'portal/exams/unified',
        name: 'MyUnifiedScores',
        component: () => import('@/views/portal/exam/MyUnifiedScoresView.vue'),
        meta: { title: '统考成绩', roles: ['STUDENT'] }
      },
      {
        path: 'portal/competitions',
        name: 'CompetitionList',
        component: () => import('@/views/portal/competition/CompetitionListView.vue'),
        meta: { title: '竞赛报名', roles: ['STUDENT'] }
      },
      {
        path: 'portal/competitions/my',
        name: 'MyCompetitions',
        component: () => import('@/views/portal/competition/MyCompetitionView.vue'),
        meta: { title: '我的竞赛', roles: ['STUDENT'] }
      },
      {
        path: 'portal/minor',
        name: 'PortalMinor',
        component: () => import('@/views/portal/minor/MinorView.vue'),
        meta: { title: '微专业与辅修', roles: ['STUDENT'] }
      },
      {
        path: 'portal/minor/my',
        name: 'PortalMyMinor',
        component: () => import('@/views/portal/minor/MyMinorView.vue'),
        meta: { title: '我的辅修项目', roles: ['STUDENT'] }
      },
      {
        path: 'portal/minor/extends',
        name: 'PortalMinorExtends',
        component: () => import('@/views/portal/minor/ExtendView.vue'),
        meta: { title: '辅修延长申请', roles: ['STUDENT'] }
      },
      {
        path: 'portal/applications',
        name: 'PortalApplications',
        component: () => import('@/views/portal/application/ApplicationCenterView.vue'),
        meta: { title: '申请中心', roles: ['STUDENT'] }
      },
      {
        path: 'portal/student-status',
        name: 'MyStudentStatus',
        component: () => import('@/views/portal/student/MyStudentStatusView.vue'),
        meta: { title: '我的学籍', roles: ['STUDENT'] }
      },
      {
        path: 'portal/warnings',
        name: 'MyWarnings',
        component: () => import('@/views/portal/warning/MyWarningsView.vue'),
        meta: { title: '学业预警', roles: ['STUDENT'] }
      },
      {
        path: 'portal/notices',
        name: 'PortalNotices',
        component: () => import('@/views/portal/cms/NoticeCenterView.vue'),
        meta: { title: '通知中心', roles: ['STUDENT', 'TEACHER'] }
      },
      {
        path: 'portal/guides',
        name: 'PortalGuides',
        component: () => import('@/views/portal/cms/GuideCenterView.vue'),
        meta: { title: '办事指南', roles: ['STUDENT', 'TEACHER'] }
      },
      {
        path: 'portal/contacts',
        name: 'PortalContacts',
        component: () => import('@/views/portal/cms/ContactCenterView.vue'),
        meta: { title: '联系方式', roles: ['STUDENT', 'TEACHER'] }
      },
      {
        path: 'portal/messages',
        name: 'PortalMessages',
        component: () => import('@/views/portal/cms/MyMessagesView.vue'),
        meta: { title: '我的留言', roles: ['STUDENT', 'TEACHER'] }
      },
      {
        path: 'portal/teacher-home',
        name: 'TeacherHome',
        component: () => import('@/views/portal/TeacherHomeView.vue'),
        meta: { title: '我的课程', roles: ['TEACHER'] }
      },
      {
        path: 'portal/teacher/classes',
        name: 'TeacherClasses',
        component: () => import('@/views/portal/teacher/TeacherClassesView.vue'),
        meta: { title: '我的教学班', roles: ['TEACHER'] }
      },
      {
        path: 'portal/teacher/applies',
        name: 'TeacherApplies',
        component: () => import('@/views/portal/teacher/TeacherAppliesView.vue'),
        meta: { title: '我的教学申请', roles: ['TEACHER'] }
      },
      {
        path: 'portal/teacher/grades',
        name: 'TeacherGradeEntry',
        component: () => import('@/views/portal/teacher/MyGradeEntryView.vue'),
        meta: { title: '我的课程成绩录入', roles: ['TEACHER'] }
      },
      {
        path: 'portal/teacher/eval-results',
        name: 'TeacherEvalResults',
        component: () => import('@/views/portal/teacher/MyEvalResultView.vue'),
        meta: { title: '我的评教结果', roles: ['TEACHER'] }
      },
      {
        path: 'portal/teacher/invigilation',
        name: 'TeacherInvigilation',
        component: () => import('@/views/portal/teacher/MyInvigilationView.vue'),
        meta: { title: '我的监考', roles: ['TEACHER'] }
      },
      {
        path: 'portal/dashboard',
        name: 'PortalDashboard',
        component: () => import('@/views/portal/DashboardView.vue'),
        meta: { title: '我的看板' }
      },
      {
        path: 'portal/rag',
        name: 'PortalRag',
        component: () => import('@/views/portal/RagChatView.vue'),
        meta: { title: '智能教务问答' }
      },
      {
        path: 'portal/forbidden',
        name: 'Forbidden',
        component: () => import('@/views/ForbiddenView.vue'),
        meta: { title: '暂无权限' }
      }
    ]
  },
  {
    path: '/admin',
    component: () => import('@/layouts/AdminLayout.vue'),
    redirect: '/admin/dashboard',
    meta: { roles: ADMIN_ROLES },
    children: [
      {
        path: 'base/org',
        name: 'AdminOrg',
        component: () => import('@/views/admin/OrgView.vue'),
        meta: { title: '组织架构', roles: ADMIN_ROLES }
      },
      {
        path: 'base/terms',
        name: 'AdminTerms',
        component: () => import('@/views/admin/TermsView.vue'),
        meta: { title: '学期与校历', roles: ADMIN_ROLES }
      },
      {
        path: 'base/courses',
        name: 'AdminCourses',
        component: () => import('@/views/admin/CoursesView.vue'),
        meta: { title: '课程管理', roles: ADMIN_ROLES }
      },
      {
        path: 'base/classrooms',
        name: 'AdminClassrooms',
        component: () => import('@/views/admin/ClassroomsView.vue'),
        meta: { title: '教室管理', roles: ADMIN_ROLES }
      },
      {
        path: 'base/teachers',
        name: 'AdminTeachers',
        component: () => import('@/views/admin/TeachersView.vue'),
        meta: { title: '教师管理', roles: ADMIN_ROLES }
      },
      {
        path: 'teaching/plans',
        name: 'AdminTeachingPlans',
        component: () => import('@/views/admin/teaching/PlansView.vue'),
        meta: { title: '开课计划', roles: ADMIN_ROLES }
      },
      {
        path: 'teaching/classes',
        name: 'AdminTeachingClasses',
        component: () => import('@/views/admin/teaching/ClassesView.vue'),
        meta: { title: '教学班管理', roles: ADMIN_ROLES }
      },
      {
        path: 'teaching/schedule',
        name: 'AdminTeachingSchedule',
        component: () => import('@/views/admin/teaching/ScheduleView.vue'),
        meta: { title: '排课工作台', roles: ADMIN_ROLES }
      },
      {
        path: 'teaching/adjusts',
        name: 'AdminTeachingAdjusts',
        component: () => import('@/views/admin/teaching/AdjustsView.vue'),
        meta: { title: '调停课管理', roles: ADMIN_ROLES }
      },
      {
        path: 'teaching/borrows',
        name: 'AdminTeachingBorrows',
        component: () => import('@/views/admin/teaching/BorrowsView.vue'),
        meta: { title: '教室借用', roles: ADMIN_ROLES }
      },
      {
        path: 'enrollment/rounds',
        name: 'AdminEnrollmentRounds',
        component: () => import('@/views/admin/enrollment/RoundsView.vue'),
        meta: { title: '选课轮次', roles: ADMIN_ROLES }
      },
      {
        path: 'enrollment/monitor',
        name: 'AdminEnrollmentMonitor',
        component: () => import('@/views/admin/enrollment/MonitorView.vue'),
        meta: { title: '选课监控', roles: ADMIN_ROLES }
      },
      {
        path: 'enrollment/lottery',
        name: 'AdminEnrollmentLottery',
        component: () => import('@/views/admin/enrollment/LotteryView.vue'),
        meta: { title: '抽签管理', roles: ADMIN_ROLES }
      },
      {
        path: 'enrollment/withdraws',
        name: 'AdminEnrollmentWithdraws',
        component: () => import('@/views/admin/enrollment/WithdrawsView.vue'),
        meta: { title: '退选审批', roles: ADMIN_ROLES }
      },
      {
        path: 'enrollment/fees',
        name: 'AdminEnrollmentFees',
        component: () => import('@/views/admin/enrollment/FeesView.vue'),
        meta: { title: '收费管理', roles: ADMIN_ROLES }
      },
      {
        path: 'enrollment/textbooks',
        name: 'AdminEnrollmentTextbooks',
        component: () => import('@/views/admin/enrollment/TextbooksView.vue'),
        meta: { title: '教材订单', roles: ADMIN_ROLES }
      },
      {
        path: 'grades/entry',
        name: 'AdminGradeEntry',
        component: () => import('@/views/admin/grade/EntryView.vue'),
        meta: { title: '成绩录入管理', roles: ADMIN_ROLES }
      },
      {
        path: 'grades/audit',
        name: 'AdminGradeAudit',
        component: () => import('@/views/admin/grade/AuditView.vue'),
        meta: { title: '成绩审核', roles: ADMIN_ROLES }
      },
      {
        path: 'grades/change',
        name: 'AdminGradeChange',
        component: () => import('@/views/admin/grade/ChangeView.vue'),
        meta: { title: '成绩修改申请', roles: ADMIN_ROLES }
      },
      {
        path: 'eval/manage',
        name: 'AdminEvalManage',
        component: () => import('@/views/admin/grade/EvalManageView.vue'),
        meta: { title: '评教管理', roles: ADMIN_ROLES }
      },
      {
        path: 'exams/arrangements',
        name: 'AdminExamArrange',
        component: () => import('@/views/admin/exam/ExamArrangeView.vue'),
        meta: { title: '考试安排', roles: ADMIN_ROLES }
      },
      {
        path: 'exams/specials',
        name: 'AdminExamSpecials',
        component: () => import('@/views/admin/exam/SpecialApplyView.vue'),
        meta: { title: '补缓考管理', roles: ADMIN_ROLES }
      },
      {
        path: 'exams/unified',
        name: 'AdminExamUnified',
        component: () => import('@/views/admin/exam/UnifiedScoreView.vue'),
        meta: { title: '统考成绩', roles: ADMIN_ROLES }
      },
      {
        path: 'exams/statistics',
        name: 'AdminExamStatistics',
        component: () => import('@/views/admin/exam/ExamStatsView.vue'),
        meta: { title: '考试统计', roles: ADMIN_ROLES }
      },
      {
        path: 'plans',
        name: 'AdminPlans',
        component: () => import('@/views/admin/PlansView.vue'),
        meta: { title: '培养方案', roles: ADMIN_ROLES }
      },
      {
        path: 'plans/:id',
        name: 'AdminPlanEditor',
        component: () => import('@/views/admin/PlanEditorView.vue'),
        meta: { title: '方案编辑', roles: ADMIN_ROLES }
      },
      {
        path: 'competitions',
        name: 'AdminCompetitions',
        component: () => import('@/views/admin/competition/CompetitionManageView.vue'),
        meta: { title: '竞赛管理', roles: ADMIN_ROLES }
      },
      {
        path: 'competitions/registrations',
        name: 'AdminCompetitionRegistrations',
        component: () => import('@/views/admin/competition/RegistrationAuditView.vue'),
        meta: { title: '竞赛报名审核', roles: ADMIN_ROLES }
      },
      {
        path: 'competitions/awards',
        name: 'AdminCompetitionAwards',
        component: () => import('@/views/admin/competition/AwardManageView.vue'),
        meta: { title: '获奖与学分', roles: ADMIN_ROLES }
      },
      {
        path: 'competitions/rules',
        name: 'AdminCompetitionRules',
        component: () => import('@/views/admin/competition/CreditRuleView.vue'),
        meta: { title: '竞赛学分规则', roles: ADMIN_ROLES }
      },
      {
        path: 'minor/programs',
        name: 'AdminMinorPrograms',
        component: () => import('@/views/admin/minor/ProgramsView.vue'),
        meta: { title: '微专业项目管理', roles: ADMIN_ROLES }
      },
      {
        path: 'minor/applications',
        name: 'AdminMinorApplications',
        component: () => import('@/views/admin/minor/ApplicationsView.vue'),
        meta: { title: '微专业申请审核', roles: ADMIN_ROLES }
      },
      {
        path: 'minor/extends',
        name: 'AdminMinorExtends',
        component: () => import('@/views/admin/minor/ExtendsView.vue'),
        meta: { title: '延长修读审批', roles: ADMIN_ROLES }
      },
      {
        path: 'workflow/center',
        name: 'AdminWorkflowCenter',
        component: () => import('@/views/admin/workflow/WorkflowCenterView.vue'),
        meta: { title: '申请审批中心', roles: ADMIN_ROLES }
      },
      {
        path: 'student/students',
        name: 'AdminStudents',
        component: () => import('@/views/admin/student/StudentsView.vue'),
        meta: { title: '学生主档', roles: ADMIN_ROLES }
      },
      {
        path: 'student/registers',
        name: 'AdminStudentRegisters',
        component: () => import('@/views/admin/student/RegistersView.vue'),
        meta: { title: '学期注册', roles: ADMIN_ROLES }
      },
      {
        path: 'student/status-changes',
        name: 'AdminStudentStatusChanges',
        component: () => import('@/views/admin/student/StatusChangesView.vue'),
        meta: { title: '学籍异动', roles: ADMIN_ROLES }
      },
      {
        path: 'student/graduation',
        name: 'AdminStudentGraduation',
        component: () => import('@/views/admin/student/GraduationView.vue'),
        meta: { title: '毕业审核', roles: ADMIN_ROLES }
      },
      {
        path: 'student/certificates',
        name: 'AdminStudentCertificates',
        component: () => import('@/views/admin/student/CertificatesView.vue'),
        meta: { title: '毕业与结业证书', roles: ADMIN_ROLES }
      },
      {
        path: 'warnings',
        name: 'AdminWarnings',
        component: () => import('@/views/admin/warning/WarningCenterView.vue'),
        meta: { title: '学业预警', roles: ADMIN_ROLES }
      },
      {
        path: 'dashboard',
        name: 'AdminDashboard',
        component: () => import('@/views/admin/dashboard/DashboardOverviewView.vue'),
        meta: { title: '数据看板', roles: ADMIN_ROLES }
      },
      {
        path: 'dashboard/grades',
        name: 'AdminDashboardGrades',
        component: () => import('@/views/admin/dashboard/GradeAnalysisView.vue'),
        meta: { title: '成绩分析', roles: ADMIN_ROLES }
      },
      {
        path: 'dashboard/gpa',
        name: 'AdminDashboardGpa',
        component: () => import('@/views/admin/dashboard/GpaAnalysisView.vue'),
        meta: { title: 'GPA 分析', roles: ADMIN_ROLES }
      },
      {
        path: 'dashboard/retakes',
        name: 'AdminDashboardRetakes',
        component: () => import('@/views/admin/dashboard/RetakeTrendView.vue'),
        meta: { title: '重修趋势', roles: ADMIN_ROLES }
      },
      {
        path: 'dashboard/warnings',
        name: 'AdminDashboardWarnings',
        component: () => import('@/views/admin/dashboard/WarningDashboardView.vue'),
        meta: { title: '预警看板', roles: ADMIN_ROLES }
      },
      {
        path: 'dashboard/credits',
        name: 'AdminDashboardCredits',
        component: () => import('@/views/admin/dashboard/CreditStructureView.vue'),
        meta: { title: '学分结构', roles: ADMIN_ROLES }
      },
      {
        path: 'dashboard/selection',
        name: 'AdminDashboardSelection',
        component: () => import('@/views/admin/dashboard/SelectionHeatView.vue'),
        meta: { title: '选课热度', roles: ADMIN_ROLES }
      },
      {
        path: 'cms/notices',
        name: 'AdminCmsNotices',
        component: () => import('@/views/admin/cms/NoticeManageView.vue'),
        meta: { title: '通知管理', roles: ADMIN_ROLES }
      },
      {
        path: 'cms/guides',
        name: 'AdminCmsGuides',
        component: () => import('@/views/admin/cms/GuideManageView.vue'),
        meta: { title: '办事指南管理', roles: ADMIN_ROLES }
      },
      {
        path: 'cms/contacts',
        name: 'AdminCmsContacts',
        component: () => import('@/views/admin/cms/ContactManageView.vue'),
        meta: { title: '联系方式管理', roles: ADMIN_ROLES }
      },
      {
        path: 'cms/messages',
        name: 'AdminCmsMessages',
        component: () => import('@/views/admin/cms/MessageManageView.vue'),
        meta: { title: '留言管理', roles: ADMIN_ROLES }
      },
      {
        path: 'system/users',
        name: 'AdminSystemUsers',
        component: () => import('@/views/admin/system/UserManageView.vue'),
        meta: { title: '用户管理', roles: ['SUPER_ADMIN', 'ADMIN'] }
      },
      {
        path: 'system/roles',
        name: 'AdminSystemRoles',
        component: () => import('@/views/admin/system/RoleManageView.vue'),
        meta: { title: '角色管理', roles: ['SUPER_ADMIN', 'ADMIN'] }
      },
      {
        path: 'system/menus',
        name: 'AdminSystemMenus',
        component: () => import('@/views/admin/system/MenuManageView.vue'),
        meta: { title: '菜单管理', roles: ['SUPER_ADMIN', 'ADMIN'] }
      },
      {
        path: 'system/dicts',
        name: 'AdminSystemDicts',
        component: () => import('@/views/admin/system/DictManageView.vue'),
        meta: { title: '数据字典', roles: ['SUPER_ADMIN', 'ADMIN'] }
      },
      {
        path: 'system/rules',
        name: 'AdminSystemRules',
        component: () => import('@/views/admin/system/RuleConfigView.vue'),
        meta: { title: '规则参数', roles: ['SUPER_ADMIN', 'ADMIN'] }
      },
      {
        path: 'system/oper-logs',
        name: 'AdminSystemOperLogs',
        component: () => import('@/views/admin/system/OperLogView.vue'),
        meta: { title: '操作日志', roles: ['SUPER_ADMIN', 'ADMIN', 'ACADEMIC_ADMIN'] }
      },
      {
        path: 'system/login-logs',
        name: 'AdminSystemLoginLogs',
        component: () => import('@/views/admin/system/LoginLogView.vue'),
        meta: { title: '登录日志', roles: ['SUPER_ADMIN', 'ADMIN', 'ACADEMIC_ADMIN'] }
      },
      {
        path: 'rag',
        name: 'AdminRag',
        component: () => import('@/views/admin/rag/KnowledgeManageView.vue'),
        meta: { title: '知识库管理', roles: ADMIN_ROLES }
      }
    ]
  },
  {
    path: '/:pathMatch(.*)*',
    redirect: '/login'
  }
]

const router = createRouter({
  history: createWebHistory(),
  routes
})

router.beforeEach(async (to) => {
  const auth = useAuthStore()

  if (to.meta.public) {
    if (to.name === 'Login' && auth.isLogin) {
      const user = await auth.ensureUser()
      if (user) {
        return defaultRouteFor(user.userType)
      }
    }
    return true
  }

  if (!auth.isLogin) {
    return { name: 'Login', query: { redirect: to.fullPath } }
  }

  const user = await auth.ensureUser()
  if (!user) {
    return { name: 'Login', query: { redirect: to.fullPath } }
  }

  const roles = (to.meta.roles as string[] | undefined) ?? []
  if (roles.length > 0 && !roles.includes(user.userType)) {
    // 管理员误入师生端页面时回管理端首页，而不是停留在“暂无权限”空白页
    if (ADMIN_ROLES.includes(user.userType)) {
      return defaultRouteFor(user.userType)
    }
    return { name: 'Forbidden' }
  }

  // 管理员直接访问 /portal/forbidden 时也回管理端首页
  if (to.name === 'Forbidden' && ADMIN_ROLES.includes(user.userType)) {
    return defaultRouteFor(user.userType)
  }

  return true
})

/** 登录后的默认首页：学生/教师进门户，管理角色进管理端。 */
export function defaultRouteFor(userType: string): string {
  if (userType === 'TEACHER') return '/portal/teacher/classes'
  if (userType === 'STUDENT') return '/portal/profile'
  if (ADMIN_ROLES.includes(userType)) return '/admin/dashboard'
  return '/portal/forbidden'
}

export default router