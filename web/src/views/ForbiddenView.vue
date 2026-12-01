<template>
  <div class="page-container">
    <el-result
      icon="warning"
      title="暂无权限"
      :sub-title="`当前账号（${auth.user?.realName || auth.user?.username || '未登录'}）无权访问该页面，请从左侧菜单进入有权限的功能。`"
    >
      <template #extra>
        <el-button type="primary" @click="goHome">返回首页</el-button>
      </template>
    </el-result>
  </div>
</template>

<script setup lang="ts">
import { useRouter } from 'vue-router'
import { useAuthStore } from '@/stores/auth'
import { defaultRouteFor } from '@/router'

const router = useRouter()
const auth = useAuthStore()

function goHome() {
  router.replace(defaultRouteFor(auth.user?.userType || 'STUDENT'))
}
</script>