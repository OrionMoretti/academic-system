<template>
  <div class="warning-page">
    <div class="page-heading">
      <div>
        <div class="page-title">学业预警</div>
        <div class="page-subtitle">按学期 GPA、学年不及格学分、两学年累计不及格学分三类规则跑批，支持系部跟进与家长通知记录。</div>
      </div>
      <el-button type="primary" @click="runVisible = true">
        <el-icon><Warning /></el-icon>
        发起预警跑批
      </el-button>
    </div>

    <div class="summary-grid">
      <div class="summary-item" v-for="item in summaryCards" :key="item.label">
        <div class="summary-label">{{ item.label }}</div>
        <div class="summary-value" :class="item.tone">{{ item.value }}</div>
        <div class="summary-hint">{{ item.hint }}</div>
      </div>
    </div>

    <el-card class="panel" shadow="never">
      <el-tabs v-model="activeTab" @tab-change="handleTabChange">
        <el-tab-pane label="预警批次" name="batch">
          <div class="filter-bar">
            <TermSelect v-model="batchQuery.termId" placeholder="全部学期" style="width: 190px" />
            <el-select v-model="batchQuery.batchType" placeholder="全部类型" clearable style="width: 150px">
              <el-option label="学期预警" value="SEMESTER" />
              <el-option label="学年预警" value="YEAR" />
              <el-option label="两学年预警" value="TWO_YEAR" />
            </el-select>
            <el-select v-model="batchQuery.status" placeholder="全部状态" clearable style="width: 150px">
              <el-option label="已完成" value="FINISHED" />
              <el-option label="草稿" value="DRAFT" />
            </el-select>
            <el-button type="primary" plain @click="loadBatches">查询</el-button>
            <el-button @click="resetBatchQuery">重置</el-button>
          </div>

          <el-table :data="batches" v-loading="batchLoading" stripe>
            <el-table-column prop="batchNo" label="批次号" min-width="190" />
            <el-table-column label="学期" width="130">
              <template #default="{ row }">{{ row.termCode || row.termId }}</template>
            </el-table-column>
            <el-table-column label="批次类型" width="120">
              <template #default="{ row }">
                <el-tag :type="batchTypeTone(row.batchType)" effect="light">{{ batchTypeLabel(row.batchType) }}</el-tag>
              </template>
            </el-table-column>
            <el-table-column prop="totalStudents" label="扫描人数" width="100" align="center" />
            <el-table-column prop="warningCount" label="预警人数" width="100" align="center" />
            <el-table-column label="执行时间" min-width="180">
              <template #default="{ row }">{{ row.startTime || row.createTime || '-' }}</template>
            </el-table-column>
            <el-table-column label="状态" width="100">
              <template #default="{ row }">
                <el-tag :type="row.status === 'FINISHED' ? 'success' : 'info'" effect="light">
                  {{ row.status === 'FINISHED' ? '已完成' : row.status }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column label="操作" width="110" fixed="right">
              <template #default="{ row }">
                <el-button link type="primary" @click="openBatch(row)">查看名单</el-button>
              </template>
            </el-table-column>
          </el-table>

          <div class="pager">
            <el-pagination
              v-model:current-page="batchPage.pageNum"
              v-model:page-size="batchPage.pageSize"
              :total="batchTotal"
              :page-sizes="[10, 20, 50]"
              layout="total, sizes, prev, pager, next"
              @change="loadBatches"
            />
          </div>
        </el-tab-pane>

        <el-tab-pane label="预警名单" name="record">
          <div class="filter-bar">
            <TermSelect v-model="recordQuery.termId" placeholder="全部学期" style="width: 180px" />
            <el-select v-model="recordQuery.warnType" placeholder="预警类型" clearable style="width: 150px">
              <el-option label="成绩警告" value="SCORE_WARNING" />
              <el-option label="学业危机" value="ACADEMIC_CRISIS" />
            </el-select>
            <el-select v-model="recordQuery.level" placeholder="预警级别" clearable style="width: 140px">
              <el-option label="学期" value="SEMESTER" />
              <el-option label="学年" value="YEAR" />
              <el-option label="两学年" value="TWO_YEAR" />
            </el-select>
            <el-select v-model="recordQuery.status" placeholder="处理状态" clearable style="width: 140px">
              <el-option label="待处理" value="ACTIVE" />
              <el-option label="已跟进" value="HANDLED" />
              <el-option label="已关闭" value="CLOSED" />
            </el-select>
            <el-input v-model="recordQuery.studentNo" placeholder="学号" clearable style="width: 160px" @keyup.enter="loadRecords" />
            <el-button type="primary" plain @click="loadRecords">查询</el-button>
            <el-button @click="resetRecordQuery">重置</el-button>
          </div>

          <el-table :data="records" v-loading="recordLoading" stripe>
            <el-table-column prop="studentNo" label="学号" width="120" />
            <el-table-column prop="studentName" label="姓名" width="100" />
            <el-table-column prop="majorName" label="专业" min-width="140" show-overflow-tooltip />
            <el-table-column prop="className" label="班级" min-width="160" show-overflow-tooltip />
            <el-table-column label="预警类型" width="120">
              <template #default="{ row }">
                <el-tag :type="row.warnType === 'SCORE_WARNING' ? 'warning' : 'danger'" effect="light">
                  {{ row.warnType === 'SCORE_WARNING' ? '成绩警告' : '学业危机' }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column label="级别" width="90">
              <template #default="{ row }">{{ levelLabel(row.level) }}</template>
            </el-table-column>
            <el-table-column label="GPA" width="90" align="right">
              <template #default="{ row }">{{ row.gpa ?? '-' }}</template>
            </el-table-column>
            <el-table-column label="不及格/修读" width="120" align="center">
              <template #default="{ row }">{{ row.failedCredits ?? '-' }} / {{ row.totalCredits ?? '-' }}</template>
            </el-table-column>
            <el-table-column label="状态" width="100">
              <template #default="{ row }">
                <el-tag :type="statusTone(row.status)" effect="light">{{ statusLabel(row.status) }}</el-tag>
              </template>
            </el-table-column>
            <el-table-column label="操作" width="100" fixed="right">
              <template #default="{ row }">
                <el-button link type="primary" @click="openRecord(row)">详情</el-button>
              </template>
            </el-table-column>
          </el-table>

          <div class="pager">
            <el-pagination
              v-model:current-page="recordPage.pageNum"
              v-model:page-size="recordPage.pageSize"
              :total="recordTotal"
              :page-sizes="[10, 20, 50]"
              layout="total, sizes, prev, pager, next"
              @change="loadRecords"
            />
          </div>
        </el-tab-pane>
      </el-tabs>
    </el-card>

    <el-dialog v-model="runVisible" title="发起学业预警跑批" width="520px">
      <el-form label-width="90px">
        <el-form-item label="学期" required>
          <TermSelect v-model="runForm.termId" placeholder="请选择学期" />
        </el-form-item>
        <el-form-item label="批次类型" required>
          <el-radio-group v-model="runForm.batchType">
            <el-radio-button label="SEMESTER">学期 GPA</el-radio-button>
            <el-radio-button label="YEAR">学年不及格</el-radio-button>
            <el-radio-button label="TWO_YEAR">两学年累计</el-radio-button>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="备注">
          <el-input v-model="runForm.remark" type="textarea" :rows="3" maxlength="500" show-word-limit placeholder="如：2024-2025 学年学业预警" />
        </el-form-item>
        <div class="run-tip">同一学期同一批次类型只允许存在一个已完成批次；跑批将扫描全部在校学生，命中规则后自动生成预警记录与通知。</div>
      </el-form>
      <template #footer>
        <el-button @click="runVisible = false">取消</el-button>
        <el-button type="primary" :loading="running" @click="handleRun">开始跑批</el-button>
      </template>
    </el-dialog>

    <el-drawer v-model="detailVisible" title="预警详情" size="620px">
      <div v-if="detail" v-loading="detailLoading">
        <el-descriptions :column="2" border>
          <el-descriptions-item label="学号">{{ detail.studentNo }}</el-descriptions-item>
          <el-descriptions-item label="姓名">{{ detail.studentName }}</el-descriptions-item>
          <el-descriptions-item label="专业">{{ detail.majorName || '-' }}</el-descriptions-item>
          <el-descriptions-item label="班级">{{ detail.className || '-' }}</el-descriptions-item>
          <el-descriptions-item label="预警类型">{{ detail.warnType === 'SCORE_WARNING' ? '成绩警告' : '学业危机' }}</el-descriptions-item>
          <el-descriptions-item label="预警级别">{{ levelLabel(detail.level) }}</el-descriptions-item>
          <el-descriptions-item label="GPA">{{ detail.gpa ?? '-' }}</el-descriptions-item>
          <el-descriptions-item label="不及格学分">{{ detail.failedCredits ?? '-' }}</el-descriptions-item>
          <el-descriptions-item label="修读学分">{{ detail.totalCredits ?? '-' }}</el-descriptions-item>
          <el-descriptions-item label="不及格占比">{{ formatRatio(detail.ratio) }}</el-descriptions-item>
          <el-descriptions-item label="学期">{{ detail.termCode || detail.termId }}</el-descriptions-item>
          <el-descriptions-item label="状态">
            <el-tag :type="statusTone(detail.status)" effect="light">{{ statusLabel(detail.status) }}</el-tag>
          </el-descriptions-item>
        </el-descriptions>

        <div class="drawer-actions">
          <el-button v-if="detail.status === 'ACTIVE'" type="warning" plain @click="markHandled">标记已跟进</el-button>
          <el-button v-if="detail.status !== 'CLOSED'" type="success" plain @click="markClosed">关闭预警</el-button>
          <el-button type="primary" plain @click="noticeVisible = true">补发通知</el-button>
        </div>

        <el-divider content-position="left">跟进记录</el-divider>
        <el-empty v-if="!detail.handles.length" description="暂无跟进记录" :image-size="60" />
        <el-timeline v-else>
          <el-timeline-item v-for="item in detail.handles" :key="item.id" :timestamp="item.handleTime || item.createTime" placement="top">
            <div class="timeline-title">{{ handleTypeLabel(item.handleType) }} · 下次跟进 {{ item.nextFollowDate || '未设置' }}</div>
            <div class="timeline-content">{{ item.content }}</div>
            <div v-if="item.remark" class="timeline-remark">{{ item.remark }}</div>
          </el-timeline-item>
        </el-timeline>

        <el-card v-if="detail.status !== 'CLOSED'" shadow="never" class="sub-card">
          <div class="sub-title">登记跟进</div>
          <el-form label-width="86px" size="small">
            <el-form-item label="跟进方式">
              <el-select v-model="handleForm.handleType" style="width: 220px">
                <el-option label="谈心谈话" value="TALK" />
                <el-option label="家长联系" value="VISIT" />
                <el-option label="帮扶计划" value="PLAN" />
                <el-option label="其他" value="OTHER" />
              </el-select>
            </el-form-item>
            <el-form-item label="跟进内容">
              <el-input v-model="handleForm.content" type="textarea" :rows="3" maxlength="2000" show-word-limit />
            </el-form-item>
            <el-form-item label="下次跟进">
              <el-date-picker v-model="handleForm.nextFollowDate" type="date" value-format="YYYY-MM-DD" placeholder="可选" />
            </el-form-item>
            <el-button type="primary" size="small" :loading="handleSubmitting" @click="submitHandle">保存跟进</el-button>
          </el-form>
        </el-card>

        <el-divider content-position="left">通知记录</el-divider>
        <el-empty v-if="!detail.notices.length" description="暂无通知记录" :image-size="60" />
        <el-table v-else :data="detail.notices" size="small">
          <el-table-column label="通知对象" width="100">
            <template #default="{ row }">{{ targetLabel(row.targetType) }}</template>
          </el-table-column>
          <el-table-column label="渠道" width="90">
            <template #default="{ row }">{{ channelLabel(row.channel) }}</template>
          </el-table-column>
          <el-table-column label="联系方式" width="130">
            <template #default="{ row }">{{ row.contactMasked || '-' }}</template>
          </el-table-column>
          <el-table-column label="状态" width="90">
            <template #default="{ row }">{{ row.sendStatus === 'SENT' ? '已发送' : row.sendStatus === 'PENDING' ? '待发送' : row.sendStatus }}</template>
          </el-table-column>
          <el-table-column prop="sendTime" label="发送时间" min-width="150" />
        </el-table>
      </div>
    </el-drawer>

    <el-dialog v-model="noticeVisible" title="补发预警通知" width="460px">
      <el-form label-width="90px">
        <el-form-item label="通知对象">
          <el-select v-model="noticeForm.targetType" style="width: 220px">
            <el-option label="学生" value="STUDENT" />
            <el-option label="家长" value="PARENT" />
            <el-option label="系部" value="DEPT" />
          </el-select>
        </el-form-item>
        <el-form-item label="通知渠道">
          <el-select v-model="noticeForm.channel" style="width: 220px">
            <el-option label="站内信" value="PORTAL" />
            <el-option label="打印" value="PRINT" />
          </el-select>
        </el-form-item>
        <el-form-item label="备注">
          <el-input v-model="noticeForm.remark" type="textarea" :rows="3" maxlength="500" show-word-limit />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="noticeVisible = false">取消</el-button>
        <el-button type="primary" :loading="noticeSubmitting" @click="submitNotice">发送</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Warning } from '@element-plus/icons-vue'
import TermSelect from '@/components/TermSelect.vue'
import {
  addWarningHandle,
  addWarningNotice,
  getWarningRecord,
  getWarningSummary,
  listWarningBatches,
  listWarningRecords,
  runWarningBatch,
  updateWarningStatus,
  type WarningBatch,
  type WarningDetail,
  type WarningRecord
} from '@/api/warning'

const activeTab = ref<'batch' | 'record'>('batch')
const batches = ref<WarningBatch[]>([])
const records = ref<WarningRecord[]>([])
const batchLoading = ref(false)
const recordLoading = ref(false)
const batchTotal = ref(0)
const recordTotal = ref(0)
const batchPage = reactive({ pageNum: 1, pageSize: 10 })
const recordPage = reactive({ pageNum: 1, pageSize: 10 })
const batchQuery = reactive({ termId: '', batchType: '', status: '' })
const recordQuery = reactive({ termId: '', warnType: '', level: '', status: '', studentNo: '' })
const summary = reactive({ total: 0, active: 0, handled: 0, closed: 0, scoreWarning: 0, academicCrisis: 0 })

const runVisible = ref(false)
const running = ref(false)
const runForm = reactive<{ termId: string; batchType: 'SEMESTER' | 'YEAR' | 'TWO_YEAR'; remark: string }>({
  termId: '',
  batchType: 'SEMESTER',
  remark: ''
})

const detailVisible = ref(false)
const detailLoading = ref(false)
const detail = ref<WarningDetail | null>(null)
const handleSubmitting = ref(false)
const handleForm = reactive({ handleType: 'TALK', content: '', nextFollowDate: '' })
const noticeVisible = ref(false)
const noticeSubmitting = ref(false)
const noticeForm = reactive({ targetType: 'PARENT', channel: 'PRINT', remark: '' })

const summaryCards = computed(() => [
  { label: '累计预警', value: summary.total, hint: '全部批次记录', tone: 'brand' },
  { label: '待处理', value: summary.active, hint: '需要系部跟进', tone: 'warn' },
  { label: '已跟进', value: summary.handled, hint: '已登记帮扶', tone: 'blue' },
  { label: '成绩警告', value: summary.scoreWarning, hint: '学期 GPA 偏低', tone: 'orange' },
  { label: '学业危机', value: summary.academicCrisis, hint: '学年/两学年预警', tone: 'red' }
])

onMounted(async () => {
  await Promise.all([loadBatches(), loadSummary()])
})

async function loadSummary() {
  const data = await getWarningSummary()
  summary.total = Number(data.total || 0)
  summary.active = Number(data.active || 0)
  summary.handled = Number(data.handled || 0)
  summary.closed = Number(data.closed || 0)
  summary.scoreWarning = Number(data.scoreWarning || 0)
  summary.academicCrisis = Number(data.academicCrisis || 0)
}

async function loadBatches() {
  batchLoading.value = true
  try {
    const data = await listWarningBatches({
      pageNum: batchPage.pageNum,
      pageSize: batchPage.pageSize,
      termId: batchQuery.termId || undefined,
      batchType: batchQuery.batchType || undefined,
      status: batchQuery.status || undefined
    })
    batches.value = data.records
    batchTotal.value = Number(data.total || 0)
  } finally {
    batchLoading.value = false
  }
}

async function loadRecords() {
  recordLoading.value = true
  try {
    const data = await listWarningRecords({
      pageNum: recordPage.pageNum,
      pageSize: recordPage.pageSize,
      termId: recordQuery.termId || undefined,
      warnType: recordQuery.warnType || undefined,
      level: recordQuery.level || undefined,
      status: recordQuery.status || undefined,
      studentNo: recordQuery.studentNo || undefined
    })
    records.value = data.records
    recordTotal.value = Number(data.total || 0)
  } finally {
    recordLoading.value = false
  }
}

function handleTabChange() {
  if (activeTab.value === 'record' && records.value.length === 0) loadRecords()
}

function resetBatchQuery() {
  batchQuery.termId = ''
  batchQuery.batchType = ''
  batchQuery.status = ''
  batchPage.pageNum = 1
  loadBatches()
}

function resetRecordQuery() {
  recordQuery.termId = ''
  recordQuery.warnType = ''
  recordQuery.level = ''
  recordQuery.status = ''
  recordQuery.studentNo = ''
  recordPage.pageNum = 1
  loadRecords()
}

function openBatch(row: WarningBatch) {
  activeTab.value = 'record'
  recordQuery.termId = String(row.termId)
  recordPage.pageNum = 1
  loadRecords()
}

async function handleRun() {
  if (!runForm.termId) {
    ElMessage.warning('请选择学期')
    return
  }
  running.value = true
  try {
    const data = await runWarningBatch({ ...runForm })
    ElMessage.success(`批次 ${data.batchNo} 执行完成，预警 ${data.warningCount ?? 0} 人`)
    runVisible.value = false
    await Promise.all([loadBatches(), loadSummary()])
    if (activeTab.value === 'record') await loadRecords()
  } finally {
    running.value = false
  }
}

async function openRecord(row: WarningRecord) {
  detailVisible.value = true
  detailLoading.value = true
  detail.value = null
  try {
    detail.value = await getWarningRecord(row.id)
    handleForm.handleType = 'TALK'
    handleForm.content = ''
    handleForm.nextFollowDate = ''
  } finally {
    detailLoading.value = false
  }
}

async function refreshDetail() {
  if (detail.value) {
    detail.value = await getWarningRecord(detail.value.id)
    await loadSummary()
  }
}

async function submitHandle() {
  if (!detail.value) return
  if (!handleForm.content.trim()) {
    ElMessage.warning('请填写跟进内容')
    return
  }
  handleSubmitting.value = true
  try {
    await addWarningHandle(detail.value.id, {
      handleType: handleForm.handleType,
      content: handleForm.content,
      nextFollowDate: handleForm.nextFollowDate || undefined
    })
    ElMessage.success('跟进记录已保存')
    await refreshDetail()
  } finally {
    handleSubmitting.value = false
  }
}

async function markHandled() {
  if (!detail.value) return
  await ElMessageBox.confirm('确认标记为已跟进？请确保已登记至少一条跟进记录。', '提示', { type: 'warning' })
  await updateWarningStatus(detail.value.id, { status: 'HANDLED' })
  ElMessage.success('已标记为已跟进')
  await Promise.all([refreshDetail(), loadRecords()])
}

async function markClosed() {
  if (!detail.value) return
  await ElMessageBox.confirm('关闭后该预警不再出现在待处理列表，确认关闭？', '提示', { type: 'warning' })
  await updateWarningStatus(detail.value.id, { status: 'CLOSED', handleRemark: '系部已完成帮扶并关闭' })
  ElMessage.success('预警已关闭')
  await Promise.all([refreshDetail(), loadRecords()])
}

async function submitNotice() {
  if (!detail.value) return
  noticeSubmitting.value = true
  try {
    await addWarningNotice(detail.value.id, { ...noticeForm })
    ElMessage.success('通知已生成')
    noticeVisible.value = false
    await refreshDetail()
  } finally {
    noticeSubmitting.value = false
  }
}

function batchTypeLabel(type: string) {
  return { SEMESTER: '学期预警', YEAR: '学年预警', TWO_YEAR: '两学年预警' }[type] || type
}

function batchTypeTone(type: string): 'warning' | 'danger' | 'info' {
  return type === 'SEMESTER' ? 'warning' : type === 'YEAR' ? 'danger' : 'info'
}

function levelLabel(level: string) {
  return { SEMESTER: '学期', YEAR: '学年', TWO_YEAR: '两学年' }[level] || level
}

function statusLabel(status: string) {
  return { ACTIVE: '待处理', HANDLED: '已跟进', CLOSED: '已关闭' }[status] || status
}

function statusTone(status: string): 'warning' | 'primary' | 'success' {
  return status === 'ACTIVE' ? 'warning' : status === 'HANDLED' ? 'primary' : 'success'
}

function handleTypeLabel(type: string) {
  return { TALK: '谈心谈话', VISIT: '家长联系', PLAN: '帮扶计划', OTHER: '其他' }[type] || type
}

function targetLabel(type: string) {
  return { STUDENT: '学生', PARENT: '家长', DEPT: '系部' }[type] || type
}

function channelLabel(channel: string) {
  return { PORTAL: '站内信', PRINT: '打印', SMS: '短信', EMAIL: '邮件' }[channel] || channel
}

function formatRatio(ratio?: string) {
  if (ratio === undefined || ratio === null || ratio === '') return '-'
  return `${(Number(ratio) * 100).toFixed(1)}%`
}
</script>

<style scoped>
.warning-page {
  display: flex;
  flex-direction: column;
  gap: 18px;
}

.summary-grid {
  display: grid;
  grid-template-columns: repeat(5, minmax(0, 1fr));
  gap: 14px;
}

.summary-item {
  position: relative;
  overflow: hidden;
  padding: 18px 20px;
  border-radius: var(--jwc-radius);
  background: #fff;
  border: 1px solid rgba(37, 83, 168, 0.08);
  box-shadow: 0 10px 26px rgba(21, 52, 112, 0.06);
}

.summary-item::after {
  content: '';
  position: absolute;
  right: -18px;
  top: -18px;
  width: 72px;
  height: 72px;
  border-radius: 50%;
  background: linear-gradient(135deg, rgba(47, 107, 255, 0.12), rgba(20, 184, 212, 0.02));
}

.summary-label {
  color: var(--jwc-muted);
  font-size: 13px;
}

.summary-value {
  margin-top: 8px;
  font-size: 30px;
  font-weight: 700;
  color: var(--jwc-ink);
}

.summary-value.warn { color: #d97706; }
.summary-value.red { color: #dc2626; }
.summary-value.blue { color: #2563eb; }
.summary-value.orange { color: #ea580c; }
.summary-value.brand { color: var(--jwc-brand); }

.summary-hint {
  margin-top: 4px;
  color: #8a97b1;
  font-size: 12px;
}

.panel {
  border-radius: var(--jwc-radius);
  border: 1px solid rgba(37, 83, 168, 0.08);
  box-shadow: 0 14px 34px rgba(21, 52, 112, 0.06);
}

.filter-bar {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
  align-items: center;
  margin-bottom: 14px;
}

.pager {
  display: flex;
  justify-content: flex-end;
  margin-top: 16px;
}

.run-tip {
  padding: 10px 12px;
  border-radius: 10px;
  background: #f3f7ff;
  color: #5a6b8c;
  font-size: 12px;
  line-height: 1.7;
}

.drawer-actions {
  display: flex;
  gap: 10px;
  margin: 18px 0 4px;
}

.timeline-title {
  font-weight: 600;
  color: var(--jwc-ink);
}

.timeline-content {
  margin-top: 4px;
  color: #44536f;
  line-height: 1.7;
}

.timeline-remark {
  margin-top: 4px;
  color: #8a97b1;
  font-size: 12px;
}

.sub-card {
  margin-top: 14px;
  border-radius: 14px;
  border: 1px dashed rgba(37, 83, 168, 0.18);
}

.sub-title {
  font-weight: 600;
  margin-bottom: 10px;
  color: var(--jwc-ink);
}

@media (max-width: 1100px) {
  .summary-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}
</style>