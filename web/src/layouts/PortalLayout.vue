<template>
  <el-container class="layout">
    <el-aside width="252px" class="aside">
      <div class="brand">
        <div class="brand-logo">至</div>
        <div class="brand-text">
          <div class="brand-title">至诚教务</div>
          <div class="brand-sub">ACADEMIC PORTAL</div>
        </div>
      </div>

      <div class="menu-caption">工作台</div>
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
      </el-menu>

      <div class="aside-footer">
        <span class="status-dot"></span>
        <span>系统运行正常</span>
      </div>
    </el-aside>

    <el-container class="workspace">
      <el-header class="header">
        <div class="header-left">
          <div class="header-title">{{ route.meta.title || '个人中心' }}</div>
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
  Calendar,
  ChatDotRound,
  Collection,
  DataLine,
  Document,
  EditPen,
  Key,
  List,
  Medal,
  Notebook,
  Postcard,
  Reading,
  Refresh,
  Search,
  SwitchButton,
  Tickets,
  TrendCharts,
  Trophy,
  User,
  Wallet,
  Warning
} from '@element-plus/icons-vue'
import PasswordDialog from '@/components/PasswordDialog.vue'
import { useAuthStore } from '@/stores/auth'

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()
const showPassword = ref(false)

/** 公共信息菜单：通知、指南、联系方式、留言，学生与教师共用。 */
const cmsMenuItems = [
  { path: '/portal/notices', title: '通知中心', icon: Reading },
  { path: '/portal/guides', title: '办事指南', icon: Document },
  { path: '/portal/contacts', title: '联系方式', icon: Postcard },
  { path: '/portal/messages', title: '我的留言', icon: ChatDotRound }
]

const menuItems = computed(() => {
  if (auth.isTeacher) {
    return [
      { path: '/portal/profile', title: '个人信息', icon: User },
      { path: '/portal/dashboard', title: '我的看板', icon: DataLine },
      { path: '/portal/rag', title: '智能问答', icon: ChatDotRound },
      { path: '/portal/teacher-home', title: '我的课程', icon: Notebook },
      { path: '/portal/teacher/classes', title: '我的教学班', icon: Collection },
      { path: '/portal/teacher/grades', title: '成绩录入', icon: EditPen },
      { path: '/portal/teacher/eval-results', title: '评教结果', icon: DataLine },
      { path: '/portal/teacher/invigilation', title: '我的监考', icon: Calendar },
      { path: '/portal/teacher/applies', title: '我的教学申请', icon: Tickets },
      ...cmsMenuItems
    ]
  }
  if (auth.isStudent) {
    return [
      { path: '/portal/profile', title: '个人信息', icon: User },
      { path: '/portal/dashboard', title: '我的看板', icon: DataLine },
      { path: '/portal/rag', title: '智能问答', icon: ChatDotRound },
      { path: '/portal/program', title: '培养计划', icon: Reading },
      { path: '/portal/credit-ledger', title: '学分账本', icon: Wallet },
      { path: '/portal/study-progress', title: '学业进度', icon: TrendCharts },
      { path: '/portal/warnings', title: '学业预警', icon: Warning },
      { path: '/portal/student-status', title: '我的学籍', icon: Postcard },
      { path: '/portal/enrollment/select', title: '选课中心', icon: Search },
      { path: '/portal/enrollment/my', title: '我的选课', icon: List },
      { path: '/portal/enrollment/timetable', title: '我的课表', icon: Calendar },
      { path: '/portal/enrollment/retake', title: '重修申请', icon: Refresh },
      { path: '/portal/enrollment/fees', title: '账单教材', icon: Wallet },
      { path: '/portal/grades', title: '我的成绩', icon: Medal },
      { path: '/portal/grades/detail', title: '成绩明细', icon: Document },
      { path: '/portal/eval', title: '我的评教', icon: ChatDotRound },
      { path: '/portal/exams', title: '我的考试', icon: Calendar },
      { path: '/portal/exams/unified', title: '统考成绩', icon: Medal },
      { path: '/portal/competitions', title: '竞赛报名', icon: Trophy },
      { path: '/portal/competitions/my', title: '我的竞赛', icon: Medal },
      { path: '/portal/minor', title: '微专业与辅修', icon: Collection },
      { path: '/portal/minor/my', title: '我的辅修', icon: Medal },
      { path: '/portal/minor/extends', title: '延长申请', icon: Calendar },
      { path: '/portal/applications', title: '申请中心', icon: Tickets },
      ...cmsMenuItems
    ]
  }
  return [{ path: '/portal/profile', title: '个人信息', icon: User }]
})

const roleLabel = computed(() => {
  switch (auth.user?.userType) {
    case 'STUDENT':
      return '学生'
    case 'TEACHER':
      return '教师'
    case 'ADMIN':
      return '超级管理员'
    case 'ACADEMIC':
      return '教务管理员'
    case 'SECRETARY':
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
  font-size: 17px;
  font-weight: 700;
  letter-spacing: 1px;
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