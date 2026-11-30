<template>
  <div class="page-shell">
    <div class="page-heading">
      <div>
        <h2 class="page-title">学期与校历</h2>
        <p class="page-subtitle">维护学年学期、当前学期标记，并按学期自动生成教学日历。</p>
      </div>
      <el-tag v-if="currentTerm" type="success" effect="light">
        当前学期：{{ currentTerm.termCode }}
      </el-tag>
    </div>

    <el-card shadow="never" class="panel">
      <CrudTable
        ref="termTable"
        resource="terms"
        :columns="termColumns"
        :fields="termFields"
        :create-defaults="{ status: 1, isCurrent: 0, termNo: 1, teachingWeeks: 18 }"
      >
        <template #row-actions="{ row }">
          <el-button link type="warning" @click="setCurrent(row)">设为当前</el-button>
          <el-button link type="primary" @click="generate(row)">生成校历</el-button>
        </template>
      </CrudTable>
    </el-card>

    <el-card v-if="calendarTermId" shadow="never" class="panel calendar-panel">
      <div class="calendar-head">
        <div>
          <h3>校历明细</h3>
          <p class="page-subtitle">共 {{ calendarTotal }} 天，可在此核对教学周与节假日。</p>
        </div>
        <el-button @click="loadCalendar">刷新</el-button>
      </div>
      <el-table v-loading="calendarLoading" :data="calendarRows" max-height="460">
        <el-table-column prop="calendarDate" label="日期" width="150" />
        <el-table-column prop="weekNo" label="教学周" width="100" />
        <el-table-column prop="weekday" label="星期" width="90" />
        <el-table-column label="日期类型" width="130">
          <template #default="{ row }">
            <el-tag :type="dayTypeType(row.dayType)" effect="light">{{ dayTypeLabel(row.dayType) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="remark" label="备注" />
      </el-table>
      <div class="pager">
        <el-pagination
          v-model:current-page="calendarPage"
          :page-size="20"
          :total="calendarTotal"
          layout="total, prev, pager, next"
          background
          @current-change="loadCalendar"
        />
      </div>
    </el-card>
  </div>
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import {
  fetchBasePage,
  fetchCurrentTerm,
  generateCalendar,
  markCurrentTerm,
  type BaseRecord,
  type CurrentTerm
} from '@/api/base'
import CrudTable, { type AdminColumn, type AdminField } from '@/components/admin/CrudTable.vue'

const currentTerm = ref<CurrentTerm | null>(null)
const termTable = ref<InstanceType<typeof CrudTable>>()
const calendarTermId = ref('')
const calendarRows = ref<BaseRecord[]>([])
const calendarTotal = ref(0)
const calendarPage = ref(1)
const calendarLoading = ref(false)

const termColumns: AdminColumn[] = [
  { prop: 'termCode', label: '学期编码', width: 160 },
  { prop: 'academicYear', label: '学年', width: 130 },
  { prop: 'termNo', label: '学期', width: 80 },
  { prop: 'startDate', label: '开始日期', width: 130 },
  { prop: 'endDate', label: '结束日期', width: 130 },
  { prop: 'teachingWeeks', label: '教学周', width: 90 },
  {
    prop: 'isCurrent',
    label: '当前学期',
    width: 110,
    format: (row) => (Number(row.isCurrent) === 1 ? '是' : '否')
  },
  { prop: 'status', label: '状态', width: 90, type: 'status' }
]

const termFields: AdminField[] = [
  { prop: 'termCode', label: '学期编码', required: true, placeholder: '如 2025-2026-1' },
  { prop: 'academicYear', label: '学年', required: true, placeholder: '如 2025-2026' },
  { prop: 'termNo', label: '学期序号', type: 'number', required: true, min: 1, max: 3 },
  { prop: 'startDate', label: '开始日期', required: true, placeholder: 'YYYY-MM-DD' },
  { prop: 'endDate', label: '结束日期', required: true, placeholder: 'YYYY-MM-DD' },
  { prop: 'teachingWeeks', label: '教学周数', type: 'number', min: 1, max: 30 },
  { prop: 'isCurrent', label: '当前学期', type: 'switch' },
  { prop: 'status', label: '状态', type: 'switch' }
]

const dayTypeMap: Record<string, { label: string; type: 'success' | 'info' | 'warning' | 'danger' }> = {
  NORMAL: { label: '教学日', type: 'success' },
  WEEKEND: { label: '周末', type: 'info' },
  HOLIDAY: { label: '节假日', type: 'danger' },
  ADJUSTED: { label: '调休', type: 'warning' }
}

function dayTypeLabel(type: unknown) {
  return dayTypeMap[String(type)]?.label || String(type || '-')
}

function dayTypeType(type: unknown): 'success' | 'info' | 'warning' | 'danger' {
  return dayTypeMap[String(type)]?.type || 'info'
}

async function loadCurrent() {
  try {
    currentTerm.value = await fetchCurrentTerm()
  } catch {
    currentTerm.value = null
  }
}

async function setCurrent(row: Record<string, unknown>) {
  await markCurrentTerm(String(row.id))
  ElMessage.success('已切换当前学期')
  await loadCurrent()
  termTable.value?.reload()
}

async function generate(row: Record<string, unknown>) {
  calendarTermId.value = String(row.id)
  calendarPage.value = 1
  await generateCalendar(calendarTermId.value)
  ElMessage.success('校历生成成功')
  await loadCalendar()
}

async function loadCalendar() {
  if (!calendarTermId.value) return
  calendarLoading.value = true
  try {
    const page = await fetchBasePage('calendars', {
      pageNum: calendarPage.value,
      pageSize: 20,
      termId: calendarTermId.value
    })
    calendarRows.value = page.records as BaseRecord[]
    calendarTotal.value = Number(page.total || 0)
  } finally {
    calendarLoading.value = false
  }
}

onMounted(() => {
  loadCurrent()
})
</script>

<style scoped>
.page-shell {
  padding: 26px 30px 34px;
}

.panel {
  margin-top: 18px;
  border: 1px solid var(--jwc-border);
  border-radius: var(--jwc-radius);
}

.calendar-panel {
  margin-top: 18px;
}

.calendar-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  margin-bottom: 12px;
}

.calendar-head h3 {
  margin: 0 0 4px;
  color: var(--jwc-ink);
  font-size: 17px;
}

.pager {
  display: flex;
  justify-content: flex-end;
  margin-top: 12px;
}
</style>