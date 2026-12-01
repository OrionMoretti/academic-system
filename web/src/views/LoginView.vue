<template>
  <div class="login-page" :style="{ '--cas-bg': `url(${casLoginBg})` }">
    <div class="login-shell">
      <section class="brand-panel">
        <div class="brand-top">
          <div class="logo">至</div>
          <div>
            <div class="brand-name">福州大学至诚学院</div>
            <div class="brand-en">Fuzhou University Zhicheng College</div>
          </div>
        </div>

        <div class="brand-copy">
          <div class="eyebrow">ACADEMIC PORTAL · 学分制</div>
          <h1>让学分、课表与成长<br />一目了然。</h1>
          <p>
            面向学生与教师的教务服务入口，覆盖培养计划、学分账本、
            学业进度与教学班课表，数据直连教务库。
          </p>
        </div>

        <ul class="feature-list">
          <li>
            <el-icon><CircleCheck /></el-icon>
            <span>培养方案与学分要求逐学期核对</span>
          </li>
          <li>
            <el-icon><CircleCheck /></el-icon>
            <span>六大课程类别账本实时重算</span>
          </li>
          <li>
            <el-icon><CircleCheck /></el-icon>
            <span>GPA 趋势与学业预警集中查看</span>
          </li>
        </ul>

        <div class="brand-foot">
          <span><i class="dot"></i> 系统运行正常</span>
          <span>2025-2026 学年</span>
        </div>
      </section>

      <section class="form-panel">
        <div class="form-head">
          <div class="eyebrow">WELCOME BACK</div>
          <h2>登录教务系统</h2>
          <p>使用学号 / 工号登录，初始密码为 123456。</p>
        </div>

        <el-form
          ref="formRef"
          :model="form"
          :rules="rules"
          label-width="0"
          class="login-form"
          @keyup.enter="handleLogin"
        >
          <el-form-item prop="username">
            <el-input
              v-model="form.username"
              size="large"
              placeholder="学号 / 工号 / 用户名"
              autocomplete="username"
              clearable
            >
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
              autocomplete="current-password"
              show-password
              clearable
            >
              <template #prefix>
                <el-icon><Lock /></el-icon>
              </template>
            </el-input>
          </el-form-item>
          <el-button
            type="primary"
            size="large"
            class="login-button"
            :loading="auth.loading"
            @click="handleLogin"
          >
            登 录
            <el-icon class="login-arrow"><ArrowRight /></el-icon>
          </el-button>
        </el-form>

        <div class="demo-accounts">
          <div class="demo-title">演示账号 · 密码均为 123456</div>
          <div class="demo-row">
            <button class="demo-chip" type="button" @click="fill('20220001')">
              学生 20220001
            </button>
            <button class="demo-chip" type="button" @click="fill('T2001')">
              教师 T2001
            </button>
            <button class="demo-chip" type="button" @click="fill('admin')">
              管理员 admin
            </button>
          </div>
        </div>

        <div class="login-footer">本科毕业设计 · 学分制教务管理系统</div>
      </section>
    </div>
  </div>
</template>

<script setup lang="ts">
import { reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, type FormInstance, type FormRules } from 'element-plus'
import { ArrowRight, CircleCheck, Lock, User } from '@element-plus/icons-vue'
import { useAuthStore } from '@/stores/auth'
import { defaultRouteFor } from '@/router'
import casLoginBg from '@/assets/cas-login-bg.png'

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
    // HTTP 拦截器已展示后端错误信息，这里只负责恢复按钮状态。
  }
}
</script>

<style scoped>
.login-page {
  min-height: 100vh;
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 32px;
  /* 背景取自学院 CAS 统一认证登录页的校园实景图，叠加深蓝遮罩保证文字可读性 */
  background:
    radial-gradient(circle at 12% 16%, rgba(47, 107, 255, 0.28), transparent 36%),
    radial-gradient(circle at 88% 82%, rgba(20, 184, 212, 0.16), transparent 38%),
    linear-gradient(120deg, rgba(3, 15, 38, 0.86) 0%, rgba(7, 29, 70, 0.58) 52%, rgba(4, 18, 44, 0.86) 100%),
    var(--cas-bg) center / cover no-repeat;
}

.login-shell {
  width: min(1080px, 100%);
  min-height: 620px;
  display: grid;
  grid-template-columns: 1.08fr 0.92fr;
  overflow: hidden;
  border: 1px solid rgba(255, 255, 255, 0.12);
  border-radius: 28px;
  background: rgba(255, 255, 255, 0.06);
  box-shadow: 0 40px 100px rgba(0, 0, 0, 0.38);
  backdrop-filter: blur(20px);
  animation: login-in 0.5s ease both;
}

.brand-panel {
  position: relative;
  display: flex;
  flex-direction: column;
  padding: 40px 46px 34px;
  overflow: hidden;
  color: #fff;
  /* 左侧品牌区改为半透明深蓝玻璃，让身后的校园实景透出来 */
  background:
    radial-gradient(circle at 82% 12%, rgba(79, 140, 255, 0.32), transparent 34%),
    radial-gradient(circle at 8% 92%, rgba(20, 184, 212, 0.18), transparent 34%),
    linear-gradient(155deg, rgba(7, 25, 60, 0.72) 0%, rgba(11, 43, 101, 0.58) 54%, rgba(5, 21, 50, 0.78) 100%);
}

.brand-panel::before {
  content: '';
  position: absolute;
  right: -120px;
  top: 160px;
  width: 320px;
  height: 320px;
  border-radius: 50%;
  border: 1px solid rgba(255, 255, 255, 0.08);
  pointer-events: none;
}

.brand-panel::after {
  content: '';
  position: absolute;
  right: 40px;
  top: 240px;
  width: 180px;
  height: 180px;
  border-radius: 50%;
  border: 1px dashed rgba(120, 190, 255, 0.2);
  pointer-events: none;
}

.brand-top {
  position: relative;
  z-index: 1;
  display: flex;
  align-items: center;
  gap: 13px;
}

.logo {
  width: 46px;
  height: 46px;
  line-height: 46px;
  flex: 0 0 auto;
  border-radius: 14px;
  text-align: center;
  color: #fff;
  font-size: 22px;
  font-weight: 700;
  background: linear-gradient(135deg, #4f8cff, #14b8d4);
  box-shadow: 0 12px 28px rgba(20, 184, 212, 0.3);
}

.brand-name {
  color: #fff;
  font-size: 16px;
  font-weight: 600;
  letter-spacing: 1px;
}

.brand-en {
  margin-top: 3px;
  color: rgba(190, 212, 248, 0.52);
  font-size: 10px;
  letter-spacing: 0.6px;
}

.brand-copy {
  position: relative;
  z-index: 1;
  margin-top: 72px;
}

.eyebrow {
  color: rgba(132, 191, 255, 0.86);
  font-size: 11px;
  font-weight: 600;
  letter-spacing: 2.4px;
}

.brand-copy h1 {
  margin: 16px 0 18px;
  color: #fff;
  font-size: 34px;
  line-height: 1.36;
  font-weight: 700;
  letter-spacing: 0.5px;
}

.brand-copy p {
  max-width: 430px;
  margin: 0;
  color: rgba(206, 223, 250, 0.68);
  font-size: 13px;
  line-height: 1.9;
}

.feature-list {
  position: relative;
  z-index: 1;
  display: grid;
  gap: 12px;
  margin: 34px 0 0;
  padding: 0;
  list-style: none;
}

.feature-list li {
  display: flex;
  align-items: center;
  gap: 10px;
  color: rgba(222, 235, 255, 0.8);
  font-size: 13px;
}

.feature-list .el-icon {
  color: #5eead4;
  font-size: 16px;
}

.brand-foot {
  position: relative;
  z-index: 1;
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-top: auto;
  padding-top: 32px;
  color: rgba(170, 197, 240, 0.46);
  font-size: 11px;
  letter-spacing: 0.4px;
}

.brand-foot span:first-child {
  display: flex;
  align-items: center;
  gap: 7px;
}

.dot {
  width: 7px;
  height: 7px;
  border-radius: 50%;
  background: #34d399;
  box-shadow: 0 0 0 4px rgba(52, 211, 153, 0.12);
}

.form-panel {
  display: flex;
  flex-direction: column;
  justify-content: center;
  padding: 48px 56px;
  background: rgba(255, 255, 255, 0.97);
}

.form-head .eyebrow {
  color: var(--jwc-brand);
}

.form-head h2 {
  margin: 12px 0 10px;
  color: var(--jwc-ink);
  font-size: 28px;
  font-weight: 700;
}

.form-head p {
  margin: 0 0 30px;
  color: var(--jwc-muted);
  font-size: 13px;
}

.login-form :deep(.el-form-item) {
  margin-bottom: 20px;
}

.login-form :deep(.el-input__wrapper) {
  padding: 4px 15px;
  border-radius: 12px;
  background: #f7f9ff;
  box-shadow: 0 0 0 1px rgba(24, 47, 92, 0.08) inset;
}

.login-form :deep(.el-input__wrapper.is-focus) {
  background: #fff;
  box-shadow: 0 0 0 1px var(--jwc-brand) inset, 0 0 0 4px rgba(47, 107, 255, 0.1);
}

.login-button {
  width: 100%;
  height: 48px;
  margin-top: 4px;
  border-radius: 12px;
  font-size: 15px;
  letter-spacing: 4px;
}

.login-arrow {
  margin-left: 6px;
  font-size: 15px;
}

.demo-accounts {
  margin-top: 30px;
  padding-top: 22px;
  border-top: 1px dashed rgba(24, 47, 92, 0.1);
}

.demo-title {
  margin-bottom: 12px;
  color: var(--jwc-muted);
  font-size: 12px;
  text-align: center;
}

.demo-row {
  display: flex;
  flex-wrap: wrap;
  justify-content: center;
  gap: 8px;
}

.demo-chip {
  padding: 7px 12px;
  border: 1px solid rgba(47, 107, 255, 0.14);
  border-radius: 999px;
  background: rgba(47, 107, 255, 0.05);
  color: var(--jwc-brand-deep);
  font-family: inherit;
  font-size: 12px;
  cursor: pointer;
  transition: all 0.18s ease;
}

.demo-chip:hover {
  border-color: var(--jwc-brand);
  background: var(--jwc-brand);
  color: #fff;
  transform: translateY(-1px);
}

.login-footer {
  margin-top: 26px;
  color: #a3aec3;
  font-size: 11px;
  text-align: center;
  letter-spacing: 0.4px;
}

@keyframes login-in {
  from {
    opacity: 0;
    transform: translateY(16px) scale(0.99);
  }
  to {
    opacity: 1;
    transform: translateY(0) scale(1);
  }
}

@media (max-width: 900px) {
  .login-page {
    padding: 16px;
    align-items: stretch;
  }

  .login-shell {
    grid-template-columns: 1fr;
    min-height: auto;
    border-radius: 22px;
  }

  .brand-panel {
    padding: 28px 28px 26px;
  }

  .brand-copy {
    margin-top: 30px;
  }

  .brand-copy h1 {
    font-size: 26px;
  }

  .feature-list,
  .brand-foot {
    display: none;
  }

  .form-panel {
    padding: 34px 28px;
  }

  .form-head h2 {
    font-size: 24px;
  }
}
</style>