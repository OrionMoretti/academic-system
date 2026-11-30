<template>
  <div class="page-shell">
    <div class="page-heading">
      <div>
        <h2 class="page-title">调停课管理</h2>
        <p class="page-subtitle">审核教师提交的调课、停课申请，通过后自动更新排课安排。</p>
      </div>
    </div>

    <el-card class="panel" shadow="never">
      <el-tabs v-model="status" class="status-tabs" @tab-change="handleStatusChange">
        <el-tab-pane v-for="item in STATUS_TABS" :key="item.value" :label="item.label" :name="item.value" />
      </el-tabs>

      <div class="filters">
        <el-select v-model="termId" placeholder="全部学期" clearable class="filter" @change="search">
          <el-option v-for="item in termOptions" :key="item.id" :label="item.name" :value="item.id" />
        </el-select>
        <el-button type="primary" @click="search">查询</el-button>
        <el-button @click="reset">重置</el-button>
      </div>

      <el-table v-loading="loading" :data="rows" stripe>
        <el-table-column prop="applyNo" label="申请编号" min-width="150" />
        <el-table-column label="教学班" min-width="180">
          <template #default="{ row }">
            <div class="cell-title">{{ row.className || row.classCode || '-' }}</div>
            <div class="cell-sub">{{ row.courseName || '-' }}</div>
          </template>
        </el-table-column>
        <el-table-column label="类型" width="140">
          <template #default="{ row }">
            <el-tag :type="adjustType(row.adjustType).type" effect="light" size="small">
              {{ adjustType(row.adjustType).label }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="applicantName" label="申请人" min-width="110" />
        <el-table-column label="申请时间" min-width="160">
          <template #default="{ row }">{{ formatDateTime(row.applyTime) }}</template>
        </el-table-column>
        <el-table-column label="状态" width="100">
          <template #default="{ row }">
            <el-tag :type="applyStatus(row.status).type" effect="light" size="small">
              {{ applyStatus(row.status).label }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="220" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="openDetail(row)">详情</el-button>
            <el-button v-if="row.status === 'PENDING'" link type="success" @click="approve(row)">通过</el-button>
            <el-button v-if="row.status === 'PENDING'" link type="danger" @click="reject(row)">驳回</el-button>
          </template>
        </el-table-column>
      </el-table>

      <div class="pager">
        <el-pagination
          v-model:current-page="pageNum"
          v-model:page-size="pageSize"
          :total="Number(total)"
          :page-sizes="[10, 20, 50]"
          layout="total, sizes, prev, pager, next"
          background
          @current-change="load"
          @size-change="handleSizeChange"
        />
      </div>
    </el-card>

    <el-drawer v-model="drawerVisible" title="调停课详情" size="680px" destroy-on-close>
      <div v-loading="detailLoading">
        <template v-if="detail">
          <el-descriptions :column="1" border size="small">
            <el-descriptions-item label="申请编号">{{ detail.applyNo || '-' }}</el-descriptions-item>
            <el-descriptions-item label="教学班">
              {{ detail.className || detail.classCode || '-' }} / {{ detail.courseName || '-' }}
            </el-descriptions-item>
            <el-descriptions-item label="申请类型">
              <el-tag :type="adjustType(detail.adjustType).type" effect="light" size="small">
                {{ adjustType(detail.adjustType).label }}
              </el-tag>
            </el-descriptions-item>
            <el-descriptions-item label="申请人">{{ detail.applicantName || '-' }}</el-descriptions-item>
            <el-descriptions-item label="状态">
              <el-tag :type="applyStatus(detail.status).type" effect="light" size="small">
                {{ applyStatus(detail.status).label }}
              </el-tag>
            </el-descriptions-item>
            <el-descriptions-item label="申请时间">{{ formatDateTime(detail.applyTime) }}</el-descriptions-item>
            <el-descriptions-item label="办结时间">{{ formatDateTime(detail.finishTime) }}</el-descriptions-item>
            <el-descriptions-item label="申请理由">{{ detail.reason || '-' }}</el-descriptions-item>
            <el-descriptions-item label="审批意见">{{ detail.comment || '-' }}</el-descriptions-item>
          </el-descriptions>

          <el-row :gutter="16" class="compare-row">
            <el-col :span="12">
              <div class="compare-card">
                <div class="compare-title">原安排</div>
                <template v-if="oldSnapshot">
                  <el-descriptions :column="1" size="small">
                    <el-descriptions-item label="时间片">
                      {{ oldSnapshot.timeSlotCode || oldSnapshot.timeSlotId || '-' }}
                    </el-descriptions-item>
                    <el-descriptions-item label="教室">
                      {{ oldSnapshot.classroomName || oldSnapshot.classroomId || '-' }}
                    </el-descriptions-item>
                    <el-descriptions-item label="周次">
                      {{ weekText(oldSnapshot.weekStart, oldSnapshot.weekEnd, oldSnapshot.weekPattern) }}
                    </el-descriptions-item>
                    <el-descriptions-item label="类型">
                      {{ scheduleType(oldSnapshot.scheduleType).label }}
                    </el-descriptions-item>
                    <el-descriptions-item label="教师">
                      {{ (oldSnapshot.teacherIds || []).join(', ') || '-' }}
                    </el-descriptions-item>
                  </el-descriptions>
                </template>
                <div v-else class="muted">暂无原排课快照</div>
              </div>
            </el-col>
            <el-col :span="12">
              <div class="compare-card new-card">
                <div class="compare-title">新安排</div>
                <el-descriptions :column="1" size="small">
                  <el-descriptions-item v-if="detail.adjustType === 'SUSPEND'" label="调整结果">
                    停课（按周次范围暂停该课程）
                  </el-descriptions-item>
                  <el-descriptions-item
                    v-if="detail.adjustType === 'CHANGE_TIME' || detail.newTimeSlotId"
                    label="新时间片"
                  >
                    {{ detail.newTimeSlotCode || detail.newTimeSlotId || '-' }}
                  </el-descriptions-item>
                  <el-descriptions-item
                    v-if="detail.adjustType === 'CHANGE_ROOM' || detail.newClassroomId"
                    label="新教室"
                  >
                    {{ detail.newClassroomName || detail.newClassroomId || '-' }}
                  </el-descriptions-item>
                  <el-descriptions-item
                    v-if="detail.newWeekStart || detail.newWeekEnd"
                    label="新周次"
                  >
                    {{ weekText(detail.newWeekStart, detail.newWeekEnd, detail.newWeekPattern) }}
                  </el-descriptions-item>
                  <el-descriptions-item
                    v-if="detail.adjustType === 'CHANGE_TEACHER' || detail.newTeacherId"
                    label="新教师"
                  >
                    {{ detail.newTeacherName || detail.newTeacherId || '-' }}
                  </el-descriptions-item>
                </el-descriptions>
              </div>
            </el-col>
          </el-row>

          <div v-if="detail.status === 'PENDING'" class="drawer-actions">
            <el-button type="success" @click="approve(detail)">审核通过</el-button>
            <el-button type="danger" plain @click="reject(detail)">驳回</el-button>
          </div>
        </template>
        <el-empty v-else-if="!detailLoading" description="暂未获取到申请详情" :image-size="80" />
      </div>
    </el-drawer>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { fetchOptions, type BaseOption } from '@/api/base'
import {
  approveAdjustApply,
  fetchAdjustApplyDetail,
  fetchAdjustApplies,
  rejectAdjustApply,
  type AdjustApplyRow,
  type AdjustOldSnapshot
} from '@/api/teaching'
import {
  adjustType,
  applyStatus,
  formatDateTime,
  safeParseJson,
  scheduleType,
  weekText
} from '@/utils/teachingLabels'

const STATUS_TABS = [
  { value: '', label: '全部' },
  { value: 'PENDING', label: '待审批' },
  { value: 'APPROVED', label: '已通过' },
  { value: 'REJECTED', label: '已驳回' },
  { value: 'WITHDRAWN', label: '已撤回' }
]

const termOptions = ref<BaseOption[]>([])
const status = ref('')
const termId = ref('')
const pageNum = ref(1)
const pageSize = ref(10)
const total = ref('0')
const loading = ref(false)
const rows = ref<AdjustApplyRow[]>([])

const drawerVisible = ref(false)
const detailLoading = ref(false)
const detail = ref<AdjustApplyRow | null>(null)

const oldSnapshot = computed<AdjustOldSnapshot | null>(() =>
  detail.value ? safeParseJson<AdjustOldSnapshot>(detail.value.oldSnapshot) : null
)

async function load(): Promise<void> {
  loading.value = true
  try {
    const page = await fetchAdjustApplies({
      pageNum: pageNum.value,
      pageSize: pageSize.value,
      termId: termId.value || undefined,
      status: status.value || undefined
    })
    rows.value = page.records
    total.value = page.total
  } finally {
    loading.value = false
  }
}

function search(): void {
  pageNum.value = 1
  void load()
}

function reset(): void {
  termId.value = ''
  pageNum.value = 1
  void load()
}

function handleSizeChange(): void {
  pageNum.value = 1
  void load()
}

function handleStatusChange(): void {
  pageNum.value = 1
  void load()
}

async function openDetail(row: AdjustApplyRow): Promise<void> {
  drawerVisible.value = true
  detail.value = row
  detailLoading.value = true
  try {
    detail.value = await fetchAdjustApplyDetail(row.id)
  } catch {
    detail.value = row
  } finally {
    detailLoading.value = false
  }
}

async function approve(row: AdjustApplyRow): Promise<void> {
  const comment = await ElMessageBox.prompt('请输入审批意见（可留空）', '审核通过', {
    confirmButtonText: '通过',
    cancelButtonText: '取消',
    inputType: 'textarea',
    inputPlaceholder: '例如：同意调课，请及时通知学生'
  })
    .then((result) => result.value ?? '')
    .catch(() => null)
  if (comment === null) return
  await approveAdjustApply(row.id, comment.trim() || undefined)
  ElMessage.success('已审核通过')
  drawerVisible.value = false
  await load()
}

async function reject(row: AdjustApplyRow): Promise<void> {
  const reason = await ElMessageBox.prompt('请输入驳回理由', '审核驳回', {
    confirmButtonText: '驳回',
    cancelButtonText: '取消',
    inputType: 'textarea',
    inputValidator: (value: string) => (value && value.trim() ? true : '驳回理由不能为空')
  })
    .then((result) => (result.value ?? '').trim())
    .catch(() => null)
  if (reason === null) return
  await rejectAdjustApply(row.id, reason)
  ElMessage.success('已驳回申请')
  drawerVisible.value = false
  await load()
}

onMounted(async () => {
  termOptions.value = await fetchOptions('term').catch((): BaseOption[] => [])
  await load().catch(() => undefined)
})
</script>

<style scoped>
.panel {
  margin-top: 18px;
  border: 1px solid var(--jwc-border);
  border-radius: var(--jwc-radius);
}

.status-tabs {
  margin-top: -8px;
}

.filters {
  display: flex;
  gap: 10px;
  flex-wrap: wrap;
  margin-bottom: 14px;
}

.filter {
  width: 180px;
}

.cell-title {
  font-weight: 600;
  color: var(--jwc-ink);
}

.cell-sub {
  margin-top: 2px;
  font-size: 12px;
  color: var(--jwc-muted);
}

.pager {
  display: flex;
  justify-content: flex-end;
  margin-top: 14px;
}

.compare-row {
  margin-top: 16px;
}

.compare-card {
  border: 1px solid var(--jwc-border);
  border-radius: 12px;
  padding: 12px 14px;
  min-height: 180px;
  background: #fbfcff;
}

.new-card {
  background: #f5f9ff;
}

.compare-title {
  margin-bottom: 10px;
  font-size: 13px;
  font-weight: 600;
  color: var(--jwc-ink);
}

.drawer-actions {
  margin-top: 20px;
  display: flex;
  gap: 10px;
  justify-content: flex-end;
}
</style>