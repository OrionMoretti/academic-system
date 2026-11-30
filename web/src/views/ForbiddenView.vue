<template>
  <div class="page-container">
    <el-result icon="warning" title="暂未开放" sub-title="当前角色在模块 1 阶段只开放个人信息与教学信息查询，管理端功能将随模块 2-14 逐步接入。">
      <template #extra>
        <el-button type="primary" @click="goProfile">返回个人信息</el-button>
      </template>
    </el-result>
  </div>
</template>

<script setup lang="ts">
import { useRouter } from 'vue-router'

const router = useRouter()

function goProfile() {
  router.replace('/portal/profile')
}
</script>