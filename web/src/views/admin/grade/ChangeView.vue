<template>
  <div class="page-container">
    <div class="page-heading">
      <div>
        <h2 class="page-title">成绩修改申请</h2>
        <p class="page-subtitle">已发布成绩的修改需经系部初审、教务复审；通过后学生成绩与绩点同步更新。</p>
      </div>
    </div>

    <el-card class="panel" shadow="never">
      <div class="filters">
        <el-radio-group v-model="status" class="status-tabs" @change="handleStatusChange">
          <el-radio-button v-for="option in statusOptions" :key="option.value" :value="option.value">
            {{ option.label }}
          </el-radio-button>
        </el-radio-group>
        <div class="filters-right">
          <el-select v-model="classId" placeholder="全部教学班" class="class-filter" clearable filterable @change="handleSearch">
            <el-option
              v-for="item in classOptions"
              :key="item.classId"
              :label="`${item.classCode} · ${item.courseName}`"
              :value="item.classId"
            />
          </el-select>
          <el-button :icon="Refresh" @click="loadApplies">刷新</el-button>
        </div>
      </div>
    </el-card>

    <el-card class="panel" shadow="never">
      <el-table v-loading="loading" :data="applies" stripe class="data-table" empty-text="暂无成绩修改申请">
        <el-table-column label="申请单号" prop="applyNo" width="170" show-overflow-tooltip />
        <el-table-column label="学号" prop="studentNo" width="110" />
        <el-table-column label="姓名" prop="studentName" width="90" />
        <el-table-column label="课程 / 教学班" min-width="190" show-overflow-tooltip>
          <template #default="{ row }">
            <div class="cell-title">{{ row.courseName || '—' }}</div>
            <div class="cell-sub">{{ row.classCode || '—' }}</div>
          </template>
        </el-table-column>
        <el-table-column label="成绩变更" width="190" align="center">
          <template #default="{ row }">
            <span class="old-score">{{ formatScore(row.oldTotalScore) }}</span>
            <span class="arrow">→</span>
            <span class="new-score">{{ formatScore(row.newTotalScore) }}</span>
            <div class="cell-sub">绩点 {{ formatScore(row.oldGradePoint) }} → {{ formatScore(row.newGradePoint) }}</div>
          </template>
        </el-table-column>
        <el-table-column label="申请人" prop="applicantName" width="100" />
        <el-table-column label="申请时间" width="170">
          <template #default="{ row }">{{ formatDateTimeText(row.applyTime) }}</template>
        </el-table-column>
        <el-table-column label="状态" width="110" align="center">
          <template #default="{ row }">
            <el-tag :type="changeStatusMeta(row.status).type" effect="light" size="small">
              {{ changeStatusMeta(row.status).label }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="240" align="center" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="openDetail(row)">详情</el-button>
            <template v-if="row.status === 'PENDING'">
              <el-button link type="success" @click="handleAudit(row, 'dept', 'APPROVE')">初审通过</el-button>
              <el-button link type="danger" @click="handleAudit(row, 'dept', 'REJECT')">初审驳回</el-button>
              <el-button v-if="isApplicant(row)" link type="info" @click="handleWithdraw(row)">撤回</el-button>
            </template>
            <template v-else-if="row.status === 'DEPT_APPROVED'">
              <el-button link type="success" @click="handleAudit(row, 'academic', 'APPROVE')">复审通过</el-button>
              <el-button link type="danger" @click="handleAudit(row, 'academic', 'REJECT')">复审驳回</el-button>
            </template>
          </template>
        </el-table-column>
      </el-table>
      <div class="pager">
        <el-pagination
          v-model:current-page="page.pageNum"
          v-model:page-size="page.pageSize"
          background
          layout="total, sizes, prev, pager, next"
          :total="page.total"
          :page-sizes="[10, 20, 50]"
          @current-change="loadApplies"
          @size-change="handleSizeChange"
        />
      </div>
    </el-card>

    <el-drawer v-model="detailVisible" title="申请详情" size="760px" destroy-on-close>
      <div v-loading="detailLoading" class="detail-body">
        <template v-if="detail">
          <el-descriptions :column="2" border size="small">
            <el-descriptions-item label="申请单号">{{ detail.applyNo || '—' }}</el-descriptions-item>
            <el-descriptions-item label="状态">
              <el-tag :type="changeStatusMeta(detail.status).type" effect="light" size="small">
                {{ changeStatusMeta(detail.status).label }}
              </el-tag>
            </el-descriptions-item>
            <el-descriptions-item label="学号">{{ detail.studentNo || '—' }}</el-descriptions-item>
            <el-descriptions-item label="姓名">{{ detail.studentName || '—' }}</el-descriptions-item>
            <el-descriptions-item label="课程">{{ detail.courseName || '—' }}</el-descriptions-item>
            <el-descriptions-item label="教学班">{{ detail.classCode || '—' }}</el-descriptions-item>
            <el-descriptions-item label="原总评">{{ formatScore(detail.oldTotalScore) }}</el-descriptions-item>
            <el-descriptions-item label="新总评">{{ formatScore(detail.newTotalScore) }}</el-descriptions-item>
            <el-descriptions-item label="原绩点">{{ formatScore(detail.oldGradePoint) }}</el-descriptions-item>
            <el-descriptions-item label="新绩点">{{ formatScore(detail.newGradePoint) }}</el-descriptions-item>
            <el-descriptions-item label="新等级">{{ levelLabel(detail.newLevelResult) }}</el-descriptions-item>
            <el-descriptions-item label="申请人">{{ detail.applicantName || '—' }}</el-descriptions-item>
            <el-descriptions-item label="申请时间">{{ formatDateTimeText(detail.applyTime) }}</el-descriptions-item>
            <el-descriptions-item label="附件">{{ detail.attachmentFileId ? `文件 ID：${detail.attachmentFileId}` : '—' }}</el-descriptions-item>
            <el-descriptions-item label="申请理由" :span="2">{{ detail.reason || '—' }}</el-descriptions-item>
            <el-descriptions-item label="系部初审人">{{ detail.deptAuditBy || '—' }}</el-descriptions-item>
            <el-descriptions-item label="系部初审时间">{{ formatDateTimeText(detail.deptAuditTime) }}</el-descriptions-item>
            <el-descriptions-item label="系部意见" :span="2">{{ detail.deptAuditComment || '—' }}</el-descriptions-item>
            <el-descriptions-item label="教务复审人">{{ detail.academicAuditBy || '—' }}</el-descriptions-item>
            <el-descriptions-item label="教务复审时间">{{ formatDateTimeText(detail.academicAuditTime) }}</el-descriptions-item>
            <el-descriptions-item label="教务意见" :span="2">{{ detail.academicAuditComment || '—' }}</el-descriptions-item>
          </el-descriptions>

          <div class="drawer-actions">
            <template v-if="detail.status === 'PENDING'">
              <el-button type="primary" @click="handleAuditFromDetail('dept', 'APPROVE')">系部初审通过</el-button>
              <el-button type="danger" plain @click="handleAuditFromDetail('dept', 'REJECT')">系部初审驳回</el-button>
            </template>
            <template v-else-if="detail.status === 'DEPT_APPROVED'">
              <el-button type="primary" @click="handleAuditFromDetail('academic', 'APPROVE')">教务复审通过</el-button>
              <el-button type="danger" plain @click="handleAuditFromDetail('academic', 'REJECT')">教务复审驳回</el-button>
            </template>
            <el-button v-if="detail.status === 'PENDING' && isApplicant(detail)" @click="handleWithdraw(detail)">撤回申请</el-button>
          </div>

          <div class="drawer-section-title">成绩变更日志</div>
          <el-table :data="detail.gradeLogs" size="small" border empty-text="暂无变更日志">
            <el-table-column label="操作" prop="action" width="120" />
            <el-table-column label="操作人" prop="operatorId" width="100" />
            <el-table-column label="时间" width="170">
              <template #default="{ row }">{{ formatDateTimeText(row.operateTime) }}</template>
            </el-table-column>
            <el-table-column label="备注" prop="remark" min-width="140" show-overflow-tooltip />
            <el-table-column label="变更内容" min-width="220">
              <template #default="{ row }">
                <span class="log-text">{{ row.afterJson || row.beforeJson || '—' }}</span>
              </template>
            </el-table-column>
          </el-table>
        </template>
        <el-empty v-else description="未找到申请详情" :image-size="80" />
      </div>
    </el-drawer>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Refresh } from '@element-plus/icons-vue'
import {
  academicAuditChange,
  deptAuditChange,
  fetchChangeApplyDetail,
  fetchChangeApplies,
  fetchGradeOptions,
  withdrawChangeApply,
  type ChangeApplyDetail,
  type ChangeApplyRow,
  type GradeClassRow
} from '@/api/grades'
import { changeStatusMeta, formatDateTimeText, formatScore, levelLabel } from '@/utils/gradeLabels'
import { useAuthStore } from '@/stores/auth'

type AuditStage = 'dept' | 'academic'
type AuditDecision = 'APPROVE' | 'REJECT'

const auth = useAuthStore()

const statusOptions = [
  { value: '', label: '全部' },
  { value: 'PENDING', label: '待系部初审' },
  { value: 'DEPT_APPROVED', label: '待教务复审' },
  { value: 'APPROVED', label: '已通过' },
  { value: 'REJECTED', label: '已驳回' },
  { value: 'WITHDRAWN', label: '已撤回' }
]

const status = ref('')
const classId = ref('')
const classOptions = ref<GradeClassRow[]>([])
const applies = ref<ChangeApplyRow[]>([])
const loading = ref(false)
const page = reactive({ pageNum: 1, pageSize: 10, total: 0 })

const detailVisible = ref(false)
const detailLoading = ref(false)
const detail = ref<ChangeApplyDetail | null>(null)

function isApplicant(row: ChangeApplyRow): boolean {
  const userId = auth.user?.userId
  if (userId === undefined || userId === null) return false
  return Number(userId) === Number(row.applicantId)
}

async function initialize(): Promise<void> {
  try {
    const options = await fetchGradeOptions()
    classOptions.value = options.classes
  } catch {
    classOptions.value = []
  }
  await loadApplies()
}

async function loadApplies(): Promise<void> {
  loading.value = true
  try {
    const result = await fetchChangeApplies({
      status: status.value || undefined,
      classId: classId.value || undefined,
      pageNum: page.pageNum,
      pageSize: page.pageSize
    })
    applies.value = result.records
    page.total = Number(result.total) || 0
  } catch {
    applies.value = []
    page.total = 0
  } finally {
    loading.value = false
  }
}

async function handleStatusChange(): Promise<void> {
  page.pageNum = 1
  await loadApplies()
}

async function handleSearch(): Promise<void> {
  page.pageNum = 1
  await loadApplies()
}

function handleSizeChange(): void {
  page.pageNum = 1
  void loadApplies()
}

async function handleAudit(row: ChangeApplyRow, stage: AuditStage, decision: AuditDecision): Promise<void> {
  const completed = await audit(stage, decision, row.id, row.applyNo || row.id)
  if (completed) await loadApplies()
}

async function audit(
  stage: AuditStage,
  decision: AuditDecision,
  applyId: string,
  displayNo: string
): Promise<boolean> {
  const stageLabel = stage === 'dept' ? '系部初审' : '教务复审'
  const decisionLabel = decision === 'APPROVE' ? '通过' : '驳回'
  try {
    const { value } = await ElMessageBox.prompt(
      decision === 'APPROVE'
        ? '审核意见（选填）'
        : '请填写驳回原因，申请人将收到该说明',
      `${stageLabel}${decisionLabel} · ${displayNo}`,
      {
        confirmButtonText: `确认${decisionLabel}`,
        cancelButtonText: '取消',
        inputType: decision === 'REJECT' ? 'textarea' : 'text',
        inputPlaceholder: decision === 'REJECT' ? '驳回原因不能为空' : '可填写审核意见',
        inputValidator:
          decision === 'REJECT'
            ? (input: string) => (input && input.trim().length > 0 ? true : '请填写驳回原因')
            : undefined
      }
    )
    const payload = { decision, comment: value?.trim() || null }
    if (stage === 'dept') {
      await deptAuditChange(applyId, payload)
    } else {
      await academicAuditChange(applyId, payload)
    }
    if (stage === 'academic' && decision === 'APPROVE') {
      ElMessage.success({ message: '教务复审通过，学生成绩与绩点已更新', duration: 4000 })
    } else if (decision === 'APPROVE') {
      ElMessage.success('系部初审通过，申请进入教务复审')
    } else {
      ElMessage.success('申请已驳回')
    }
    return true
  } catch {
    return false
  }
}

async function openDetail(row: ChangeApplyRow): Promise<void> {
  detailVisible.value = true
  detailLoading.value = true
  detail.value = null
  try {
    detail.value = await fetchChangeApplyDetail(row.id)
  } catch {
    // 错误信息已由 http 层提示。
  } finally {
    detailLoading.value = false
  }
}

async function handleAuditFromDetail(stage: AuditStage, decision: AuditDecision): Promise<void> {
  const current = detail.value
  if (!current) return
  const completed = await audit(stage, decision, current.id, current.applyNo || current.id)
  if (!completed) return
  detailVisible.value = false
  await loadApplies()
}

async function handleWithdraw(row: ChangeApplyRow): Promise<void> {
  try {
    await ElMessageBox.confirm(`确认撤回申请「${row.applyNo || row.id}」吗？`, '撤回申请', {
      type: 'warning',
      confirmButtonText: '确认撤回',
      cancelButtonText: '取消'
    })
  } catch {
    return
  }
  try {
    await withdrawChangeApply(row.id)
    ElMessage.success('申请已撤回')
    detailVisible.value = false
    await loadApplies()
  } catch {
    // 错误信息已由 http 层提示。
  }
}

onMounted(initialize)
</script>

<style scoped>
.panel {
  margin-bottom: 16px;
  border-radius: var(--jwc-radius);
  border: 1px solid var(--jwc-border);
  box-shadow: var(--jwc-shadow);
}

.filters {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  flex-wrap: wrap;
}

.filters-right {
  display: flex;
  align-items: center;
  gap: 10px;
}

.class-filter {
  width: 250px;
}

.status-tabs :deep(.el-radio-button__inner) {
  border-radius: 10px;
  margin-right: 6px;
  border: 1px solid var(--jwc-border);
  box-shadow: none;
}

.data-table {
  width: 100%;
}

.cell-title {
  color: var(--jwc-ink);
  font-weight: 600;
}

.cell-sub {
  color: var(--jwc-muted);
  font-size: 12px;
  margin-top: 3px;
}

.old-score {
  color: var(--jwc-muted);
  text-decoration: line-through;
}

.arrow {
  margin: 0 8px;
  color: var(--jwc-muted);
}

.new-score {
  color: var(--jwc-brand-deep);
  font-weight: 700;
}

.pager {
  display: flex;
  justify-content: flex-end;
  margin-top: 16px;
}

.detail-body {
  min-height: 180px;
}

.drawer-actions {
  display: flex;
  gap: 10px;
  flex-wrap: wrap;
  margin-top: 16px;
}

.drawer-section-title {
  margin: 20px 0 10px;
  color: var(--jwc-ink);
  font-size: 14px;
  font-weight: 600;
}

.log-text {
  word-break: break-all;
  color: var(--jwc-muted);
  font-size: 12px;
}

@media (max-width: 900px) {
  .class-filter {
    width: 100%;
  }
}
</style>