<template>
  <div class="login-page">
    <div class="login-panel">
      <div class="login-brand">
        <div class="logo">至</div>
        <h1>福州大学至诚学院</h1>
        <p>教务管理系统 · 学生 / 教师服务</p>
      </div>

      <el-form ref="formRef" :model="form" :rules="rules" label-width="0" @keyup.enter="handleLogin">
        <el-form-item prop="username">
          <el-input v-model="form.username" size="large" placeholder="学号 / 工号 / 用户名" clearable>
            <template #prefix>
              <el-icon><User /></el-icon>
            </template>
          </el-input>
        </el-form-item>
        <el-form-item prop="password">
          <el-input
            v-model="form.password"
            size="large"
            type="password"
            placeholder="密码"
            show-password
            clearable
          >
            <template #prefix>
              <el-icon><Lock /></el-icon>
            </template>
          </el-input>
        </el-form-item>
        <el-button type="primary" size="large" class="login-button" :loading="auth.loading" @click="handleLogin">
          登 录
        </el-button>
      </el-form>

      <div class="demo-accounts">
        <div class="demo-title">演示账号（密码均为 123456）</div>
        <div class="demo-row">
          <el-tag class="demo-tag" @click="fill('20220001')">学生 20220001</el-tag>
          <el-tag class="demo-tag" type="success" @click="fill('T2001')">教师 T2001</el-tag>
          <el-tag class="demo-tag" type="warning" @click="fill('admin')">管理员 admin</el-tag>
        </div>
      </div>

      <div class="login-footer">本科毕业设计 · 学分制教务管理系统</div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, type FormInstance, type FormRules } from 'element-plus'
import { User, Lock } from '@element-plus/icons-vue'
import { useAuthStore } from '@/stores/auth'
import { defaultRouteFor } from '@/router'

const router = useRouter()
const route = useRoute()
const auth = useAuthStore()
const formRef = ref<FormInstance>()

const form = reactive({
  username: '',
  password: ''
})

const rules: FormRules = {
  username: [{ required: true, message: '请输入学号 / 工号', trigger: 'blur' }],
  password: [
    { required: true, message: '请输入密码', trigger: 'blur' },
    { min: 6, max: 32, message: '密码长度为 6-32 位', trigger: 'blur' }
  ]
}

function fill(username: string) {
  form.username = username
  form.password = '123456'
}

async function handleLogin() {
  const valid = await formRef.value?.validate().catch(() => false)
  if (!valid) return
  try {
    const result = await auth.login(form.username.trim(), form.password)
    ElMessage.success(`欢迎回来，${result.realName}`)
    const redirect = typeof route.query.redirect === 'string' ? route.query.redirect : ''
    await router.replace(redirect || defaultRouteFor(result.userType))
  } catch {
    // http 拦截器已展示后端错误信息，这里只负责恢复按钮状态。
  }
}
</script>

<style scoped>
.login-page {
  min-height: 100%;
  display: flex;
  align-items: center;
  justify-content: center;
  background:
    radial-gradient(circle at 15% 20%, rgba(64, 158, 255, 0.18), transparent 40%),
    radial-gradient(circle at 85% 80%, rgba(103, 194, 58, 0.12), transparent 45%),
    #0f1c2e;
}

.login-panel {
  width: 420px;
  padding: 40px 40px 28px;
  border-radius: 16px;
  background: #fff;
  box-shadow: 0 24px 60px rgba(0, 0, 0, 0.35);
}

.login-brand {
  text-align: center;
  margin-bottom: 28px;
}

.logo {
  width: 54px;
  height: 54px;
  line-height: 54px;
  margin: 0 auto 12px;
  border-radius: 14px;
  background: #409eff;
  color: #fff;
  font-size: 26px;
  font-weight: 700;
}

.login-brand h1 {
  margin: 0;
  font-size: 21px;
  letter-spacing: 1px;
}

.login-brand p {
  margin: 8px 0 0;
  color: #909399;
  font-size: 13px;
}

.login-button {
  width: 100%;
  margin-top: 4px;
}

.demo-accounts {
  margin-top: 22px;
  padding-top: 16px;
  border-top: 1px dashed #ebeef5;
}

.demo-title {
  color: #909399;
  font-size: 12px;
  margin-bottom: 10px;
  text-align: center;
}

.demo-row {
  display: flex;
  justify-content: center;
  gap: 8px;
  flex-wrap: wrap;
}

.demo-tag {
  cursor: pointer;
}

.login-footer {
  margin-top: 24px;
  text-align: center;
  color: #c0c4cc;
  font-size: 12px;
}
</style>