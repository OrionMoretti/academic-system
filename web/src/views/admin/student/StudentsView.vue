<template>
  <div class="page">
    <div class="page-heading">
      <div>
        <h1 class="page-title">学生主档</h1>
        <p class="page-subtitle">全校学生学籍档案、培养专业与异动记录的 360° 视图</p>
      </div>
      <el-button :icon="Download" @click="exportCsv">导出学生 CSV</el-button>
    </div>

    <el-card shadow="never" class="filter-card">
      <el-form :inline="true" @submit.prevent>
        <el-form-item label="关键字">
          <el-input v-model="query.keyword" placeholder="学号 / 姓名" clearable style="width: 200px" @keyup.enter="load" />
        </el-form-item>
        <el-form-item label="学籍状态">
          <el-select v-model="query.studyStatus" placeholder="全部" clearable style="width: 150px">
            <el-option v-for="item in statusOptions" :key="item.value" :label="item.label" :value="item.value" />
          </el-select>
        </el-form-item>
        <el-form-item label="年级">
          <el-input-number v-model="query.gradeYear" :min="2000" :max="2100" controls-position="right" style="width: 130px" />
        </el-form-item>
        <el-form-item>
          <el-button type="primary" :icon="Search" @click="load">查询</el-button>
          <el-button @click="reset">重置</el-button>
        </el-form-item>
      </el-form>
    </el-card>

    <el-card shadow="never">
      <el-table v-loading="loading" :data="rows" stripe>
        <el-table-column prop="studentNo" label="学号" width="120" fixed />
        <el-table-column prop="studentName" label="姓名" width="100" />
        <el-table-column prop="gender" label="性别" width="70">
          <template #default="{ row }">{{ row.gender === 1 ? '男' : row.gender === 2 ? '女' : '-' }}</template>
        </el-table-column>
        <el-table-column prop="majorName" label="专业" min-width="140" />
        <el-table-column prop="className" label="班级" min-width="160" />
        <el-table-column prop="gradeYear" label="年级" width="80" />
        <el-table-column prop="studyStatus" label="学籍状态" width="110">
          <template #default="{ row }">
            <el-tag :type="statusTag(row.studyStatus)" effect="light">{{ statusLabel(row.studyStatus) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="phone" label="手机号" width="130" />
        <el-table-column label="操作" width="170" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="open360(row.id)">360 视图</el-button>
            <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
          </template>
        </el-table-column>
      </el-table>
      <el-pagination
        v-model:current-page="query.pageNum"
        v-model:page-size="query.pageSize"
        class="pager"
        layout="total, sizes, prev, pager, next"
        :total="Number(total)"
        :page-sizes="[10, 20, 50]"
        @change="load"
      />
    </el-card>

    <el-drawer v-model="drawer" size="76%" title="学生 360° 学籍视图">
      <div v-loading="detailLoading">
        <template v-if="detail">
          <div class="hero">
            <div class="avatar">{{ detail.student.studentName?.slice(0, 1) }}</div>
            <div>
              <h2>{{ detail.student.studentName }} <span class="muted">{{ detail.student.studentNo }}</span></h2>
              <p>{{ detail.student.majorName }} · {{ detail.student.className }} · {{ detail.student.deptName }}</p>
              <el-tag :type="statusTag(detail.student.studyStatus)">{{ statusLabel(detail.student.studyStatus) }}</el-tag>
            </div>
          </div>
          <el-descriptions :column="3" border class="desc">
            <el-descriptions-item label="性别">{{ detail.student.gender === 1 ? '男' : '女' }}</el-descriptions-item>
            <el-descriptions-item label="出生日期">{{ detail.student.birthDate || '-' }}</el-descriptions-item>
            <el-descriptions-item label="身份证号">{{ detail.student.idCardNo || '-' }}</el-descriptions-item>
            <el-descriptions-item label="入学日期">{{ detail.student.enrollmentDate || '-' }}</el-descriptions-item>
            <el-descriptions-item label="预计毕业">{{ detail.student.expectedGraduationDate || '-' }}</el-descriptions-item>
            <el-descriptions-item label="最长年限">{{ detail.student.maxStudyEndDate || '-' }}</el-descriptions-item>
            <el-descriptions-item label="手机号">{{ detail.student.phone || '-' }}</el-descriptions-item>
            <el-descriptions-item label="邮箱">{{ detail.student.email || '-' }}</el-descriptions-item>
            <el-descriptions-item label="政治面貌">{{ detail.student.politicalStatus || '-' }}</el-descriptions-item>
            <el-descriptions-item label="银行卡">{{ detail.student.bankAccount || '-' }}</el-descriptions-item>
            <el-descriptions-item label="监护人">{{ detail.student.guardianName || '-' }}</el-descriptions-item>
            <el-descriptions-item label="监护人电话">{{ detail.student.guardianPhone || '-' }}</el-descriptions-item>
          </el-descriptions>

          <el-tabs class="tabs">
            <el-tab-pane :label="`注册记录 ${detail.registrations.length}`">
              <el-table :data="detail.registrations" size="small" stripe>
                <el-table-column prop="termCode" label="学期" width="140" />
                <el-table-column prop="registerType" label="类型" width="100" />
                <el-table-column prop="registerStatus" label="状态" width="110" />
                <el-table-column prop="registerTime" label="注册时间" width="170" />
                <el-table-column prop="feeCleared" label="缴费" width="80">
                  <template #default="{ row }">{{ row.feeCleared === 1 ? '已缴清' : '欠费' }}</template>
                </el-table-column>
              </el-table>
            </el-tab-pane>
            <el-tab-pane :label="`学籍异动 ${detail.statusChanges.length}`">
              <el-table :data="detail.statusChanges" size="small" stripe>
                <el-table-column prop="changeNo" label="异动编号" width="170" />
                <el-table-column prop="changeType" label="类型" width="110" />
                <el-table-column prop="status" label="状态" width="110" />
                <el-table-column prop="effectiveDate" label="生效日期" width="120" />
                <el-table-column prop="reason" label="原因" min-width="180" />
              </el-table>
            </el-tab-pane>
            <el-tab-pane :label="`专业历史 ${detail.majorHistories.length}`">
              <el-table :data="detail.majorHistories" size="small" stripe>
                <el-table-column prop="majorName" label="专业" min-width="140" />
                <el-table-column prop="className" label="班级" min-width="150" />
                <el-table-column prop="changeType" label="类型" width="100" />
                <el-table-column prop="startTermId" label="起始学期" width="100" />
              </el-table>
            </el-tab-pane>
            <el-tab-pane :label="`学分认定 ${detail.recognitions.length}`">
              <el-table :data="detail.recognitions" size="small" stripe>
                <el-table-column prop="title" label="认定项目" min-width="220" />
                <el-table-column prop="categoryName" label="课程类别" width="140" />
                <el-table-column prop="credits" label="学分" width="80" />
                <el-table-column prop="sourceType" label="来源" width="120" />
                <el-table-column prop="status" label="状态" width="100" />
              </el-table>
            </el-tab-pane>
            <el-tab-pane :label="`处分 ${detail.disciplines.length}`">
              <el-table :data="detail.disciplines" size="small" stripe>
                <el-table-column prop="disciplineType" label="处分类型" width="120" />
                <el-table-column prop="reason" label="原因" min-width="200" />
                <el-table-column prop="decisionNo" label="决定书号" width="150" />
                <el-table-column prop="status" label="状态" width="90" />
                <el-table-column prop="decisionDate" label="日期" width="120" />
              </el-table>
            </el-tab-pane>
            <el-tab-pane :label="`证书 ${detail.certificates.length}`">
              <el-table :data="detail.certificates" size="small" stripe>
                <el-table-column prop="certificateNo" label="证书编号" min-width="190" />
                <el-table-column prop="certificateType" label="类型" width="120" />
                <el-table-column prop="issueDate" label="发放日期" width="120" />
                <el-table-column prop="status" label="状态" width="90" />
              </el-table>
            </el-tab-pane>
          </el-tabs>
        </template>
      </div>
    </el-drawer>

    <el-dialog v-model="editDialog" title="编辑学生联系方式" width="520px">
      <el-form :model="editForm" label-width="100px">
        <el-form-item label="手机号"><el-input v-model="editForm.phone" /></el-form-item>
        <el-form-item label="邮箱"><el-input v-model="editForm.email" /></el-form-item>
        <el-form-item label="地址"><el-input v-model="editForm.address" /></el-form-item>
        <el-form-item label="监护人"><el-input v-model="editForm.guardianName" /></el-form-item>
        <el-form-item label="监护人电话"><el-input v-model="editForm.guardianPhone" /></el-form-item>
        <el-form-item label="开户行"><el-input v-model="editForm.bankName" /></el-form-item>
        <el-form-item label="银行卡号"><el-input v-model="editForm.bankAccount" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="editDialog = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="saveEdit">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { Download, Search } from '@element-plus/icons-vue'
import { getStudent360, listStudents, updateStudent, type StudentDetail, type StudentRow } from '@/api/student'

const statusOptions = [
  { value: 'ENROLLED', label: '在籍' },
  { value: 'SUSPENDED', label: '休学' },
  { value: 'RETAINED', label: '保留学籍' },
  { value: 'WITHDRAWN', label: '退学' },
  { value: 'GRADUATED', label: '已毕业' },
  { value: 'COMPLETED', label: '结业' }
]

const query = reactive({ keyword: '', studyStatus: '', gradeYear: undefined as number | undefined, pageNum: 1, pageSize: 10 })
const rows = ref<StudentRow[]>([])
const total = ref(0)
const loading = ref(false)
const drawer = ref(false)
const detailLoading = ref(false)
const detail = ref<StudentDetail | null>(null)
const editDialog = ref(false)
const saving = ref(false)
const editId = ref('')
const editForm = reactive<Record<string, string>>({
  phone: '', email: '', address: '', guardianName: '', guardianPhone: '', bankName: '', bankAccount: ''
})

function statusLabel(value: string) {
  return statusOptions.find((item) => item.value === value)?.label ?? value ?? '-'
}

function statusTag(value: string) {
  if (value === 'ENROLLED') return 'success'
  if (value === 'SUSPENDED' || value === 'RETAINED') return 'warning'
  if (value === 'WITHDRAWN') return 'danger'
  return 'info'
}

async function load() {
  loading.value = true
  try {
    const result = await listStudents(query)
    rows.value = result.records
    total.value = Number(result.total)
  } finally {
    loading.value = false
  }
}

function reset() {
  query.keyword = ''
  query.studyStatus = ''
  query.gradeYear = undefined
  query.pageNum = 1
  load()
}

async function open360(id: string) {
  drawer.value = true
  detailLoading.value = true
  try {
    detail.value = await getStudent360(id)
  } finally {
    detailLoading.value = false
  }
}

function openEdit(row: StudentRow) {
  editId.value = row.id
  Object.keys(editForm).forEach((key) => (editForm[key] = ''))
  editDialog.value = true
  getStudent360(row.id).then((value) => {
    Object.keys(editForm).forEach((key) => (editForm[key] = value.student[key] ?? ''))
  })
}

async function saveEdit() {
  saving.value = true
  try {
    await updateStudent(editId.value, { ...editForm })
    ElMessage.success('学生信息已更新')
    editDialog.value = false
    load()
  } finally {
    saving.value = false
  }
}

function exportCsv() {
  window.open('/api/students/export', '_blank')
}

onMounted(load)
</script>

<style scoped>
.page { display: flex; flex-direction: column; gap: 16px; }
.filter-card :deep(.el-form-item) { margin-bottom: 0; }
.pager { margin-top: 16px; justify-content: flex-end; }
.hero { display: flex; align-items: center; gap: 18px; padding: 18px; border-radius: 16px; background: linear-gradient(135deg, #eef4ff, #f6fbff); }
.avatar { width: 64px; height: 64px; border-radius: 20px; display: grid; place-items: center; color: #fff; font-size: 24px; font-weight: 700; background: linear-gradient(135deg, #2f6bff, #14b8d4); }
.hero h2 { margin: 0 0 4px; }
.hero p { margin: 0 0 8px; color: #64748b; }
.muted { color: #94a3b8; font-size: 14px; font-weight: 500; margin-left: 8px; }
.desc { margin-top: 16px; }
.tabs { margin-top: 18px; }
</style>