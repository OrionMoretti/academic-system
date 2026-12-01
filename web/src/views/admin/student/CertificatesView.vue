<template>
  <div class="page">
    <div class="page-heading">
      <div>
        <h1 class="page-title">毕业与结业证书</h1>
        <p class="page-subtitle">毕业证、结业证、换发与撤销全流程留痕</p>
      </div>
      <el-button type="primary" :icon="Plus" @click="openIssue">发放证书</el-button>
    </div>

    <el-card shadow="never">
      <el-form :inline="true" @submit.prevent>
        <el-form-item label="证书类型">
          <el-select v-model="query.certificateType" clearable placeholder="全部" style="width: 140px">
            <el-option label="毕业证" value="GRADUATION" />
            <el-option label="结业证" value="COMPLETION" />
            <el-option label="换发毕业证" value="REPLACEMENT" />
          </el-select>
        </el-form-item>
        <el-form-item label="状态">
          <el-select v-model="query.status" clearable placeholder="全部" style="width: 130px">
            <el-option label="有效" value="ISSUED" />
            <el-option label="已撤销" value="REVOKED" />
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
        <el-table-column prop="certificateNo" label="证书编号" min-width="210" />
        <el-table-column prop="studentNo" label="学号" width="120" />
        <el-table-column prop="studentName" label="姓名" width="100" />
        <el-table-column prop="certificateType" label="类型" width="120">
          <template #default="{ row }">{{ typeLabel(row.certificateType) }}</template>
        </el-table-column>
        <el-table-column prop="issueDate" label="发放日期" width="120" />
        <el-table-column prop="status" label="状态" width="100">
          <template #default="{ row }"><el-tag :type="row.status === 'ISSUED' ? 'success' : 'info'">{{ row.status === 'ISSUED' ? '有效' : '已撤销' }}</el-tag></template>
        </el-table-column>
        <el-table-column prop="remark" label="备注" min-width="160" show-overflow-tooltip />
        <el-table-column label="操作" width="170" fixed="right">
          <template #default="{ row }">
            <el-button v-if="row.status === 'ISSUED'" link type="primary" @click="replace(row)">换发</el-button>
            <el-button v-if="row.status === 'ISSUED'" link type="danger" @click="revoke(row)">撤销</el-button>
          </template>
        </el-table-column>
      </el-table>
      <el-pagination v-model:current-page="query.pageNum" v-model:page-size="query.pageSize" class="pager" layout="total, sizes, prev, pager, next" :total="Number(total)" @change="load" />
    </el-card>

    <el-dialog v-model="issueDialog" title="发放证书" width="520px">
      <el-form label-width="100px">
        <el-form-item label="学生"><StudentSelect v-model="issueForm.studentId" /></el-form-item>
        <el-form-item label="证书类型">
          <el-select v-model="issueForm.certificateType" style="width: 100%">
            <el-option label="毕业证" value="GRADUATION" />
            <el-option label="结业证" value="COMPLETION" />
          </el-select>
        </el-form-item>
        <el-form-item label="备注"><el-input v-model="issueForm.remark" type="textarea" :rows="2" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="issueDialog = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="issue">确认发放</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Plus, Search } from '@element-plus/icons-vue'
import StudentSelect from '@/components/StudentSelect.vue'
import { issueCertificate, listCertificates, replaceCertificate, revokeCertificate } from '@/api/student'

const query = reactive<Record<string, any>>({ certificateType: '', status: '', pageNum: 1, pageSize: 10 })
const rows = ref<Record<string, any>[]>([])
const total = ref(0)
const loading = ref(false)
const saving = ref(false)
const issueDialog = ref(false)
const issueForm = reactive({ studentId: '', certificateType: 'GRADUATION', remark: '' })

function typeLabel(value: string) {
  if (value === 'GRADUATION') return '毕业证'
  if (value === 'COMPLETION') return '结业证'
  if (value === 'REPLACEMENT') return '换发毕业证'
  return value
}

async function load() {
  loading.value = true
  try {
    const page = await listCertificates(query)
    rows.value = page.records
    total.value = Number(page.total)
  } finally {
    loading.value = false
  }
}

function reset() {
  query.certificateType = ''
  query.status = ''
  query.pageNum = 1
  load()
}

function openIssue() {
  Object.assign(issueForm, { studentId: '', certificateType: 'GRADUATION', remark: '' })
  issueDialog.value = true
}

async function issue() {
  saving.value = true
  try {
    const result = await issueCertificate(issueForm)
    ElMessage.success(`证书已发放：${result.certificateNo}`)
    issueDialog.value = false
    load()
  } finally {
    saving.value = false
  }
}

async function replace(row: Record<string, any>) {
  const { value } = await ElMessageBox.prompt('请输入换发原因', '换发毕业证', { inputPlaceholder: '原证书遗失/损坏，申请换发' })
  await replaceCertificate(row.id, { reason: value })
  ElMessage.success('已生成换发证书')
  load()
}

async function revoke(row: Record<string, any>) {
  await ElMessageBox.confirm(`确认撤销证书 ${row.certificateNo}？`, '撤销证书', { type: 'warning' })
  await revokeCertificate(row.id)
  ElMessage.success('证书已撤销')
  load()
}

onMounted(load)
</script>

<style scoped>
.page { display: flex; flex-direction: column; gap: 16px; }
.pager { margin-top: 16px; justify-content: flex-end; }
</style>