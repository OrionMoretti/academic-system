import { createRouter, createWebHistory, type RouteRecordRaw } from 'vue-router'
import { useAuthStore } from '@/stores/auth'

/**
 * 模块 1 使用静态路由，路由守卫里再做一次角色校验。
 * 模块 14 接入后端菜单后，可把 children 改为 menu 动态 addRoute，
 * 页面组件路径与菜单 component 字段约定保持一致。
 */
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
        path: 'portal/teacher-home',
        name: 'TeacherHome',
        component: () => import('@/views/portal/TeacherHomeView.vue'),
        meta: { title: '我的课程', roles: ['TEACHER'] }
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
    path: '/:pathMatch(.*)*',
    redirect: '/portal/profile'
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
    return { name: 'Forbidden' }
  }

  return true
})

export function defaultRouteFor(userType: string): string {
  if (userType === 'TEACHER') return '/portal/teacher-home'
  if (userType === 'STUDENT') return '/portal/profile'
  return '/portal/forbidden'
}

export default router