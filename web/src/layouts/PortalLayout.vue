<template>
  <el-container class="layout">
    <el-aside width="220px" class="aside">
      <div class="brand">
        <div class="brand-logo">至</div>
        <div>
          <div class="brand-title">至诚教务</div>
          <div class="brand-sub">学生 / 教师服务</div>
        </div>
      </div>
      <el-menu
        :default-active="route.path"
        class="menu"
        background-color="#1f2d3d"
        text-color="#c0c4cc"
        active-text-color="#ffffff"
        router
      >
        <el-menu-item v-for="item in menuItems" :key="item.path" :index="item.path">
          <el-icon><component :is="item.icon" /></el-icon>
          <span>{{ item.title }}</span>
        </el-menu-item>
      </el-menu>
    </el-aside>

    <el-container>
      <el-header class="header">
        <div class="header-left">
          <span class="header-title">{{ route.meta.title || '个人中心' }}</span>
          <el-tag v-if="roleLabel" size="small" effect="plain">{{ roleLabel }}</el-tag>
        </div>
        <div class="header-right">
          <el-avatar :size="30" class="avatar">{{ avatarText }}</el-avatar>
          <span class="user-name">{{ auth.displayName }}</span>
          <el-button link type="danger" @click="handleLogout">退出登录</el-button>
        </div>
      </el-header>

      <el-main class="main">
        <router-view />
      </el-main>
    </el-container>
  </el-container>
</template>

<script setup lang="ts">
import { computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessageBox } from 'element-plus'
import {
  User,
  Reading,
  Wallet,
  TrendCharts,
  Notebook
} from '@element-plus/icons-vue'
import { useAuthStore } from '@/stores/auth'

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()

const menuItems = computed(() => {
  if (auth.isTeacher) {
    return [
      { path: '/portal/profile', title: '个人信息', icon: User },
      { path: '/portal/teacher-home', title: '我的课程', icon: Notebook }
    ]
  }
  if (auth.isStudent) {
    return [
      { path: '/portal/profile', title: '个人信息', icon: User },
      { path: '/portal/program', title: '培养计划', icon: Reading },
      { path: '/portal/credit-ledger', title: '学分账本', icon: Wallet },
      { path: '/portal/study-progress', title: '学业进度', icon: TrendCharts }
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
  display: flex;
  flex-direction: column;
  background: #1f2d3d;
}

.brand {
  height: 72px;
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 0 18px;
  color: #fff;
  border-bottom: 1px solid rgba(255, 255, 255, 0.08);
}

.brand-logo {
  width: 36px;
  height: 36px;
  line-height: 36px;
  text-align: center;
  border-radius: 8px;
  background: #409eff;
  font-weight: 700;
  font-size: 18px;
}

.brand-title {
  font-size: 16px;
  font-weight: 600;
}

.brand-sub {
  margin-top: 2px;
  font-size: 11px;
  color: #909399;
}

.menu {
  border-right: none;
  flex: 1;
}

.header {
  height: 60px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  background: #fff;
  border-bottom: 1px solid #ebeef5;
}

.header-left {
  display: flex;
  align-items: center;
  gap: 10px;
}

.header-title {
  font-size: 16px;
  font-weight: 600;
}

.header-right {
  display: flex;
  align-items: center;
  gap: 10px;
}

.avatar {
  background: #409eff;
  color: #fff;
}

.user-name {
  font-size: 14px;
  color: #303133;
}

.main {
  padding: 0;
  overflow-y: auto;
  background: #f5f7fa;
}
</style>