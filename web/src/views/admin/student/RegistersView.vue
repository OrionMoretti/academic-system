<template>
  <div class="page">
    <div class="page-heading">
      <div>
        <h1 class="page-title">学期注册</h1>
        <p class="page-subtitle">按学期核验学费结清情况，办理在校生注册与批量注册</p>
      </div>
      <div>
        <el-button :icon="Refresh" @click="recalc">重算最长年限</el-button>
        <el-button type="primary" :icon="Plus" @click="openRegister">单个注册</el-button>
        <el-button type="primary" plain :icon="DocumentAdd" @click="openBatch">批量注册</el-button>
      </div>
    </div>

    <el-card shadow="never">
      <el-form :inline="true" @submit.prevent>
        <el-form-item label="学期"><TermSelect v-model="query.termId" style="width: 200px" /></el-form-item>
        <el-form-item label="状态">
          <el-select v-model="query.registerStatus" clearable placeholder="全部" style="width: 140px">
            <el-option label="已注册" value="REGISTERED" />
            <el-option label="未注册" value="UNREGISTERED" />
            <el-option label="已取消" value="CANCELLED" />
          </el-select>
        </el-form-item>
        <el-form-item>
          <el-button type="primary" :icon="Search" @click="load">查询</el-button>
          <el-button @click="reset">重置</el-button>
        </el-form-item>
      </el-form>
    </el-card>

    <el-card shadow="never">
      <el-table v-loading="loading" :data="rows" stripe>
        <el-table-column prop="registerNo" label="注册编号" width="170" />
        <el-table-column prop="studentNo" label="学号" width="120" />
        <el-table-column prop="studentName" label="姓名" width="100" />
        <el-table-column prop="termCode" label="学期" width="140" />
        <el-table-column prop="registerType" label="注册类型" width="110" />
        <el-table-column prop="registerStatus" label="状态" width="110">
          <template #default="{ row }"><el-tag :type="row.registerStatus === 'REGISTERED' ? 'success' : 'info'">{{ row.registerStatus }}</el-tag></template>
        </el-table-column>
        <el-table-column prop="feeCleared" label="学费" width="90">
          <template #default="{ row }">
            <el-tag :type="row.feeCleared === 1 || row.feeCleared === true ? 'success' : 'danger'" effect="plain">
              {{ row.feeCleared === 1 || row.feeCleared === true ? '已缴清' : '欠费' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="registerTime" label="注册时间" width="180" />
        <el-table-column prop="operatorName" label="操作人" width="110" />
      </el-table>
      <el-pagination v-model:current-page="query.pageNum" v-model:page-size="query.pageSize" class="pager" layout="total, sizes, prev, pager, next" :total="Number(total)" @change="load" />
    </el-card>

    <el-dialog v-model="registerDialog" title="单个学生注册" width="520px">
      <el-form label-width="90px">
        <el-form-item label="学生"><StudentSelect v-model="registerForm.studentId" /></el-form-item>
        <el-form-item label="学期"><TermSelect v-model="registerForm.termId" /></el-form-item>
        <el-form-item label="备注"><el-input v-model="registerForm.remark" type="textarea" :rows="2" /></el-form-item>
      </el-form>
      <el-alert type="info" :closable="false" show-icon title="注册前系统会校验该学期学费账单；存在未结清学费时不允许注册。" />
      <template #footer>
        <el-button @click="registerDialog = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="doRegister">确认注册</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="batchDialog" title="批量注册" width="640px">
      <el-form label-width="90px">
        <el-form-item label="学期"><TermSelect v-model="batchForm.termId" /></el-form-item>
        <el-form-item label="学生">
          <el-select v-model="batchForm.studentIds" multiple filterable remote reserve-keyword :remote-method="searchStudents" :loading="studentLoading" placeholder="按学号/姓名搜索，可多选" style="width: 100%">
            <el-option v-for="item in studentOptions" :key="item.id" :label="`${item.studentNo} ${item.studentName}`" :value="item.id" />
          </el-select>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="batchDialog = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="doBatch">开始批量注册</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { DocumentAdd, Plus, Refresh, Search } from '@element-plus/icons-vue'
import TermSelect from '@/components/TermSelect.vue'
import StudentSelect from '@/components/StudentSelect.vue'
import { batchRegister, listRegistrations, listStudents, recalculateStudyDuration, registerStudent, type StudentRow } from '@/api/student'

const query = reactive<Record<string, any>>({ termId: '', registerStatus: '', pageNum: 1, pageSize: 10 })
const rows = ref<Record<string, any>[]>([])
const total = ref(0)
const loading = ref(false)
const saving = ref(false)
const registerDialog = ref(false)
const batchDialog = ref(false)
const registerForm = reactive({ studentId: '', termId: '', remark: '' })
const batchForm = reactive({ termId: '', studentIds: [] as string[] })
const studentOptions = ref<StudentRow[]>([])
const studentLoading = ref(false)

async function load() {
  loading.value = true
  try {
    const page = await listRegistrations(query)
    rows.value = page.records
    total.value = Number(page.total)
  } finally {
    loading.value = false
  }
}

function reset() {
  query.termId = ''
  query.registerStatus = ''
  query.pageNum = 1
  load()
}

function openRegister() {
  registerForm.studentId = ''
  registerForm.termId = query.termId ?? ''
  registerForm.remark = ''
  registerDialog.value = true
}

function openBatch() {
  batchForm.termId = query.termId ?? ''
  batchForm.studentIds = []
  batchDialog.value = true
}

async function searchStudents(keyword: string) {
  studentLoading.value = true
  try {
    const page = await listStudents({ keyword, pageNum: 1, pageSize: 30 })
    studentOptions.value = page.records
  } finally {
    studentLoading.value = false
  }
}

async function doRegister() {
  saving.value = true
  try {
    await registerStudent(registerForm)
    ElMessage.success('注册成功')
    registerDialog.value = false
    load()
  } finally {
    saving.value = false
  }
}

async function doBatch() {
  saving.value = true
  try {
    const result = await batchRegister(batchForm)
    ElMessage.success(`批量注册完成：成功 ${result.success ?? 0} 人，失败 ${result.failed ?? 0} 人`)
    batchDialog.value = false
    load()
  } finally {
    saving.value = false
  }
}

async function recalc() {
  await ElMessageBox.confirm('将按入学日期、学制、休学与入伍记录重算全部学生最长学习年限，是否继续？', '重算最长年限', { type: 'warning' })
  const result = await recalculateStudyDuration()
  ElMessage.success(`已重算 ${result.updated ?? 0} 名学生`)
  load()
}

onMounted(load)
</script>

<style scoped>
.page { display: flex; flex-direction: column; gap: 16px; }
.pager { margin-top: 16px; justify-content: flex-end; }
</style>