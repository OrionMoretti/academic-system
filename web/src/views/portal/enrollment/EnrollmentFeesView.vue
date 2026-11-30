<template>
  <div class="page page-container">
    <div class="page-heading">
      <div>
        <h2 class="page-title">我的学分收费</h2>
        <p class="page-subtitle">
          查看学分收费账单、已缴与欠费金额，支持导出缴费明细。本页不提供在线支付，缴费请按学校财务流程办理。
        </p>
      </div>
      <div class="heading-actions">
        <el-button :loading="exporting" @click="handleExport">导出账单</el-button>
        <el-button :loading="loading" @click="load">刷新</el-button>
      </div>
    </div>

    <div class="summary-grid" v-loading="summaryLoading">
      <div class="summary-item">
        <div class="label">累计应缴</div>
        <div class="value primary">{{ formattedAmount(summary?.totalAmount) }}</div>
      </div>
      <div class="summary-item">
        <div class="label">累计已缴</div>
        <div class="value success">{{ formattedAmount(summary?.paidAmount) }}</div>
      </div>
      <div class="summary-item">
        <div class="label">当前欠费</div>
        <div class="value danger">{{ formattedAmount(summary?.unpaidAmount) }}</div>
      </div>
      <div class="summary-item">
        <div class="label">缴费状态</div>
        <div class="value">
          <el-tag v-if="summary" :type="summary.owes ? 'danger' : 'success'" effect="plain">
            {{ summary.owes ? '存在欠费' : '已缴清' }}
          </el-tag>
          <span v-else class="muted">—</span>
        </div>
      </div>
    </div>

    <p v-if="termId" class="muted summary-note">
      说明：账单汇总接口未按学期过滤，上方为全部学期累计金额；下方列表按所选学期筛选。
    </p>
    <p v-else class="muted summary-note">说明：上方为全部学期累计金额，下方列表展示全部学期账单。</p>

    <el-alert
      class="tip"
      type="info"
      :closable="false"
      show-icon
      title="账单由教务按学分与重修等规则生成；如需缴费或更正账单，请联系财务处 / 教务处，本页仅提供查询与导出。"
    />

    <div class="toolbar">
      <el-select v-model="termId" class="filter" placeholder="全部学期" @change="handleTermChange">
        <el-option label="全部学期" value="" />
        <el-option v-for="item in termOptions" :key="item.id" :label="item.name" :value="item.id" />
      </el-select>
      <span class="muted">共 {{ total }} 条账单</span>
    </div>

    <el-card class="section-card" shadow="never">
      <template #header>
        <div class="card-header">
          <span>学分收费账单</span>
          <span class="muted">点击「明细」查看收费项目与缴费记录</span>
        </div>
      </template>

      <el-table :data="rows" v-loading="loading" border stripe size="small" empty-text="暂无学分收费账单">
        <el-table-column prop="billNo" label="账单号" width="190" show-overflow-tooltip />
        <el-table-column label="学期" min-width="140">
          <template #default="{ row }">{{ row.termName || termLabel(row.termId) }}</template>
        </el-table-column>
        <el-table-column label="账单类型" width="120" align="center">
          <template #default="{ row }">
            <el-tag :type="billTypeMeta(row.billType).tag" size="small" effect="plain">
              {{ billTypeMeta(row.billType).label }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="应缴" width="110" align="right">
          <template #default="{ row }">¥ {{ row.totalAmount || '0.00' }}</template>
        </el-table-column>
        <el-table-column label="已缴" width="110" align="right">
          <template #default="{ row }">¥ {{ row.paidAmount || '0.00' }}</template>
        </el-table-column>
        <el-table-column label="欠费" width="110" align="right">
          <template #default="{ row }">
            <span :class="{ 'danger-text': Number(row.unpaidAmount) > 0 }">¥ {{ row.unpaidAmount || '0.00' }}</span>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="100" align="center">
          <template #default="{ row }">
            <el-tag :type="billStatusTag(row.status)" size="small" effect="plain">
              {{ billStatusLabel(row.status) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="缴费截止" width="130" align="center">
          <template #default="{ row }">{{ row.dueDate || '—' }}</template>
        </el-table-column>
        <el-table-column label="操作" width="90" align="center" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="openDetail(row)">明细</el-button>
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
          @current-change="handlePageChange"
          @size-change="handleSizeChange"
        />
      </div>
    </el-card>

    <el-drawer v-model="detailVisible" :title="detailTitle" size="720px" destroy-on-close>
      <div v-loading="detailLoading" class="detail-body">
        <template v-if="detail">
          <el-descriptions :column="2" border size="small">
            <el-descriptions-item label="账单号">{{ detail.billNo || '—' }}</el-descriptions-item>
            <el-descriptions-item label="学期">
              {{ detail.termName || termLabel(detail.termId) }}
            </el-descriptions-item>
            <el-descriptions-item label="账单类型">
              <el-tag :type="billTypeMeta(detail.billType).tag" size="small" effect="plain">
                {{ billTypeMeta(detail.billType).label }}
              </el-tag>
            </el-descriptions-item>
            <el-descriptions-item label="状态">
              <el-tag :type="billStatusTag(detail.status)" size="small" effect="plain">
                {{ billStatusLabel(detail.status) }}
              </el-tag>
            </el-descriptions-item>
            <el-descriptions-item label="应缴金额">¥ {{ detail.totalAmount || '0.00' }}</el-descriptions-item>
            <el-descriptions-item label="已缴金额">¥ {{ detail.paidAmount || '0.00' }}</el-descriptions-item>
            <el-descriptions-item label="欠费金额">
              <span :class="{ 'danger-text': Number(detail.unpaidAmount) > 0 }">
                ¥ {{ detail.unpaidAmount || '0.00' }}
              </span>
            </el-descriptions-item>
            <el-descriptions-item label="缴费截止">{{ detail.dueDate || '—' }}</el-descriptions-item>
            <el-descriptions-item label="备注" :span="2">{{ detail.remark || '—' }}</el-descriptions-item>
          </el-descriptions>

          <h4 class="block-title">收费项目</h4>
          <el-table :data="detailItems" border stripe size="small" empty-text="暂无收费项目">
            <el-table-column label="收费项目" min-width="190">
              <template #default="{ row }">{{ row.courseName || row.itemName || '—' }}</template>
            </el-table-column>
            <el-table-column label="类型" width="130" align="center">
              <template #default="{ row }">{{ row.itemType || '—' }}</template>
            </el-table-column>
            <el-table-column label="单价" width="110" align="right">
              <template #default="{ row }">¥ {{ row.unitPrice || '0.00' }}</template>
            </el-table-column>
            <el-table-column label="金额" width="110" align="right">
              <template #default="{ row }">¥ {{ row.amount || '0.00' }}</template>
            </el-table-column>
            <el-table-column prop="remark" label="备注" min-width="120" show-overflow-tooltip />
          </el-table>

          <h4 class="block-title">缴费记录</h4>
          <el-alert
            v-if="detailPayments.length === 0"
            type="info"
            :closable="false"
            show-icon
            title="学生端暂未开放缴费记录查询：线下缴费后由财务处登记，账单状态与已缴金额会自动更新。"
          />
          <el-table v-else :data="detailPayments" border stripe size="small">
            <el-table-column label="缴费金额" width="120" align="right">
              <template #default="{ row }">¥ {{ row.amount || '0.00' }}</template>
            </el-table-column>
            <el-table-column label="缴费方式" width="120" align="center">
              <template #default="{ row }">{{ row.paymentMethod || '—' }}</template>
            </el-table-column>
            <el-table-column prop="transactionNo" label="交易流水号" min-width="180" show-overflow-tooltip />
            <el-table-column label="缴费时间" width="170" align="center">
              <template #default="{ row }">{{ row.paidTime || '—' }}</template>
            </el-table-column>
            <el-table-column label="经办人" width="110" align="center">
              <template #default="{ row }">{{ row.operatorName || '—' }}</template>
            </el-table-column>
          </el-table>
        </template>
        <el-empty v-else-if="!detailLoading" description="未获取到账单明细" :image-size="60" />
      </div>
    </el-drawer>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import {
  FEE_BILL_STATUS_OPTIONS,
  billTypeMeta,
  exportFeeBills,
  fetchFeeBillDetail,
  fetchFeeBillItems,
  fetchFeeBillSummary,
  fetchFeeBills,
  saveBlob,
  type FeeBillItem,
  type FeeBillRecord,
  type FeeBillSummary,
  type PaymentRecordItem,
  type TagType
} from '@/api/enrollment'
import { fetchOptions, type BaseOption } from '@/api/base'

const termOptions = ref<BaseOption[]>([])
const termId = ref('')
const pageNum = ref(1)
const pageSize = ref(10)
const total = ref('0')
const rows = ref<FeeBillRecord[]>([])
const summary = ref<FeeBillSummary | null>(null)
const loading = ref(false)
const summaryLoading = ref(false)
const exporting = ref(false)

const detailVisible = ref(false)
const detailLoading = ref(false)
const detail = ref<FeeBillRecord | null>(null)
const detailItems = ref<FeeBillItem[]>([])
const detailPayments = ref<PaymentRecordItem[]>([])
const detailTitle = computed(() => (detail.value?.billNo ? `账单明细 · ${detail.value.billNo}` : '账单明细'))

const BILL_STATUS_TAG: Record<string, TagType> = {
  UNPAID: 'danger',
  PARTIAL: 'warning',
  PAID: 'success'
}

function formattedAmount(value?: string): string {
  if (!value) return '¥ 0.00'
  return `¥ ${value}`
}

function billStatusLabel(value: string): string {
  if (!value) return '—'
  return FEE_BILL_STATUS_OPTIONS.find((item) => item.value === value)?.label ?? value
}

function billStatusTag(value: string): TagType {
  return BILL_STATUS_TAG[value] ?? 'info'
}

function termLabel(id: string): string {
  if (!id) return '—'
  return termOptions.value.find((item) => item.id === id)?.name ?? `学期 #${id}`
}

async function loadTerms(): Promise<void> {
  try {
    termOptions.value = await fetchOptions('term')
  } catch {
    termOptions.value = []
  }
}

async function load(): Promise<void> {
  loading.value = true
  try {
    const page = await fetchFeeBills({
      termId: termId.value || undefined,
      pageNum: pageNum.value,
      pageSize: pageSize.value
    })
    rows.value = page.records
    total.value = page.total
  } catch {
    rows.value = []
    total.value = '0'
  } finally {
    loading.value = false
  }
}

async function loadSummary(): Promise<void> {
  summaryLoading.value = true
  try {
    summary.value = await fetchFeeBillSummary(termId.value || undefined)
  } catch {
    summary.value = null
  } finally {
    summaryLoading.value = false
  }
}

function handleTermChange(): void {
  pageNum.value = 1
  void Promise.all([load(), loadSummary()])
}

function handlePageChange(): void {
  void load()
}

function handleSizeChange(): void {
  pageNum.value = 1
  void load()
}

async function openDetail(row: FeeBillRecord): Promise<void> {
  detailVisible.value = true
  detailLoading.value = true
  detail.value = null
  detailItems.value = []
  detailPayments.value = []
  try {
    const [bill, items] = await Promise.all([fetchFeeBillDetail(row.id), fetchFeeBillItems(row.id)])
    detail.value = bill
    detailItems.value = items.length > 0 ? items : bill.items
    detailPayments.value = bill.paymentRecords
  } catch {
    detail.value = row
    detailItems.value = row.items
    detailPayments.value = row.paymentRecords
  } finally {
    detailLoading.value = false
  }
}

async function handleExport(): Promise<void> {
  exporting.value = true
  try {
    const blob = await exportFeeBills({ termId: termId.value || undefined })
    saveBlob(blob, `学分收费账单-${termId.value ? termLabel(termId.value) : '全部学期'}.csv`)
    ElMessage.success('账单已导出为 CSV 文件')
  } catch {
    // 错误提示由 HTTP 拦截器统一处理
  } finally {
    exporting.value = false
  }
}

onMounted(() => {
  void (async () => {
    await loadTerms()
    await Promise.all([load(), loadSummary()])
  })()
})
</script>

<style scoped>
.heading-actions {
  display: flex;
  gap: 10px;
}

.summary-note {
  margin: -6px 0 12px;
  font-size: 12px;
}

.tip {
  margin-bottom: 16px;
}

.filter {
  width: 200px;
}

.pager {
  display: flex;
  justify-content: flex-end;
  margin-top: 14px;
}

.detail-body {
  min-height: 200px;
}

.block-title {
  margin: 20px 0 10px;
  font-size: 14px;
  font-weight: 600;
  color: var(--jwc-ink);
}

@media (max-width: 900px) {
  .filter {
    width: 100%;
  }
}
</style>