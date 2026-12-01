<template>
  <el-container class="layout">
    <el-aside width="252px" class="aside">
      <div class="brand">
        <div class="brand-logo">至</div>
        <div class="brand-text">
          <div class="brand-title">至诚教务 · 管理端</div>
          <div class="brand-sub">ACADEMIC ADMIN</div>
        </div>
      </div>

      <div class="menu-caption">基础数据</div>
      <el-menu
        :default-active="route.path"
        class="menu"
        background-color="transparent"
        text-color="rgba(226, 236, 255, 0.72)"
        active-text-color="#ffffff"
        router
      >
        <el-menu-item v-for="item in menuItems" :key="item.path" :index="item.path">
          <el-icon><component :is="item.icon" /></el-icon>
          <span>{{ item.title }}</span>
        </el-menu-item>
        <el-menu-item-group title="数据看板">
          <el-menu-item v-for="item in dashboardItems" :key="item.path" :index="item.path">
            <el-icon><component :is="item.icon" /></el-icon>
            <span>{{ item.title }}</span>
          </el-menu-item>
        </el-menu-item-group>
        <el-menu-item-group title="教学运行">
          <el-menu-item v-for="item in teachingItems" :key="item.path" :index="item.path">
            <el-icon><component :is="item.icon" /></el-icon>
            <span>{{ item.title }}</span>
          </el-menu-item>
        </el-menu-item-group>
        <el-menu-item-group title="选课管理">
          <el-menu-item v-for="item in enrollmentItems" :key="item.path" :index="item.path">
            <el-icon><component :is="item.icon" /></el-icon>
            <span>{{ item.title }}</span>
          </el-menu-item>
        </el-menu-item-group>
      <el-menu-item-group title="成绩与评教">
          <el-menu-item v-for="item in gradeItems" :key="item.path" :index="item.path">
            <el-icon><component :is="item.icon" /></el-icon>
            <span>{{ item.title }}</span>
          </el-menu-item>
        </el-menu-item-group>
        <el-menu-item-group title="考试与统考">
          <el-menu-item v-for="item in examItems" :key="item.path" :index="item.path">
            <el-icon><component :is="item.icon" /></el-icon>
            <span>{{ item.title }}</span>
          </el-menu-item>
        </el-menu-item-group>
        <el-menu-item-group title="竞赛管理">
          <el-menu-item v-for="item in competitionItems" :key="item.path" :index="item.path">
            <el-icon><component :is="item.icon" /></el-icon>
            <span>{{ item.title }}</span>
          </el-menu-item>
        </el-menu-item-group>
        <el-menu-item-group title="微专业与辅修">
          <el-menu-item v-for="item in minorItems" :key="item.path" :index="item.path">
            <el-icon><component :is="item.icon" /></el-icon>
            <span>{{ item.title }}</span>
          </el-menu-item>
        </el-menu-item-group>
        <el-menu-item-group title="学籍管理">
          <el-menu-item v-for="item in studentItems" :key="item.path" :index="item.path">
            <el-icon><component :is="item.icon" /></el-icon>
            <span>{{ item.title }}</span>
          </el-menu-item>
        </el-menu-item-group>
        <el-menu-item-group title="学业预警">
          <el-menu-item v-for="item in warningItems" :key="item.path" :index="item.path">
            <el-icon><component :is="item.icon" /></el-icon>
            <span>{{ item.title }}</span>
          </el-menu-item>
        </el-menu-item-group>
        <el-menu-item-group title="申请与审批">
          <el-menu-item v-for="item in workflowItems" :key="item.path" :index="item.path">
            <el-icon><component :is="item.icon" /></el-icon>
            <span>{{ item.title }}</span>
          </el-menu-item>
        </el-menu-item-group>
        <el-menu-item-group title="公共信息">
          <el-menu-item v-for="item in cmsItems" :key="item.path" :index="item.path">
            <el-icon><component :is="item.icon" /></el-icon>
            <span>{{ item.title }}</span>
          </el-menu-item>
        </el-menu-item-group>
        <el-menu-item-group title="智能问答">
          <el-menu-item v-for="item in ragItems" :key="item.path" :index="item.path">
            <el-icon><component :is="item.icon" /></el-icon>
            <span>{{ item.title }}</span>
          </el-menu-item>
        </el-menu-item-group>
        <el-menu-item-group title="系统管理">
          <el-menu-item v-for="item in systemItems" :key="item.path" :index="item.path">
            <el-icon><component :is="item.icon" /></el-icon>
            <span>{{ item.title }}</span>
          </el-menu-item>
        </el-menu-item-group>
      </el-menu>

      <div class="aside-footer">
        <span class="status-dot"></span>
        <span>教务服务运行中</span>
      </div>
    </el-aside>

    <el-container class="workspace">
      <el-header class="header">
        <div class="header-left">
          <div class="header-title">{{ route.meta.title || '管理端' }}</div>
          <el-tag v-if="roleLabel" class="role-pill" size="small" effect="plain">{{ roleLabel }}</el-tag>
        </div>

        <div class="header-right">
          <div class="user-meta">
            <span class="user-name">{{ auth.displayName }}</span>
            <span class="user-account">{{ auth.user?.username }}</span>
          </div>
          <el-avatar :size="36" class="avatar">{{ avatarText }}</el-avatar>
          <el-tooltip content="修改密码" placement="bottom">
            <el-button class="logout-button" circle text @click="showPassword = true">
              <el-icon><Key /></el-icon>
            </el-button>
          </el-tooltip>
          <el-tooltip content="退出登录" placement="bottom">
            <el-button class="logout-button" circle text @click="handleLogout">
              <el-icon><SwitchButton /></el-icon>
            </el-button>
          </el-tooltip>
        </div>
      </el-header>

      <el-main class="main">
        <router-view v-slot="{ Component }">
          <transition name="fade-slide" mode="out-in">
            <component :is="Component" />
          </transition>
        </router-view>
      </el-main>
    </el-container>
    <PasswordDialog v-model="showPassword" />
  </el-container>
</template>

<script setup lang="ts">
import { computed, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessageBox } from 'element-plus'
import {
  Box,
  Calendar,
  ChatDotRound,
  Checked,
  Coin,
  Collection,
  DataAnalysis,
  Document,
  DocumentChecked,
  Edit,
  EditPen,
  House,
  Key,
  Medal,
  Memo,
  OfficeBuilding,
  Reading,
  SwitchButton,
  Tickets,
  Trophy,
  User,
  Warning
} from '@element-plus/icons-vue'
import PasswordDialog from '@/components/PasswordDialog.vue'
import { useAuthStore } from '@/stores/auth'

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()
const showPassword = ref(false)

const menuItems = [
  { path: '/admin/base/org', title: '组织架构', icon: OfficeBuilding },
  { path: '/admin/base/terms', title: '学期与校历', icon: Calendar },
  { path: '/admin/base/courses', title: '课程管理', icon: Reading },
  { path: '/admin/base/classrooms', title: '教室管理', icon: House },
  { path: '/admin/base/teachers', title: '教师管理', icon: User },
  { path: '/admin/plans', title: '培养方案', icon: Document }
]

/** 数据看板：总览与关键指标分析。 */
const dashboardItems = [
  { path: '/admin/dashboard', title: '看板总览', icon: DataAnalysis },
  { path: '/admin/dashboard/grades', title: '成绩分析', icon: DocumentChecked },
  { path: '/admin/dashboard/gpa', title: 'GPA 分析', icon: Medal },
  { path: '/admin/dashboard/retakes', title: '重修趋势', icon: Edit },
  { path: '/admin/dashboard/warnings', title: '预警看板', icon: Warning },
  { path: '/admin/dashboard/credits', title: '学分结构', icon: Collection },
  { path: '/admin/dashboard/selection', title: '选课热度', icon: Trophy }
]

const teachingItems = [
  { path: '/admin/teaching/plans', title: '开课计划', icon: Document },
  { path: '/admin/teaching/classes', title: '教学班管理', icon: Collection },
  { path: '/admin/teaching/schedule', title: '排课工作台', icon: Calendar },
  { path: '/admin/teaching/adjusts', title: '调停课管理', icon: Memo },
  { path: '/admin/teaching/borrows', title: '教室借用', icon: Tickets }
]

const enrollmentItems = [
  { path: '/admin/enrollment/rounds', title: '选课轮次', icon: Calendar },
  { path: '/admin/enrollment/monitor', title: '选课监控', icon: DataAnalysis },
  { path: '/admin/enrollment/lottery', title: '抽签管理', icon: Trophy },
  { path: '/admin/enrollment/withdraws', title: '退选审批', icon: Checked },
  { path: '/admin/enrollment/fees', title: '收费管理', icon: Coin },
  { path: '/admin/enrollment/textbooks', title: '教材订单', icon: Box }
]

const gradeItems = [
  { path: '/admin/grades/entry', title: '成绩录入管理', icon: EditPen },
  { path: '/admin/grades/audit', title: '成绩审核', icon: Checked },
  { path: '/admin/grades/change', title: '成绩修改申请', icon: Edit },
  { path: '/admin/eval/manage', title: '评教管理', icon: DocumentChecked }
]

/** 考试与统考菜单：考试安排、补缓考管理、统考成绩、考试统计 */
const examItems = [
  { path: '/admin/exams/arrangements', title: '考试安排', icon: Calendar },
  { path: '/admin/exams/specials', title: '补缓考管理', icon: Tickets },
  { path: '/admin/exams/unified', title: '统考成绩', icon: DocumentChecked },
  { path: '/admin/exams/statistics', title: '考试统计', icon: DataAnalysis }
]

/** 竞赛管理菜单：竞赛项目、报名审核、获奖与学分、学分规则 */
const competitionItems = [
  { path: '/admin/competitions', title: '竞赛管理', icon: Trophy },
  { path: '/admin/competitions/registrations', title: '报名审核', icon: Checked },
  { path: '/admin/competitions/awards', title: '获奖与学分', icon: Medal },
  { path: '/admin/competitions/rules', title: '学分规则', icon: DataAnalysis }
]

/** 微专业与辅修菜单：项目管理、申请审核、延长审批 */
const minorItems = [
  { path: '/admin/minor/programs', title: '项目管理', icon: Collection },
  { path: '/admin/minor/applications', title: '申请审核', icon: Checked },
  { path: '/admin/minor/extends', title: '延长审批', icon: Memo }
]

/** 统一申请与审批中心：流程定义、待办审批、实例台账。 */
const workflowItems = [
  { path: '/admin/workflow/center', title: '申请审批中心', icon: Tickets }
]

/** 公共信息：通知、办事指南、联系方式、留言管理。 */
const cmsItems = [
  { path: '/admin/cms/notices', title: '通知管理', icon: Reading },
  { path: '/admin/cms/guides', title: '办事指南', icon: Document },
  { path: '/admin/cms/contacts', title: '联系方式', icon: OfficeBuilding },
  { path: '/admin/cms/messages', title: '留言管理', icon: Tickets }
]

/** 智能问答：知识库维护与切片重建。 */
const ragItems = [
  { path: '/admin/rag', title: '知识库管理', icon: ChatDotRound }
]

/** 系统管理：账号、角色、菜单、字典、规则参数与审计日志。 */
const systemItems = [
  { path: '/admin/system/users', title: '用户管理', icon: User },
  { path: '/admin/system/roles', title: '角色管理', icon: Collection },
  { path: '/admin/system/menus', title: '菜单管理', icon: Memo },
  { path: '/admin/system/dicts', title: '数据字典', icon: Tickets },
  { path: '/admin/system/rules', title: '规则参数', icon: EditPen },
  { path: '/admin/system/oper-logs', title: '操作日志', icon: Document },
  { path: '/admin/system/login-logs', title: '登录日志', icon: Key }
]

/** 学籍管理：学生主档、学期注册、学籍异动、毕业审核、证书。 */
const studentItems = [
  { path: '/admin/student/students', title: '学生主档', icon: User },
  { path: '/admin/student/registers', title: '学期注册', icon: Checked },
  { path: '/admin/student/status-changes', title: '学籍异动', icon: Memo },
  { path: '/admin/student/graduation', title: '毕业审核', icon: DocumentChecked },
  { path: '/admin/student/certificates', title: '毕业与结业证书', icon: Medal }
]

/** 学业预警：批次跑批、预警名单、跟进通知。 */
const warningItems = [
  { path: '/admin/warnings', title: '学业预警', icon: Warning }
]

const roleLabel = computed(() => {
  switch (auth.user?.userType) {
    case 'ADMIN':
    case 'SUPER_ADMIN':
      return '超级管理员'
    case 'ACADEMIC':
    case 'ACADEMIC_ADMIN':
      return '教务管理员'
    case 'SECRETARY':
    case 'DEPT_SECRETARY':
      return '系部教学秘书'
    default:
      return ''
  }
})

const avatarText = computed(() => auth.displayName.slice(0, 1))

async function handleLogout() {
  await ElMessageBox.confirm('确定退出登录吗？', '提示', {
    type: 'warning',
    confirmButtonText: '退出',
    cancelButtonText: '取消'
  })
  await auth.logout()
  await router.replace('/login')
}
</script>

<style scoped>
.layout {
  height: 100%;
}

.aside {
  position: relative;
  display: flex;
  flex-direction: column;
  overflow: hidden;
  background: linear-gradient(165deg, #0a1d47 0%, #102f6d 52%, #091a3d 100%);
}

.aside::before {
  content: '';
  position: absolute;
  top: -120px;
  right: -110px;
  width: 280px;
  height: 280px;
  border-radius: 50%;
  background: radial-gradient(circle, rgba(79, 140, 255, 0.32), transparent 68%);
  pointer-events: none;
}

.aside::after {
  content: '';
  position: absolute;
  bottom: -100px;
  left: -80px;
  width: 240px;
  height: 240px;
  border-radius: 50%;
  background: radial-gradient(circle, rgba(20, 184, 212, 0.18), transparent 70%);
  pointer-events: none;
}

.brand {
  position: relative;
  z-index: 1;
  height: 88px;
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 0 22px;
}

.brand-logo {
  width: 42px;
  height: 42px;
  line-height: 42px;
  flex: 0 0 auto;
  border-radius: 13px;
  text-align: center;
  color: #fff;
  font-size: 20px;
  font-weight: 700;
  background: linear-gradient(135deg, #4f8cff, #14b8d4);
  box-shadow: 0 10px 24px rgba(20, 184, 212, 0.26);
}

.brand-title {
  color: #fff;
  font-size: 16px;
  font-weight: 700;
  letter-spacing: 0.5px;
}

.brand-sub {
  margin-top: 3px;
  color: rgba(189, 208, 243, 0.58);
  font-size: 9px;
  letter-spacing: 1.8px;
}

.menu-caption {
  position: relative;
  z-index: 1;
  padding: 10px 24px 8px;
  color: rgba(189, 208, 243, 0.44);
  font-size: 11px;
  letter-spacing: 2px;
}

.menu {
  position: relative;
  z-index: 1;
  flex: 1;
  padding: 0 12px;
  border-right: none;
  overflow-y: auto;
}

.menu :deep(.el-menu-item-group__title) {
  padding: 14px 14px 6px !important;
  color: rgba(189, 208, 243, 0.44);
  font-size: 11px;
  letter-spacing: 2px;
}

.menu :deep(.el-menu-item) {
  height: 46px;
  margin: 4px 0;
  padding: 0 14px !important;
  border-radius: 12px;
  font-size: 14px;
  transition: background 0.2s ease, transform 0.2s ease;
}

.menu :deep(.el-menu-item:hover) {
  background: rgba(255, 255, 255, 0.07);
  transform: translateX(2px);
}

.menu :deep(.el-menu-item.is-active) {
  background: linear-gradient(100deg, rgba(79, 140, 255, 0.95), rgba(20, 184, 212, 0.62));
  box-shadow: 0 10px 24px rgba(10, 35, 90, 0.35);
}

.menu :deep(.el-menu-item .el-icon) {
  margin-right: 10px;
  font-size: 17px;
}

.aside-footer {
  position: relative;
  z-index: 1;
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 18px 24px 22px;
  color: rgba(189, 208, 243, 0.52);
  font-size: 11px;
}

.status-dot {
  width: 7px;
  height: 7px;
  border-radius: 50%;
  background: #34d399;
  box-shadow: 0 0 0 4px rgba(52, 211, 153, 0.12);
}

:global(html), :global(body), :global(#app) { width: 100%; overflow-x: hidden; }

.workspace {
  min-width: 0;
  background: transparent;
}

.header {
  position: relative;
  z-index: 5;
  height: 72px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 0 32px;
  background: rgba(255, 255, 255, 0.72);
  border-bottom: 1px solid rgba(24, 47, 92, 0.06);
  backdrop-filter: blur(16px);
}

.header-left {
  display: flex;
  align-items: center;
  gap: 12px;
}

.header-title {
  color: var(--jwc-ink);
  font-size: 18px;
  font-weight: 700;
}

.role-pill {
  border: none;
  background: rgba(47, 107, 255, 0.09);
  color: var(--jwc-brand-deep);
}

.header-right {
  display: flex;
  align-items: center;
  gap: 12px;
}

.user-meta {
  display: flex;
  flex-direction: column;
  align-items: flex-end;
  line-height: 1.25;
}

.user-name {
  color: var(--jwc-ink);
  font-size: 14px;
  font-weight: 600;
}

.user-account {
  color: var(--jwc-muted);
  font-size: 11px;
}

.avatar {
  background: linear-gradient(135deg, var(--jwc-brand), var(--jwc-cyan));
  color: #fff;
  font-weight: 600;
  box-shadow: 0 8px 18px rgba(47, 107, 255, 0.24);
}

.logout-button {
  color: var(--jwc-muted);
}

.logout-button:hover {
  color: #ef4444;
  background: rgba(239, 68, 68, 0.08);
}

.main {
  padding: 0;
  overflow-y: auto;
  overflow-x: hidden;
  background: transparent;
}

@media (max-width: 900px) {
  .aside {
    width: 84px !important;
  }

  .brand {
    justify-content: center;
    padding: 0;
  }

  .brand-text,
  .menu-caption,
  .aside-footer {
    display: none;
  }

  .menu {
    padding: 0 10px;
  }

  .menu :deep(.el-menu-item) {
    justify-content: center;
    padding: 0 !important;
  }

  .menu :deep(.el-menu-item span) {
    display: none;
  }

  .menu :deep(.el-menu-item .el-icon) {
    margin-right: 0;
  }

  .header {
    padding: 0 18px;
  }

  .user-meta {
    display: none;
  }
}
</style>