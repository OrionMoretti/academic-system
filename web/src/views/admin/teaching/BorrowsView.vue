<template>
  <div class="page-shell">
    <div class="page-heading">
      <div>
        <h2 class="page-title">教室借用管理</h2>
        <p class="page-subtitle">审核教室借用申请，查询教室占用情况与可借用教室。</p>
      </div>
    </div>

    <el-card class="panel" shadow="never">
      <el-tabs v-model="activeTab">
        <el-tab-pane label="借用申请" name="applies">
          <div class="filters">
            <el-select v-model="status" placeholder="全部状态" clearable class="filter" @change="searchApplies">
              <el-option v-for="item in STATUS_OPTIONS" :key="item.value" :label="item.label" :value="item.value" />
            </el-select>
            <el-select v-model="classroomId" placeholder="全部教室" clearable filterable class="filter" @change="searchApplies">
              <el-option v-for="item in classroomOptions" :key="item.id" :label="item.name" :value="item.id" />
            </el-select>
            <el-button type="primary" @click="searchApplies">查询</el-button>
            <el-button @click="resetApplies">重置</el-button>
          </div>

          <el-table v-loading="loading" :data="rows" stripe>
            <el-table-column prop="applyNo" label="申请编号" min-width="150" />
            <el-table-column prop="applicantName" label="申请人" min-width="110" />
            <el-table-column prop="purpose" label="借用用途" min-width="180" show-overflow-tooltip />
            <el-table-column label="借用教室" min-width="180">
              <template #default="{ row }">
                {{ borrowClassroomNames(row) }}
              </template>
            </el-table-column>
            <el-table-column label="时间段" min-width="220">
              <template #default="{ row }">
                <div v-for="item in row.items" :key="item.id || item.borrowDate + item.startSection" class="time-line">
                  {{ item.borrowDate }} 第{{ item.startSection }}-{{ item.endSection }} 节
                  <span class="muted">{{ item.startTime || '' }}{{ item.endTime ? `-${item.endTime}` : '' }}</span>
                </div>
                <span v-if="!row.items || row.items.length === 0" class="muted">-</span>
              </template>
            </el-table-column>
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
            <el-table-column label="操作" width="200" fixed="right">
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
              @current-change="loadApplies"
              @size-change="handleSizeChange"
            />
          </div>
        </el-tab-pane>

        <el-tab-pane label="教室使用查询" name="usage">
          <div class="filters">
            <el-date-picker
              v-model="usageRange"
              type="daterange"
              value-format="YYYY-MM-DD"
              range-separator="至"
              start-placeholder="开始日期"
              end-placeholder="结束日期"
              class="date-range"
            />
            <el-select v-model="usageClassroomId" placeholder="全部教室" clearable filterable class="filter">
              <el-option v-for="item in classroomOptions" :key="item.id" :label="item.name" :value="item.id" />
            </el-select>
            <el-button type="primary" :loading="usageLoading" @click="loadUsage">查询占用</el-button>
          </div>

          <el-table v-loading="usageLoading" :data="usageRows" stripe>
            <el-table-column label="日期" width="120">
              <template #default="{ row }">{{ row.usageDate }}</template>
            </el-table-column>
            <el-table-column prop="classroomName" label="教室" min-width="140" />
            <el-table-column label="节次" width="100">
              <template #default="{ row }">第{{ row.startSection }}-{{ row.endSection }} 节</template>
            </el-table-column>
            <el-table-column prop="startTime" label="开始时间" width="100" />
            <el-table-column prop="endTime" label="结束时间" width="100" />
            <el-table-column label="占用类型" width="120">
              <template #default="{ row }">
                <el-tag :type="occupyType(row.occupyType).type" effect="light" size="small">
                  {{ occupyType(row.occupyType).label }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column prop="title" label="占用内容" min-width="180" show-overflow-tooltip />
            <el-table-column prop="applicantName" label="申请人/教师" min-width="120" />
            <el-table-column prop="refNo" label="关联单号" min-width="150" />
          </el-table>
          <el-empty
            v-if="!usageLoading && usageRows.length === 0"
            description="请选择日期范围查询教室占用，或当前范围内无占用记录"
            :image-size="80"
          />

          <el-divider content-position="left">可借用教室查询</el-divider>
          <div class="filters">
            <el-date-picker
              v-model="availableDate"
              type="date"
              value-format="YYYY-MM-DD"
              placeholder="借用日期"
              class="filter"
            />
            <el-select v-model="availableStart" placeholder="开始节次" class="section-select">
              <el-option v-for="section in SECTION_OPTIONS" :key="section" :label="`第${section}节`" :value="section" />
            </el-select>
            <el-select v-model="availableEnd" placeholder="结束节次" class="section-select">
              <el-option v-for="section in SECTION_OPTIONS" :key="section" :label="`第${section}节`" :value="section" />
            </el-select>
            <el-button type="primary" :loading="availableLoading" @click="loadAvailable">查询可用教室</el-button>
          </div>

          <el-table v-loading="availableLoading" :data="availableRooms" stripe>
            <el-table-column prop="name" label="教室" min-width="160" />
            <el-table-column prop="roomNo" label="房间号" width="120" />
            <el-table-column prop="buildingName" label="楼栋" min-width="140" />
            <el-table-column prop="roomType" label="类型" width="110" />
            <el-table-column prop="capacity" label="容量" width="90" />
            <el-table-column prop="examCapacity" label="考试容量" width="100" />
          </el-table>
          <el-empty
            v-if="!availableLoading && availableRooms.length === 0"
            description="请输入日期与节次后查询可用教室"
            :image-size="80"
          />
        </el-tab-pane>
      </el-tabs>
    </el-card>

    <el-drawer v-model="drawerVisible" title="借用详情" size="620px" destroy-on-close>
      <div v-loading="detailLoading">
        <template v-if="detail">
          <el-descriptions :column="1" border size="small">
            <el-descriptions-item label="申请编号">{{ detail.applyNo || '-' }}</el-descriptions-item>
            <el-descriptions-item label="申请人">{{ detail.applicantName || '-' }}</el-descriptions-item>
            <el-descriptions-item label="所属单位">{{ detail.deptName || '-' }}</el-descriptions-item>
            <el-descriptions-item label="借用用途">{{ detail.purpose || '-' }}</el-descriptions-item>
            <el-descriptions-item label="预计人数">{{ detail.expectedPeople || '-' }}</el-descriptions-item>
            <el-descriptions-item label="联系电话">{{ detail.contactPhone || '-' }}</el-descriptions-item>
            <el-descriptions-item label="状态">
              <el-tag :type="applyStatus(detail.status).type" effect="light" size="small">
                {{ applyStatus(detail.status).label }}
              </el-tag>
            </el-descriptions-item>
            <el-descriptions-item label="申请时间">{{ formatDateTime(detail.applyTime) }}</el-descriptions-item>
            <el-descriptions-item label="办结时间">{{ formatDateTime(detail.finishTime) }}</el-descriptions-item>
            <el-descriptions-item label="备注">{{ detail.remark || '-' }}</el-descriptions-item>
          </el-descriptions>

          <div class="section-title">借用时间段</div>
          <el-table :data="detail.items" size="small" stripe>
            <el-table-column prop="classroomName" label="教室" min-width="130" />
            <el-table-column prop="borrowDate" label="日期" width="120" />
            <el-table-column label="节次" width="110">
              <template #default="{ row }">第{{ row.startSection }}-{{ row.endSection }} 节</template>
            </el-table-column>
            <el-table-column label="时间" min-width="130">
              <template #default="{ row }">
                {{ row.startTime || '-' }}{{ row.endTime ? ` ~ ${row.endTime}` : '' }}
              </template>
            </el-table-column>
            <el-table-column prop="remark" label="备注" min-width="100" />
          </el-table>
          <el-empty v-if="!detail.items || detail.items.length === 0" description="无借用时间段" :image-size="60" />

          <div v-if="detail.status === 'PENDING'" class="drawer-actions">
            <el-button type="success" @click="approve(detail)">审核通过</el-button>
            <el-button type="danger" plain @click="reject(detail)">驳回</el-button>
          </div>
        </template>
        <el-empty v-else-if="!detailLoading" description="暂未获取到借用详情" :image-size="80" />
      </div>
    </el-drawer>
  </div>
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { fetchOptions, type BaseOption } from '@/api/base'
import {
  approveBorrow,
  fetchAvailableClassrooms,
  fetchBorrowDetail,
  fetchBorrows,
  fetchClassroomUsage,
  rejectBorrow,
  type BorrowItemRow,
  type BorrowRow,
  type ClassroomUsageRow,
  type ClassroomOption
} from '@/api/teaching'
import { applyStatus, formatDateTime, occupyType } from '@/utils/teachingLabels'

const STATUS_OPTIONS = [
  { value: 'PENDING', label: '待审批' },
  { value: 'APPROVED', label: '已通过' },
  { value: 'REJECTED', label: '已驳回' },
  { value: 'WITHDRAWN', label: '已撤回' }
]

const SECTION_OPTIONS = Array.from({ length: 12 }, (_, index) => index + 1)

const activeTab = ref('applies')
const classroomOptions = ref<BaseOption[]>([])

const status = ref('')
const classroomId = ref('')
const pageNum = ref(1)
const pageSize = ref(10)
const total = ref('0')
const loading = ref(false)
const rows = ref<BorrowRow[]>([])

const drawerVisible = ref(false)
const detailLoading = ref(false)
const detail = ref<BorrowRow | null>(null)

const usageRange = ref<string[]>([])
const usageClassroomId = ref('')
const usageLoading = ref(false)
const usageRows = ref<ClassroomUsageRow[]>([])

const availableDate = ref('')
const availableStart = ref<number>(1)
const availableEnd = ref<number>(2)
const availableLoading = ref(false)
const availableRooms = ref<ClassroomOption[]>([])

function borrowClassroomNames(row: BorrowRow): string {
  const names = (row.items || []).map((item: BorrowItemRow) => item.classroomName).filter(Boolean)
  return Array.from(new Set(names)).join('、') || '-'
}

async function loadApplies(): Promise<void> {
  loading.value = true
  try {
    const page = await fetchBorrows({
      pageNum: pageNum.value,
      pageSize: pageSize.value,
      status: status.value || undefined,
      classroomId: classroomId.value || undefined
    })
    rows.value = page.records
    total.value = page.total
  } finally {
    loading.value = false
  }
}

function searchApplies(): void {
  pageNum.value = 1
  void loadApplies()
}

function resetApplies(): void {
  status.value = ''
  classroomId.value = ''
  pageNum.value = 1
  void loadApplies()
}

function handleSizeChange(): void {
  pageNum.value = 1
  void loadApplies()
}

async function openDetail(row: BorrowRow): Promise<void> {
  drawerVisible.value = true
  detail.value = row
  detailLoading.value = true
  try {
    detail.value = await fetchBorrowDetail(row.id)
  } catch {
    detail.value = row
  } finally {
    detailLoading.value = false
  }
}

async function approve(row: BorrowRow): Promise<void> {
  const comment = await ElMessageBox.prompt('请输入审批意见（可留空）', '审核通过', {
    confirmButtonText: '通过',
    cancelButtonText: '取消',
    inputType: 'textarea',
    inputPlaceholder: '例如：同意借用，请保持教室整洁'
  })
    .then((result) => result.value ?? '')
    .catch(() => null)
  if (comment === null) return
  await approveBorrow(row.id, comment.trim() || undefined)
  ElMessage.success('已审核通过')
  drawerVisible.value = false
  await loadApplies()
}

async function reject(row: BorrowRow): Promise<void> {
  const reason = await ElMessageBox.prompt('请输入驳回理由', '审核驳回', {
    confirmButtonText: '驳回',
    cancelButtonText: '取消',
    inputType: 'textarea',
    inputValidator: (value: string) => (value && value.trim() ? true : '驳回理由不能为空')
  })
    .then((result) => (result.value ?? '').trim())
    .catch(() => null)
  if (reason === null) return
  await rejectBorrow(row.id, reason)
  ElMessage.success('已驳回申请')
  drawerVisible.value = false
  await loadApplies()
}

async function loadUsage(): Promise<void> {
  usageLoading.value = true
  try {
    usageRows.value = await fetchClassroomUsage({
      classroomId: usageClassroomId.value || undefined,
      startDate: usageRange.value[0] || undefined,
      endDate: usageRange.value[1] || undefined
    })
  } finally {
    usageLoading.value = false
  }
}

async function loadAvailable(): Promise<void> {
  if (!availableDate.value) {
    ElMessage.warning('请先选择借用日期')
    return
  }
  if (availableStart.value > availableEnd.value) {
    ElMessage.warning('开始节次不能大于结束节次')
    return
  }
  availableLoading.value = true
  try {
    availableRooms.value = await fetchAvailableClassrooms({
      borrowDate: availableDate.value,
      startSection: availableStart.value,
      endSection: availableEnd.value
    })
  } finally {
    availableLoading.value = false
  }
}

onMounted(async () => {
  classroomOptions.value = await fetchOptions('classroom').catch((): BaseOption[] => [])
  await loadApplies().catch(() => undefined)
})
</script>

<style scoped>
.panel {
  margin-top: 18px;
  border: 1px solid var(--jwc-border);
  border-radius: var(--jwc-radius);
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

.date-range {
  width: 280px;
}

.section-select {
  width: 130px;
}

.time-line {
  font-size: 12px;
  line-height: 1.6;
}

.pager {
  display: flex;
  justify-content: flex-end;
  margin-top: 14px;
}

.section-title {
  margin: 18px 0 10px;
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