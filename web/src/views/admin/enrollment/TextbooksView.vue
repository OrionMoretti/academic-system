<template>
  <div class="page-shell">
    <div class="page-heading">
      <div>
        <h2 class="page-title">教材订单</h2>
        <p class="page-subtitle">查看学生教材订购订单，标记教材已确认与已领取。</p>
      </div>
      <div class="heading-actions">
        <el-button type="primary" plain :loading="loading" @click="load">刷新</el-button>
      </div>
    </div>

    <el-card class="panel" shadow="never">
      <div class="filters">
        <el-select v-model="filter.termId" placeholder="学期" clearable class="filter" @change="applyFilters">
          <el-option v-for="item in termOptions" :key="item.id" :label="item.name" :value="item.id" />
        </el-select>
        <el-select v-model="filter.status" placeholder="订单状态" clearable class="filter" @change="applyFilters">
          <el-option v-for="item in TEXTBOOK_STATUS_OPTIONS" :key="item.value" :label="item.label" :value="item.value" />
        </el-select>
        <el-button type="primary" plain @click="applyFilters">查询</el-button>
        <el-button @click="resetFilters">重置</el-button>
      </div>

      <el-table v-loading="loading" :data="rows" stripe>
        <el-table-column label="订单号" prop="orderNo" min-width="170">
          <template #default="{ row }">{{ row.orderNo || row.id }}</template>
        </el-table-column>
        <el-table-column label="学生" min-width="150">
          <template #default="{ row }">
            <div>{{ row.studentName || '—' }}</div>
            <div class="cell-sub">{{ row.studentNo }}<span v-if="row.className"> · {{ row.className }}</span></div>
          </template>
        </el-table-column>
        <el-table-column label="学期" prop="termName" min-width="130">
          <template #default="{ row }">{{ row.termName || '—' }}</template>
        </el-table-column>
        <el-table-column label="教材数" width="90" align="center">
          <template #default="{ row }">{{ row.items.length }}</template>
        </el-table-column>
        <el-table-column label="金额" width="120" align="right">
          <template #default="{ row }">{{ row.totalAmount || '0' }}</template>
        </el-table-column>
        <el-table-column label="下单时间" prop="createdAt" min-width="160">
          <template #default="{ row }">{{ row.createdAt || '—' }}</template>
        </el-table-column>
        <el-table-column label="状态" width="110" align="center">
          <template #default="{ row }">
            <el-tag :type="textbookStatusMeta(row.status).tag" effect="light">
              {{ textbookStatusMeta(row.status).label }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="190" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="openDetail(row)">明细</el-button>
            <el-button v-if="row.status === 'SUBMITTED'" link type="success" @click="confirmOrder(row)">
              确认
            </el-button>
            <el-button v-if="row.status === 'CONFIRMED'" link type="warning" @click="pickOrder(row)">领取</el-button>
          </template>
        </el-table-column>
      </el-table>
      <el-empty v-if="!loading && rows.length === 0" description="暂无教材订单" />

      <div class="pager">
        <el-pagination
          v-model:current-page="pageNum"
          v-model:page-size="pageSize"
          background
          layout="total, sizes, prev, pager, next"
          :total="Number(total)"
          :page-sizes="[10, 20, 50]"
          @current-change="load"
          @size-change="handleSizeChange"
        />
      </div>
    </el-card>

    <el-drawer v-model="detailVisible" title="教材订单明细" size="720px" destroy-on-close>
      <div v-loading="detailLoading">
        <el-descriptions v-if="detail" :column="2" border>
          <el-descriptions-item label="订单号">{{ detail.orderNo }}</el-descriptions-item>
          <el-descriptions-item label="学生">{{ detail.studentName }} / {{ detail.studentNo }}</el-descriptions-item>
          <el-descriptions-item label="学期">{{ detail.termName || '—' }}</el-descriptions-item>
          <el-descriptions-item label="状态">{{ textbookStatusMeta(detail.status).label }}</el-descriptions-item>
          <el-descriptions-item label="总金额">{{ detail.totalAmount }}</el-descriptions-item>
          <el-descriptions-item label="下单时间">{{ detail.createdAt || '—' }}</el-descriptions-item>
          <el-descriptions-item label="备注" :span="2">{{ detail.remark || '—' }}</el-descriptions-item>
        </el-descriptions>

        <h4 class="block-title">教材明细</h4>
        <el-table :data="detail?.items ?? []" size="small" stripe>
          <el-table-column label="教材" min-width="180">
            <template #default="{ row }">
              <div>{{ row.textbookName }}</div>
              <div class="cell-sub">{{ row.textbookCode || '—' }}</div>
            </template>
          </el-table-column>
          <el-table-column label="课程/教学班" min-width="140">
            <template #default="{ row }">
              <div>{{ row.courseName || '—' }}</div>
              <div class="cell-sub">{{ row.classCode || '—' }}</div>
            </template>
          </el-table-column>
          <el-table-column label="数量" prop="quantity" width="70" align="center" />
          <el-table-column label="单价" prop="unitPrice" width="100" align="right" />
          <el-table-column label="折扣价" prop="discountPrice" width="100" align="right">
            <template #default="{ row }">{{ row.discountPrice || '—' }}</template>
          </el-table-column>
          <el-table-column label="金额" prop="amount" width="100" align="right" />
        </el-table>
      </div>
    </el-drawer>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  TEXTBOOK_STATUS_OPTIONS,
  fetchTextbookOrders,
  textbookStatusMeta,
  updateTextbookOrderStatus,
  type TextbookOrderRecord
} from '@/api/enrollment'
import { fetchOptions, type BaseOption } from '@/api/base'

const loading = ref(false)
const rows = ref<TextbookOrderRecord[]>([])
const pageNum = ref(1)
const pageSize = ref(20)
const total = ref('0')
const termOptions = ref<BaseOption[]>([])
const filter = reactive({ termId: '', status: '' })

const detailVisible = ref(false)
const detailLoading = ref(false)
const detail = ref<TextbookOrderRecord | null>(null)

async function load(): Promise<void> {
  loading.value = true
  try {
    const page = await fetchTextbookOrders({
      pageNum: pageNum.value,
      pageSize: pageSize.value,
      termId: filter.termId || undefined,
      status: filter.status || undefined
    })
    rows.value = page.records
    total.value = page.total
  } finally {
    loading.value = false
  }
}

function applyFilters(): void {
  pageNum.value = 1
  void load()
}

function resetFilters(): void {
  filter.termId = ''
  filter.status = ''
  applyFilters()
}

function handleSizeChange(): void {
  pageNum.value = 1
  void load()
}

function openDetail(row: TextbookOrderRecord): void {
  detail.value = row
  detailVisible.value = true
  // 详情接口文档未单列，列表已返回 items，直接用行数据展示。
  detailLoading.value = false
}

async function confirmOrder(row: TextbookOrderRecord): Promise<void> {
  try {
    await ElMessageBox.confirm(
      `确认订单「${row.orderNo}」的教材已备齐（状态：已确认）？`,
      '确认教材订单',
      { type: 'warning', confirmButtonText: '确认', cancelButtonText: '取消' }
    )
  } catch {
    return
  }
  await updateTextbookOrderStatus(row.id, 'CONFIRMED')
  ElMessage.success('订单已确认')
  await load()
}

async function pickOrder(row: TextbookOrderRecord): Promise<void> {
  try {
    await ElMessageBox.confirm(`确认学生「${row.studentName || row.studentNo}」已领取教材？`, '标记领取', {
      type: 'warning',
      confirmButtonText: '已领取',
      cancelButtonText: '取消'
    })
  } catch {
    return
  }
  await updateTextbookOrderStatus(row.id, 'PICKED')
  ElMessage.success('订单已标记为已领取')
  await load()
}

onMounted(async () => {
  try {
    termOptions.value = await fetchOptions('term')
  } catch {
    termOptions.value = []
  }
  try {
    await load()
  } catch {
    // http.ts 已统一提示。
  }
})
</script>

<style scoped>
.page-shell {
  padding: 26px 30px 34px;
}

.heading-actions {
  display: flex;
  gap: 10px;
}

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

.cell-sub {
  font-size: 12px;
  color: var(--jwc-muted);
}

.block-title {
  margin: 20px 0 10px;
  font-size: 14px;
}

.pager {
  display: flex;
  justify-content: flex-end;
  margin-top: 14px;
}
</style>