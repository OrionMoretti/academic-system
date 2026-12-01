<template>
  <div class="page">
    <div class="page-heading">
      <div>
        <h1 class="page-title">毕业审核</h1>
        <p class="page-subtitle">按专业与年级跑批，核验培养方案学分、有效成绩、学分认定与处分状态</p>
      </div>
      <div>
        <el-button :icon="Download" @click="exportCsv">导出审核结果</el-button>
        <el-button type="primary" :icon="VideoPlay" @click="runDialog = true">发起毕业审核</el-button>
      </div>
    </div>

    <el-card shadow="never">
      <el-form :inline="true" @submit.prevent>
        <el-form-item label="审核批次"><el-input v-model="query.batchNo" clearable placeholder="如 GRAD-2026-001" style="width: 210px" /></el-form-item>
        <el-form-item label="结论">
          <el-select v-model="query.result" clearable placeholder="全部" style="width: 120px">
            <el-option label="通过" value="PASS" />
            <el-option label="不通过" value="FAIL" />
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
        <el-table-column prop="batchNo" label="审核批次" width="170" />
        <el-table-column prop="studentNo" label="学号" width="120" />
        <el-table-column prop="studentName" label="姓名" width="100" />
        <el-table-column prop="majorName" label="专业" min-width="140" />
        <el-table-column prop="totalRequired" label="要求学分" width="100" />
        <el-table-column prop="totalEarned" label="已获学分" width="100" />
        <el-table-column prop="totalRecognized" label="认定学分" width="100" />
        <el-table-column prop="result" label="结论" width="100">
          <template #default="{ row }">
            <el-tag :type="row.result === 'PASS' ? 'success' : row.result === 'COMPLETED' ? 'primary' : 'danger'">{{ resultLabel(row.result) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="auditTime" label="审核时间" width="180" />
        <el-table-column label="操作" width="100" fixed="right">
          <template #default="{ row }"><el-button link type="primary" @click="openDetail(row)">详情</el-button></template>
        </el-table-column>
      </el-table>
      <el-pagination v-model:current-page="query.pageNum" v-model:page-size="query.pageSize" class="pager" layout="total, sizes, prev, pager, next" :total="Number(total)" @change="load" />
    </el-card>

    <el-dialog v-model="runDialog" title="发起毕业审核" width="540px">
      <el-form label-width="100px">
        <el-form-item label="年级"><el-input-number v-model="runForm.gradeYear" :min="2000" :max="2100" style="width: 100%" /></el-form-item>
        <el-form-item label="专业">
          <el-select v-model="runForm.majorId" clearable placeholder="全部专业" style="width: 100%">
            <el-option v-for="item in majorOptions" :key="String(item.id)" :label="String(item.name ?? item.majorName ?? item.id)" :value="String(item.id)" />
          </el-select>
        </el-form-item>
        <el-form-item label="批次号"><el-input v-model="runForm.batchNo" placeholder="留空自动生成 GRAD-年份-序号" /></el-form-item>
      </el-form>
      <el-alert type="warning" :closable="false" show-icon title="审核将读取当前培养方案、有效成绩、学分认定与处分记录；重复发起会生成新批次。" />
      <template #footer>
        <el-button @click="runDialog = false">取消</el-button>
        <el-button type="primary" :loading="running" @click="run">开始审核</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="detailDialog" title="毕业审核详情" width="780px">
      <template v-if="detail">
        <el-descriptions :column="3" border>
          <el-descriptions-item label="学生">{{ detail.studentNo }} {{ detail.studentName }}</el-descriptions-item>
          <el-descriptions-item label="批次">{{ detail.batchNo }}</el-descriptions-item>
          <el-descriptions-item label="结论">{{ resultLabel(detail.result) }}</el-descriptions-item>
          <el-descriptions-item label="要求学分">{{ detail.totalRequired }}</el-descriptions-item>
          <el-descriptions-item label="已获学分">{{ detail.totalEarned }}</el-descriptions-item>
          <el-descriptions-item label="认定学分">{{ detail.totalRecognized }}</el-descriptions-item>
          <el-descriptions-item label="审核意见" :span="3">{{ detail.remark || '-' }}</el-descriptions-item>
        </el-descriptions>
        <el-table :data="detail.details || []" size="small" stripe class="detail-table">
          <el-table-column prop="itemType" label="审核项" width="140" />
          <el-table-column prop="itemName" label="项目" min-width="180" />
          <el-table-column prop="requiredValue" label="要求" width="100" />
          <el-table-column prop="actualValue" label="实际" width="100" />
          <el-table-column prop="result" label="结论" width="90">
            <template #default="{ row }">{{ row.result === 'PASS' ? '通过' : '不通过' }}</template>
          </el-table-column>
          <el-table-column prop="remark" label="说明" min-width="160" />
        </el-table>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { Download, Search, VideoPlay } from '@element-plus/icons-vue'
import { fetchBaseAll, type BaseRecord } from '@/api/base'
import { getGraduationAudit, listGraduationAudits, runGraduationAudit } from '@/api/student'

const query = reactive<Record<string, any>>({ batchNo: '', result: '', pageNum: 1, pageSize: 10 })
const rows = ref<Record<string, any>[]>([])
const total = ref(0)
const loading = ref(false)
const running = ref(false)
const runDialog = ref(false)
const detailDialog = ref(false)
const detail = ref<Record<string, any> | null>(null)
const majorOptions = ref<BaseRecord[]>([])
const runForm = reactive({ gradeYear: 2022, majorId: '', batchNo: '' })

function resultLabel(value: string) {
  if (value === 'PASS') return '准予毕业'
  if (value === 'COMPLETED') return '结业'
  return '未通过'
}

async function load() {
  loading.value = true
  try {
    const page = await listGraduationAudits(query)
    rows.value = page.records
    total.value = Number(page.total)
  } finally {
    loading.value = false
  }
}

function reset() {
  query.batchNo = ''
  query.result = ''
  query.pageNum = 1
  load()
}

async function run() {
  running.value = true
  try {
    const result = await runGraduationAudit(runForm)
    ElMessage.success(`审核完成：批次 ${result.batchNo}，共 ${result.total} 人，通过 ${result.pass} 人，不通过 ${result.fail} 人`)
    runDialog.value = false
    load()
  } finally {
    running.value = false
  }
}

async function openDetail(row: Record<string, any>) {
  const raw = await getGraduationAudit(row.id)
  detail.value = { ...(raw.audit ?? {}), ...(raw.student ?? {}), details: raw.details ?? [] }
  detailDialog.value = true
}

function exportCsv() {
  window.open(`/api/students/graduation-audits/export?batchNo=${encodeURIComponent(query.batchNo || '')}`, '_blank')
}

onMounted(async () => {
  majorOptions.value = await fetchBaseAll<BaseRecord>('majors', { status: 1 })
  load()
})
</script>

<style scoped>
.page { display: flex; flex-direction: column; gap: 16px; }
.pager { margin-top: 16px; justify-content: flex-end; }
.detail-table { margin-top: 18px; }
</style>