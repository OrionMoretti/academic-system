<template>
  <div class="page-shell">
    <div class="page-heading">
      <div>
        <h2 class="page-title">我的教学申请</h2>
        <p class="page-subtitle">提交调课、停课与教室借用申请，并跟踪审批进度。</p>
      </div>
    </div>

    <el-card class="panel" shadow="never">
      <el-tabs v-model="activeTab">
        <el-tab-pane label="调停课申请" name="adjust">
          <div class="filters">
            <el-select v-model="adjustStatus" placeholder="全部状态" clearable class="filter" @change="searchAdjusts">
              <el-option v-for="item in STATUS_OPTIONS" :key="item.value" :label="item.label" :value="item.value" />
            </el-select>
            <el-button type="primary" @click="searchAdjusts">查询</el-button>
            <el-button @click="openAdjustDialog">新建调课申请</el-button>
          </div>

          <el-table v-loading="adjustLoading" :data="adjustRows" stripe>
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
            <el-table-column prop="reason" label="理由" min-width="180" show-overflow-tooltip />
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
            <el-table-column label="操作" width="150" fixed="right">
              <template #default="{ row }">
                <el-button link type="primary" @click="openAdjustDetail(row)">详情</el-button>
                <el-button v-if="row.status === 'PENDING'" link type="danger" @click="withdrawAdjust(row)">
                  撤回
                </el-button>
              </template>
            </el-table-column>
          </el-table>

          <div class="pager">
            <el-pagination
              v-model:current-page="adjustPage"
              v-model:page-size="adjustPageSize"
              :total="Number(adjustTotal)"
              :page-sizes="[10, 20, 50]"
              layout="total, sizes, prev, pager, next"
              background
              @current-change="loadAdjusts"
              @size-change="handleAdjustSizeChange"
            />
          </div>
        </el-tab-pane>

        <el-tab-pane label="教室借用申请" name="borrow">
          <div class="filters">
            <el-select v-model="borrowStatus" placeholder="全部状态" clearable class="filter" @change="searchBorrows">
              <el-option v-for="item in STATUS_OPTIONS" :key="item.value" :label="item.label" :value="item.value" />
            </el-select>
            <el-button type="primary" @click="searchBorrows">查询</el-button>
            <el-button @click="openBorrowDialog">新建借用申请</el-button>
          </div>

          <el-table v-loading="borrowLoading" :data="borrowRows" stripe>
            <el-table-column prop="applyNo" label="申请编号" min-width="150" />
            <el-table-column prop="purpose" label="借用用途" min-width="180" show-overflow-tooltip />
            <el-table-column label="借用教室" min-width="160">
              <template #default="{ row }">{{ borrowClassroomNames(row) }}</template>
            </el-table-column>
            <el-table-column label="时间段" min-width="220">
              <template #default="{ row }">
                <div v-for="item in row.items" :key="item.id || item.borrowDate" class="time-line">
                  {{ item.borrowDate }} 第{{ item.startSection }}-{{ item.endSection }} 节
                </div>
                <span v-if="!row.items || row.items.length === 0" class="muted">-</span>
              </template>
            </el-table-column>
            <el-table-column label="状态" width="100">
              <template #default="{ row }">
                <el-tag :type="applyStatus(row.status).type" effect="light" size="small">
                  {{ applyStatus(row.status).label }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column label="操作" width="150" fixed="right">
              <template #default="{ row }">
                <el-button link type="primary" @click="openBorrowDetail(row)">详情</el-button>
                <el-button v-if="row.status === 'PENDING'" link type="danger" @click="withdrawBorrowApply(row)">
                  撤回
                </el-button>
              </template>
            </el-table-column>
          </el-table>

          <div class="pager">
            <el-pagination
              v-model:current-page="borrowPage"
              v-model:page-size="borrowPageSize"
              :total="Number(borrowTotal)"
              :page-sizes="[10, 20, 50]"
              layout="total, sizes, prev, pager, next"
              background
              @current-change="loadBorrows"
              @size-change="handleBorrowSizeChange"
            />
          </div>
        </el-tab-pane>
      </el-tabs>
    </el-card>

    <el-dialog v-model="adjustDialogVisible" title="新建调课申请" width="620px" destroy-on-close>
      <el-form label-width="110px">
        <el-form-item label="排课记录" required>
          <el-select v-model="adjustForm.scheduleId" placeholder="选择要调整的排课" filterable class="full">
            <el-option
              v-for="item in adjustOptions.schedules"
              :key="item.id"
              :label="scheduleOptionLabel(item)"
              :value="item.id"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="申请类型" required>
          <el-select v-model="adjustForm.adjustType" class="full" @change="handleAdjustTypeChange">
            <el-option v-for="item in ADJUST_TYPE_OPTIONS" :key="item.value" :label="item.label" :value="item.value" />
          </el-select>
        </el-form-item>
        <el-form-item v-if="adjustForm.adjustType === 'CHANGE_TIME'" label="新时间片" required>
          <el-select v-model="adjustForm.newTimeSlotId" placeholder="选择新时间片" filterable class="full">
            <el-option
              v-for="item in adjustOptions.timeSlots"
              :key="item.id"
              :label="slotLabel(item)"
              :value="item.id"
            />
          </el-select>
        </el-form-item>
        <el-form-item v-if="adjustForm.adjustType === 'CHANGE_TIME'" label="调整周次">
          <div class="week-range">
            <el-input-number v-model="adjustForm.newWeekStart" :min="1" :max="30" placeholder="起周" />
            <span class="muted">至</span>
            <el-input-number v-model="adjustForm.newWeekEnd" :min="1" :max="30" placeholder="止周" />
          </div>
        </el-form-item>
        <el-form-item v-if="adjustForm.adjustType === 'CHANGE_ROOM'" label="新教室" required>
          <el-select v-model="adjustForm.newClassroomId" placeholder="选择新教室" filterable class="full">
            <el-option
              v-for="item in adjustOptions.classrooms"
              :key="item.id"
              :label="`${item.name}（容量 ${item.capacity ?? '-'}）`"
              :value="item.id"
            />
          </el-select>
        </el-form-item>
        <el-form-item v-if="adjustForm.adjustType === 'CHANGE_TEACHER'" label="新教师" required>
          <el-select v-model="adjustForm.newTeacherId" placeholder="选择新教师" filterable class="full">
            <el-option v-for="item in adjustOptions.teachers" :key="item.id" :label="item.name" :value="item.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="申请理由" required>
          <el-input v-model="adjustForm.reason" type="textarea" :rows="3" placeholder="请说明调课原因" />
        </el-form-item>
        <el-form-item label="备注">
          <el-input v-model="adjustForm.remark" type="textarea" :rows="2" placeholder="选填" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="adjustDialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="adjustSubmitting" @click="submitAdjust">提交申请</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="borrowDialogVisible" title="新建教室借用申请" width="900px" destroy-on-close>
      <el-form label-width="110px">
        <el-form-item label="借用用途" required>
          <el-input v-model="borrowForm.purpose" placeholder="例如：学生活动、补课、答辩" />
        </el-form-item>
        <el-form-item label="预计人数" required>
          <el-input-number v-model="borrowForm.expectedPeople" :min="1" :max="1000" />
        </el-form-item>
        <el-form-item label="联系电话" required>
          <el-input v-model="borrowForm.contactPhone" placeholder="便于审批人联系" />
        </el-form-item>
        <el-form-item label="备注">
          <el-input v-model="borrowForm.remark" type="textarea" :rows="2" placeholder="选填" />
        </el-form-item>
      </el-form>

      <div class="borrow-items-head">
        <span>借用时间段</span>
        <div class="borrow-items-actions">
          <el-button size="small" :loading="conflictChecking" @click="checkBorrowConflicts">冲突检测</el-button>
          <el-button size="small" type="primary" plain @click="addBorrowItem">添加时间段</el-button>
        </div>
      </div>

      <el-alert
        v-if="borrowConflicts.length > 0"
        type="warning"
        :closable="false"
        show-icon
        :title="`检测到 ${borrowConflicts.length} 处时间冲突`"
        class="conflict-alert"
      >
        <div v-for="(item, index) in borrowConflicts" :key="index" class="conflict-line">
          {{ item.classroomName }} {{ item.borrowDate }} 第{{ item.startSection }}-{{ item.endSection }} 节：{{
            item.message
          }}
        </div>
      </el-alert>

      <el-table :data="borrowForm.items" size="small" stripe>
        <el-table-column label="教室" min-width="180">
          <template #default="{ row }">
            <el-select v-model="row.classroomId" filterable placeholder="选择教室" class="full">
              <el-option
                v-for="item in adjustOptions.classrooms"
                :key="item.id"
                :label="`${item.name}（容量 ${item.capacity ?? '-'}）`"
                :value="item.id"
              />
            </el-select>
          </template>
        </el-table-column>
        <el-table-column label="日期" width="160">
          <template #default="{ row }">
            <el-date-picker v-model="row.borrowDate" type="date" value-format="YYYY-MM-DD" placeholder="选择日期" class="full" />
          </template>
        </el-table-column>
        <el-table-column label="开始节次" width="120">
          <template #default="{ row }">
            <el-input-number v-model="row.startSection" :min="1" :max="12" controls-position="right" class="full" />
          </template>
        </el-table-column>
        <el-table-column label="结束节次" width="120">
          <template #default="{ row }">
            <el-input-number v-model="row.endSection" :min="1" :max="12" controls-position="right" class="full" />
          </template>
        </el-table-column>
        <el-table-column label="备注" min-width="140">
          <template #default="{ row }">
            <el-input v-model="row.remark" placeholder="选填" />
          </template>
        </el-table-column>
        <el-table-column label="操作" width="70">
          <template #default="{ $index }">
            <el-button link type="danger" @click="removeBorrowItem($index)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>

      <template #footer>
        <el-button @click="borrowDialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="borrowSubmitting" @click="submitBorrow">提交申请</el-button>
      </template>
    </el-dialog>

    <el-drawer v-model="detailVisible" :title="detailKind === 'adjust' ? '调停课详情' : '借用详情'" size="620px" destroy-on-close>
      <template v-if="detailKind === 'adjust' && adjustDetail">
        <el-descriptions :column="1" border size="small">
          <el-descriptions-item label="申请编号">{{ adjustDetail.applyNo || '-' }}</el-descriptions-item>
          <el-descriptions-item label="教学班">
            {{ adjustDetail.className || '-' }} / {{ adjustDetail.courseName || '-' }}
          </el-descriptions-item>
          <el-descriptions-item label="申请类型">
            <el-tag :type="adjustType(adjustDetail.adjustType).type" effect="light" size="small">
              {{ adjustType(adjustDetail.adjustType).label }}
            </el-tag>
          </el-descriptions-item>
          <el-descriptions-item label="理由">{{ adjustDetail.reason || '-' }}</el-descriptions-item>
          <el-descriptions-item label="申请时间">{{ formatDateTime(adjustDetail.applyTime) }}</el-descriptions-item>
          <el-descriptions-item label="办结时间">{{ formatDateTime(adjustDetail.finishTime) }}</el-descriptions-item>
          <el-descriptions-item label="状态">
            <el-tag :type="applyStatus(adjustDetail.status).type" effect="light" size="small">
              {{ applyStatus(adjustDetail.status).label }}
            </el-tag>
          </el-descriptions-item>
          <el-descriptions-item label="审批意见">{{ adjustDetail.comment || '-' }}</el-descriptions-item>
        </el-descriptions>

        <div class="section-title">原安排</div>
        <el-descriptions v-if="adjustSnapshot" :column="1" size="small" border>
          <el-descriptions-item label="时间片">
            {{ adjustSnapshot.timeSlotCode || adjustSnapshot.timeSlotId || '-' }}
          </el-descriptions-item>
          <el-descriptions-item label="教室">
            {{ adjustSnapshot.classroomName || adjustSnapshot.classroomId || '-' }}
          </el-descriptions-item>
          <el-descriptions-item label="周次">
            {{ weekText(adjustSnapshot.weekStart, adjustSnapshot.weekEnd, adjustSnapshot.weekPattern) }}
          </el-descriptions-item>
          <el-descriptions-item label="类型">{{ scheduleType(adjustSnapshot.scheduleType).label }}</el-descriptions-item>
        </el-descriptions>
        <div v-else class="muted">暂无原排课快照</div>

        <div class="section-title">新安排</div>
        <el-descriptions :column="1" size="small" border>
          <el-descriptions-item v-if="adjustDetail.adjustType === 'SUSPEND'" label="调整结果">
            停课
          </el-descriptions-item>
          <el-descriptions-item v-if="adjustDetail.newTimeSlotId" label="新时间片">
            {{ adjustDetail.newTimeSlotCode || adjustDetail.newTimeSlotId }}
          </el-descriptions-item>
          <el-descriptions-item v-if="adjustDetail.newClassroomId" label="新教室">
            {{ adjustDetail.newClassroomName || adjustDetail.newClassroomId }}
          </el-descriptions-item>
          <el-descriptions-item v-if="adjustDetail.newWeekStart || adjustDetail.newWeekEnd" label="新周次">
            {{ weekText(adjustDetail.newWeekStart, adjustDetail.newWeekEnd, adjustDetail.newWeekPattern) }}
          </el-descriptions-item>
          <el-descriptions-item v-if="adjustDetail.newTeacherId" label="新教师">
            {{ adjustDetail.newTeacherName || adjustDetail.newTeacherId }}
          </el-descriptions-item>
        </el-descriptions>
      </template>

      <template v-else-if="detailKind === 'borrow' && borrowDetail">
        <el-descriptions :column="1" border size="small">
          <el-descriptions-item label="申请编号">{{ borrowDetail.applyNo || '-' }}</el-descriptions-item>
          <el-descriptions-item label="借用用途">{{ borrowDetail.purpose || '-' }}</el-descriptions-item>
          <el-descriptions-item label="预计人数">{{ borrowDetail.expectedPeople || '-' }}</el-descriptions-item>
          <el-descriptions-item label="联系电话">{{ borrowDetail.contactPhone || '-' }}</el-descriptions-item>
          <el-descriptions-item label="状态">
            <el-tag :type="applyStatus(borrowDetail.status).type" effect="light" size="small">
              {{ applyStatus(borrowDetail.status).label }}
            </el-tag>
          </el-descriptions-item>
          <el-descriptions-item label="申请时间">{{ formatDateTime(borrowDetail.applyTime) }}</el-descriptions-item>
          <el-descriptions-item label="审批意见/办结时间">
            {{ formatDateTime(borrowDetail.finishTime) }} {{ borrowDetail.remark || '' }}
          </el-descriptions-item>
        </el-descriptions>

        <div class="section-title">借用时间段</div>
        <el-table :data="borrowDetail.items" size="small" stripe>
          <el-table-column prop="classroomName" label="教室" min-width="130" />
          <el-table-column prop="borrowDate" label="日期" width="120" />
          <el-table-column label="节次" width="110">
            <template #default="{ row }">第{{ row.startSection }}-{{ row.endSection }} 节</template>
          </el-table-column>
          <el-table-column prop="remark" label="备注" min-width="120" />
        </el-table>
        <el-empty v-if="!borrowDetail.items || borrowDetail.items.length === 0" description="无借用时间段" :image-size="60" />
      </template>
    </el-drawer>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { useRoute } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  createAdjustApply,
  createBorrow,
  detectBorrowConflicts,
  fetchAdjustApplyDetail,
  fetchAdjustApplies,
  fetchAdjustOptions,
  fetchBorrowDetail,
  fetchBorrows,
  withdrawAdjustApply,
  withdrawBorrow,
  type AdjustApplyInput,
  type AdjustApplyRow,
  type AdjustOptions,
  type AdjustOldSnapshot,
  type BorrowConflict,
  type BorrowItemInput,
  type BorrowRow,
  type TeachingTimeSlot
} from '@/api/teaching'
import {
  ADJUST_TYPE_OPTIONS,
  WEEKDAY_LABELS,
  adjustType,
  applyStatus,
  formatDateTime,
  safeParseJson,
  scheduleType,
  weekText
} from '@/utils/teachingLabels'

const STATUS_OPTIONS = [
  { value: 'PENDING', label: '待审批' },
  { value: 'APPROVED', label: '已通过' },
  { value: 'REJECTED', label: '已驳回' },
  { value: 'WITHDRAWN', label: '已撤回' }
]

interface BorrowItemDraft {
  classroomId: string
  borrowDate: string
  startSection: number
  endSection: number
  remark: string
}

const route = useRoute()
const activeTab = ref(route.query.tab === 'borrow' ? 'borrow' : 'adjust')

const adjustStatus = ref('')
const adjustPage = ref(1)
const adjustPageSize = ref(10)
const adjustTotal = ref('0')
const adjustLoading = ref(false)
const adjustRows = ref<AdjustApplyRow[]>([])

const borrowStatus = ref('')
const borrowPage = ref(1)
const borrowPageSize = ref(10)
const borrowTotal = ref('0')
const borrowLoading = ref(false)
const borrowRows = ref<BorrowRow[]>([])

const adjustOptions = ref<AdjustOptions>({ schedules: [], timeSlots: [], classrooms: [], teachers: [] })

const adjustDialogVisible = ref(false)
const adjustSubmitting = ref(false)
const adjustForm = reactive<AdjustApplyInput>({
  scheduleId: '',
  adjustType: 'CHANGE_TIME',
  reason: ''
})

const borrowDialogVisible = ref(false)
const borrowSubmitting = ref(false)
const conflictChecking = ref(false)
const borrowConflicts = ref<BorrowConflict[]>([])
const borrowForm = reactive<{
  purpose: string
  expectedPeople: number
  contactPhone: string
  remark: string
  items: BorrowItemDraft[]
}>({
  purpose: '',
  expectedPeople: 30,
  contactPhone: '',
  remark: '',
  items: []
})

const detailVisible = ref(false)
const detailKind = ref<'adjust' | 'borrow'>('adjust')
const adjustDetail = ref<AdjustApplyRow | null>(null)
const borrowDetail = ref<BorrowRow | null>(null)

function scheduleOptionLabel(item: AdjustOptions['schedules'][number]): string {
  return `${item.className || '-'} / ${item.courseName || '-'}${item.weekText ? `（${item.weekText}）` : ''}`
}

function slotLabel(slot: TeachingTimeSlot): string {
  const day = WEEKDAY_LABELS[(slot.dayOfWeek || 1) - 1] ?? ''
  return `${day} 第${slot.sectionStart ?? '-'}-${slot.sectionEnd ?? '-'}节 ${slot.startTime || ''}${
    slot.endTime ? `-${slot.endTime}` : ''
  }`
}

function borrowClassroomNames(row: BorrowRow): string {
  const names = (row.items || []).map((item) => item.classroomName).filter(Boolean)
  return Array.from(new Set(names)).join('、') || '-'
}

async function loadAdjusts(): Promise<void> {
  adjustLoading.value = true
  try {
    const page = await fetchAdjustApplies({
      pageNum: adjustPage.value,
      pageSize: adjustPageSize.value,
      status: adjustStatus.value || undefined
    })
    adjustRows.value = page.records
    adjustTotal.value = page.total
  } finally {
    adjustLoading.value = false
  }
}

function searchAdjusts(): void {
  adjustPage.value = 1
  void loadAdjusts()
}

function handleAdjustSizeChange(): void {
  adjustPage.value = 1
  void loadAdjusts()
}

async function loadBorrows(): Promise<void> {
  borrowLoading.value = true
  try {
    const page = await fetchBorrows({
      pageNum: borrowPage.value,
      pageSize: borrowPageSize.value,
      status: borrowStatus.value || undefined
    })
    borrowRows.value = page.records
    borrowTotal.value = page.total
  } finally {
    borrowLoading.value = false
  }
}

function searchBorrows(): void {
  borrowPage.value = 1
  void loadBorrows()
}

function handleBorrowSizeChange(): void {
  borrowPage.value = 1
  void loadBorrows()
}

async function ensureOptions(): Promise<void> {
  if (adjustOptions.value.schedules.length > 0 || adjustOptions.value.classrooms.length > 0) return
  adjustOptions.value = await fetchAdjustOptions()
}

async function openAdjustDialog(): Promise<void> {
  try {
    await ensureOptions()
  } catch {
    ElMessage.error('调课选项加载失败，请稍后重试')
    return
  }
  adjustForm.scheduleId = ''
  adjustForm.adjustType = 'CHANGE_TIME'
  adjustForm.reason = ''
  adjustForm.newTimeSlotId = undefined
  adjustForm.newClassroomId = undefined
  adjustForm.newTeacherId = undefined
  adjustForm.newWeekStart = undefined
  adjustForm.newWeekEnd = undefined
  adjustForm.remark = ''
  adjustDialogVisible.value = true
}

function handleAdjustTypeChange(): void {
  adjustForm.newTimeSlotId = undefined
  adjustForm.newClassroomId = undefined
  adjustForm.newTeacherId = undefined
  adjustForm.newWeekStart = undefined
  adjustForm.newWeekEnd = undefined
}

async function submitAdjust(): Promise<void> {
  if (!adjustForm.scheduleId) {
    ElMessage.warning('请选择要调整的排课记录')
    return
  }
  if (!adjustForm.reason.trim()) {
    ElMessage.warning('请填写申请理由')
    return
  }
  if (adjustForm.adjustType === 'CHANGE_TIME' && !adjustForm.newTimeSlotId) {
    ElMessage.warning('请选择新的时间片')
    return
  }
  if (adjustForm.adjustType === 'CHANGE_ROOM' && !adjustForm.newClassroomId) {
    ElMessage.warning('请选择新的教室')
    return
  }
  if (adjustForm.adjustType === 'CHANGE_TEACHER' && !adjustForm.newTeacherId) {
    ElMessage.warning('请选择新的教师')
    return
  }
  adjustSubmitting.value = true
  try {
    await createAdjustApply({ ...adjustForm })
    ElMessage.success('调课申请已提交')
    adjustDialogVisible.value = false
    await loadAdjusts()
  } finally {
    adjustSubmitting.value = false
  }
}

async function openBorrowDialog(): Promise<void> {
  try {
    await ensureOptions()
  } catch {
    ElMessage.error('教室选项加载失败，请稍后重试')
    return
  }
  borrowForm.purpose = ''
  borrowForm.expectedPeople = 30
  borrowForm.contactPhone = ''
  borrowForm.remark = ''
  borrowForm.items = []
  borrowConflicts.value = []
  addBorrowItem()
  borrowDialogVisible.value = true
}

function addBorrowItem(): void {
  borrowForm.items.push({ classroomId: '', borrowDate: '', startSection: 1, endSection: 2, remark: '' })
}

function removeBorrowItem(index: number): void {
  borrowForm.items.splice(index, 1)
}

async function checkBorrowConflicts(): Promise<void> {
  const items = validBorrowItems()
  if (items.length === 0) {
    ElMessage.warning('请先填写完整的借用时间段')
    return
  }
  conflictChecking.value = true
  try {
    borrowConflicts.value = await detectBorrowConflicts(items)
    if (borrowConflicts.value.length === 0) ElMessage.success('未检测到冲突')
  } finally {
    conflictChecking.value = false
  }
}

function validBorrowItems(): BorrowItemInput[] {
  return borrowForm.items
    .filter((item) => item.classroomId && item.borrowDate && item.startSection && item.endSection)
    .map((item) => ({
      classroomId: item.classroomId,
      borrowDate: item.borrowDate,
      startSection: item.startSection,
      endSection: item.endSection,
      remark: item.remark || undefined
    }))
}

async function submitBorrow(): Promise<void> {
  if (!borrowForm.purpose.trim()) {
    ElMessage.warning('请填写借用用途')
    return
  }
  if (!borrowForm.contactPhone.trim()) {
    ElMessage.warning('请填写联系电话')
    return
  }
  const items = validBorrowItems()
  if (items.length === 0) {
    ElMessage.warning('请至少填写一条完整的借用时间段')
    return
  }
  if (borrowForm.items.some((item) => item.startSection > item.endSection)) {
    ElMessage.warning('开始节次不能大于结束节次')
    return
  }
  if (borrowConflicts.value.length > 0) {
    const agreed = await ElMessageBox.confirm('检测到时间冲突，仍要提交申请吗？（可能被驳回）', '提交确认', {
      type: 'warning'
    })
      .then(() => true)
      .catch(() => false)
    if (!agreed) return
  }
  borrowSubmitting.value = true
  try {
    await createBorrow({
      purpose: borrowForm.purpose,
      expectedPeople: borrowForm.expectedPeople,
      contactPhone: borrowForm.contactPhone,
      remark: borrowForm.remark || undefined,
      items
    })
    ElMessage.success('教室借用申请已提交')
    borrowDialogVisible.value = false
    await loadBorrows()
  } finally {
    borrowSubmitting.value = false
  }
}

async function openAdjustDetail(row: AdjustApplyRow): Promise<void> {
  detailKind.value = 'adjust'
  adjustDetail.value = row
  detailVisible.value = true
  try {
    adjustDetail.value = await fetchAdjustApplyDetail(row.id)
  } catch {
    adjustDetail.value = row
  }
}

async function openBorrowDetail(row: BorrowRow): Promise<void> {
  detailKind.value = 'borrow'
  borrowDetail.value = row
  detailVisible.value = true
  try {
    borrowDetail.value = await fetchBorrowDetail(row.id)
  } catch {
    borrowDetail.value = row
  }
}

async function withdrawAdjust(row: AdjustApplyRow): Promise<void> {
  const agreed = await ElMessageBox.confirm('确认撤回该调课申请？', '撤回申请', { type: 'warning' })
    .then(() => true)
    .catch(() => false)
  if (!agreed) return
  await withdrawAdjustApply(row.id)
  ElMessage.success('已撤回申请')
  await loadAdjusts()
}

async function withdrawBorrowApply(row: BorrowRow): Promise<void> {
  const agreed = await ElMessageBox.confirm('确认撤回该借用申请？', '撤回申请', { type: 'warning' })
    .then(() => true)
    .catch(() => false)
  if (!agreed) return
  await withdrawBorrow(row.id)
  ElMessage.success('已撤回申请')
  await loadBorrows()
}

const adjustSnapshot = computed<AdjustOldSnapshot | null>(() =>
  adjustDetail.value ? safeParseJson<AdjustOldSnapshot>(adjustDetail.value.oldSnapshot) : null
)

onMounted(async () => {
  await Promise.all([loadAdjusts().catch(() => undefined), loadBorrows().catch(() => undefined)])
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

.full {
  width: 100%;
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

.time-line {
  font-size: 12px;
  line-height: 1.6;
}

.week-range {
  display: flex;
  align-items: center;
  gap: 8px;
}

.borrow-items-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin: 6px 0 10px;
  font-size: 13px;
  font-weight: 600;
  color: var(--jwc-ink);
}

.borrow-items-actions {
  display: flex;
  gap: 8px;
}

.conflict-alert {
  margin-bottom: 12px;
}

.conflict-line {
  font-size: 12px;
  line-height: 1.7;
}

.section-title {
  margin: 18px 0 10px;
  font-size: 13px;
  font-weight: 600;
  color: var(--jwc-ink);
}
</style>