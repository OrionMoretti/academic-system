<template>
  <div class="page-container" v-loading="loading">
    <div class="page-heading">
      <div>
        <h2 class="page-title">个人信息</h2>
        <p class="page-subtitle">查看学籍档案、培养关系与联系方式，数据以教务系统为准。</p>
      </div>
    </div>

    <el-empty v-if="!profile" description="未查询到个人信息" />

    <template v-else>
      <el-card class="section-card" shadow="never">
        <template #header>
          <div class="card-header">
            <span>基本信息</span>
            <el-button v-if="profile.student" type="primary" size="small" @click="openContact">
              修改联系方式
            </el-button>
          </div>
        </template>

        <div class="profile-head">
          <el-avatar :size="64" class="profile-avatar">{{ profile.realName.slice(0, 1) }}</el-avatar>
          <div>
            <div class="profile-name">
              {{ profile.realName }}
              <el-tag size="small" effect="plain">{{ userTypeLabel }}</el-tag>
            </div>
            <div class="muted">{{ profile.username }}</div>
          </div>
        </div>

        <el-descriptions v-if="profile.student" :column="3" border class="desc">
          <el-descriptions-item label="学号">{{ profile.student.studentNo }}</el-descriptions-item>
          <el-descriptions-item label="院系">{{ profile.student.deptName }}</el-descriptions-item>
          <el-descriptions-item label="专业">{{ profile.student.majorName }}</el-descriptions-item>
          <el-descriptions-item label="专业方向">{{ profile.student.directionName || '无' }}</el-descriptions-item>
          <el-descriptions-item label="班级">{{ profile.student.className }}</el-descriptions-item>
          <el-descriptions-item label="年级">{{ profile.student.gradeYear }} 级</el-descriptions-item>
          <el-descriptions-item label="学习形式">{{ labelOf(STUDY_FORM_LABELS, profile.student.studyForm) }}</el-descriptions-item>
          <el-descriptions-item label="学籍状态">{{ labelOf(STUDENT_STATUS_LABELS, profile.student.studyStatus) }}</el-descriptions-item>
          <el-descriptions-item label="入学日期">{{ profile.student.enrollmentDate }}</el-descriptions-item>
          <el-descriptions-item label="预计毕业">{{ profile.student.expectedGraduationDate }}</el-descriptions-item>
          <el-descriptions-item label="最长学习年限">{{ profile.student.maxStudyEndDate }}</el-descriptions-item>
          <el-descriptions-item label="政治面貌">{{ profile.student.politicalStatus || '未填写' }}</el-descriptions-item>
          <el-descriptions-item label="身份证号">{{ profile.student.idCardMasked || '未填写' }}</el-descriptions-item>
          <el-descriptions-item label="手机号">{{ profile.student.phone || '未填写' }}</el-descriptions-item>
          <el-descriptions-item label="邮箱">{{ profile.student.email || '未填写' }}</el-descriptions-item>
          <el-descriptions-item label="通讯地址" :span="3">{{ profile.student.address || '未填写' }}</el-descriptions-item>
          <el-descriptions-item label="监护人">{{ profile.student.guardianName || '未填写' }}</el-descriptions-item>
          <el-descriptions-item label="监护人电话">{{ profile.student.guardianPhone || '未填写' }}</el-descriptions-item>
          <el-descriptions-item label="银行卡号">{{ profile.student.bankAccountMasked || '未填写' }}</el-descriptions-item>
        </el-descriptions>

        <el-descriptions v-if="profile.teacher" :column="3" border class="desc">
          <el-descriptions-item label="工号">{{ profile.teacher.teacherNo }}</el-descriptions-item>
          <el-descriptions-item label="姓名">{{ profile.teacher.teacherName }}</el-descriptions-item>
          <el-descriptions-item label="院系">{{ profile.teacher.deptName }}</el-descriptions-item>
          <el-descriptions-item label="职称">{{ profile.teacher.title || '未填写' }}</el-descriptions-item>
          <el-descriptions-item label="学位">{{ profile.teacher.degree || '未填写' }}</el-descriptions-item>
          <el-descriptions-item label="教师类型">{{ labelOf(TEACHER_TYPE_LABELS, profile.teacher.teacherType) }}</el-descriptions-item>
          <el-descriptions-item label="入职日期">{{ profile.teacher.hireDate || '未填写' }}</el-descriptions-item>
          <el-descriptions-item label="手机号">{{ profile.teacher.phone || '未填写' }}</el-descriptions-item>
          <el-descriptions-item label="邮箱">{{ profile.teacher.email || '未填写' }}</el-descriptions-item>
        </el-descriptions>
      </el-card>
    </template>

    <el-dialog v-model="dialogVisible" title="修改联系方式" width="480px" destroy-on-close>
      <el-form ref="contactFormRef" :model="contactForm" :rules="contactRules" label-width="90px">
        <el-form-item label="手机号" prop="phone">
          <el-input v-model="contactForm.phone" maxlength="11" placeholder="11 位手机号" />
        </el-form-item>
        <el-form-item label="邮箱" prop="email">
          <el-input v-model="contactForm.email" maxlength="100" placeholder="example@fdzcxy.edu.cn" />
        </el-form-item>
        <el-form-item label="通讯地址" prop="address">
          <el-input v-model="contactForm.address" maxlength="255" type="textarea" :rows="2" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="saveContact">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, type FormInstance, type FormRules } from 'element-plus'
import { fetchProfile, updateContact } from '@/api/portal'
import type { ContactForm, Profile } from '@/api/types'
import { labelOf, STUDENT_STATUS_LABELS, STUDY_FORM_LABELS, TEACHER_TYPE_LABELS } from '@/utils/labels'

const loading = ref(false)
const saving = ref(false)
const profile = ref<Profile | null>(null)
const dialogVisible = ref(false)
const contactFormRef = ref<FormInstance>()
const contactForm = reactive<ContactForm>({ phone: '', email: '', address: '' })

const userTypeLabel = computed(() => {
  switch (profile.value?.userType) {
    case 'STUDENT':
      return '学生'
    case 'TEACHER':
      return '教师'
    default:
      return '用户'
  }
})

const contactRules: FormRules = {
  phone: [{ pattern: /^1[3-9]\d{9}$/, message: '请输入正确的手机号', trigger: 'blur' }],
  email: [{ type: 'email', message: '请输入正确的邮箱地址', trigger: 'blur' }],
  address: [{ max: 255, message: '地址不能超过 255 个字符', trigger: 'blur' }]
}

async function loadProfile() {
  loading.value = true
  try {
    profile.value = await fetchProfile()
  } finally {
    loading.value = false
  }
}

function openContact() {
  const student = profile.value?.student
  contactForm.phone = student?.phone || ''
  contactForm.email = student?.email || ''
  contactForm.address = student?.address || ''
  dialogVisible.value = true
}

async function saveContact() {
  const valid = await contactFormRef.value?.validate().catch(() => false)
  if (!valid) return
  if (!contactForm.phone && !contactForm.email && !contactForm.address) {
    ElMessage.warning('请至少填写一项联系方式')
    return
  }
  saving.value = true
  try {
    await updateContact({ ...contactForm })
    ElMessage.success('联系方式已更新')
    dialogVisible.value = false
    await loadProfile()
  } finally {
    saving.value = false
  }
}

onMounted(loadProfile)
</script>

<style scoped>
.profile-head {
  display: flex;
  align-items: center;
  gap: 18px;
  margin-bottom: 24px;
  padding: 22px;
  border: 1px solid rgba(47, 107, 255, 0.1);
  border-radius: 16px;
  background:
    radial-gradient(circle at 92% 0%, rgba(20, 184, 212, 0.12), transparent 38%),
    linear-gradient(135deg, rgba(47, 107, 255, 0.1), rgba(255, 255, 255, 0.7));
}

.profile-avatar {
  flex: 0 0 auto;
  border: 3px solid #fff;
  background: linear-gradient(135deg, var(--jwc-brand), var(--jwc-cyan));
  color: #fff;
  font-size: 24px;
  box-shadow: 0 12px 26px rgba(47, 107, 255, 0.22);
}

.profile-name {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 5px;
  color: var(--jwc-ink);
  font-size: 21px;
  font-weight: 700;
}

.desc {
  margin-top: 8px;
}
</style>