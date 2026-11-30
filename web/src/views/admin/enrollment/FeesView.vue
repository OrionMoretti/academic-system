<template>
  <div class="page-shell">
    <div class="page-heading">
      <div>
        <h2 class="page-title">收费管理</h2>
        <p class="page-subtitle">查看学分学费 / 重修费账单，登记线下缴费并导出账单明细。</p>
      </div>
      <div class="heading-actions">
        <el-button :loading="exporting" @click="handleExport">导出账单</el-button>
        <el-button type="primary" plain :loading="loading" @click="load">刷新</el-button>
      </div>
    </div>

    <el-card class="panel" shadow="never">
      <div class="filters">
        <el-select v-model="filter.termId" placeholder="学期" clearable class="filter" @change="onTermChange">
          <el-option v-for="item in termOptions" :key="item.id" :label="item.name" :value="item.id" />
        </el-select>
        <el-select v-model="filter.status" placeholder="账单状态" clearable class="filter" @change="applyFilters">
          <el-option v-for="item in FEE_BILL_STATUS_OPTIONS" :key="item.value" :label="item.label" :value="item.value" />
        </el-select>
        <el-input
          v-model="filter.keyword"
          class="keyword"
          placeholder="学号 / 姓名 / 账单号"
          clearable
          @keyup.enter="applyFilters"
        />
        <el-button type="primary" plain @click="applyFilters">查询</el-button>
        <el-button @click="resetFilters">重置</el-button>
      </div>

      <el-alert
        v-if="summary.owes"
        class="owe-alert"
        type="warning"
        :closable="false"
        show-icon
        :title="`当前欠费 ${summary.unpaidAmount || '0'} 元（应收 ${summary.totalAmount || '0'}，已收 ${summary.paidAmount || '0'}）`"
      />
      <div class="summary-grid">
        <div class="summary-item">
          <div class="label">账单数</div>
          <div class="value">{{ summary.billCount }}</div>
        </div>
        <div class="summary-item">
          <div class="label">应收总额</div>
          <div class="value">{{ summary.totalAmount || '0' }}</div>
        </div>
        <div class="summary-item">
          <div class="label">已收金额</div>
          <div class="value success">{{ summary.paidAmount || '0' }}</div>
        </div>
        <div class="summary-item">
          <div class="label">未收金额</div>
          <div class="value danger">{{ summary.unpaidAmount || '0' }}</div>
        </div>
      </div>

      <el-table v-loading="loading" :data="rows" stripe>
        <el-table-column label="账单号" prop="billNo" min-width="160">
          <template #default="{ row }">{{ row.billNo || row.id }}</template>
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
        <el-table-column label="类型" width="110" align="center">
          <template #default="{ row }">
            <el-tag :type="billTypeMeta(row.billType).tag" effect="light">{{ billTypeMeta(row.billType).label }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="应收" width="110" align="right">
          <template #default="{ row }">{{ row.totalAmount || '0' }}</template>
        </el-table-column>
        <el-table-column label="已收" width="110" align="right">
          <template #default="{ row }">{{ row.paidAmount || '0' }}</template>
        </el-table-column>
        <el-table-column label="未收" width="110" align="right">
          <template #default="{ row }">
            <span class="danger-text">{{ row.unpaidAmount || '0' }}</span>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="100" align="center">
          <template #default="{ row }">
            <el-tag :type="feeStatusMeta(row.status).tag" effect="light">{{ feeStatusMeta(row.status).label }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="缴费截止" prop="dueDate" min-width="120">
          <template #default="{ row }">{{ row.dueDate || '—' }}</template>
        </el-table-column>
        <el-table-column label="操作" width="160" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="openDetail(row)">明细</el-button>
            <el-button v-if="row.status !== 'PAID'" link type="success" @click="openPay(row)">登记缴费</el-button>
          </template>
        </el-table-column>
      </el-table>
      <el-empty v-if="!loading && rows.length === 0" description="暂无账单数据" />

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

    <!-- 明细抽屉 -->
    <el-drawer v-model="detailVisible" title="账单明细" size="720px" destroy-on-close>
      <div v-loading="detailLoading">
        <el-descriptions v-if="detail" :column="2" border>
          <el-descriptions-item label="账单号">{{ detail.billNo }}</el-descriptions-item>
          <el-descriptions-item label="学生">{{ detail.studentName }} / {{ detail.studentNo }}</el-descriptions-item>
          <el-descriptions-item label="学期">{{ detail.termName || '—' }}</el-descriptions-item>
          <el-descriptions-item label="类型">{{ billTypeMeta(detail.billType).label }}</el-descriptions-item>
          <el-descriptions-item label="应收">{{ detail.totalAmount }}</el-descriptions-item>
          <el-descriptions-item label="已收">{{ detail.paidAmount }}</el-descriptions-item>
          <el-descriptions-item label="未收">{{ detail.unpaidAmount }}</el-descriptions-item>
          <el-descriptions-item label="状态">{{ feeStatusMeta(detail.status).label }}</el-descriptions-item>
        </el-descriptions>

        <h4 class="block-title">收费项目</h4>
        <el-table :data="detail?.items ?? []" size="small" stripe>
          <el-table-column label="项目" prop="itemName" min-width="160" />
          <el-table-column label="课程" prop="courseName" min-width="130">
            <template #default="{ row }">{{ row.courseName || '—' }}</template>
          </el-table-column>
          <el-table-column label="数量" prop="quantity" width="80" align="center" />
          <el-table-column label="单价" prop="unitPrice" width="100" align="right" />
          <el-table-column label="金额" prop="amount" width="110" align="right" />
        </el-table>

        <h4 class="block-title">缴费记录</h4>
        <el-table :data="detail?.paymentRecords ?? []" size="small" stripe>
          <el-table-column label="金额" prop="amount" width="110" align="right" />
          <el-table-column label="方式" width="110">
            <template #default="{ row }">{{ paymentMethodLabel(row.paymentMethod) }}</template>
          </el-table-column>
          <el-table-column label="流水号" prop="transactionNo" min-width="170" />
          <el-table-column label="缴费时间" prop="paidTime" min-width="160" />
          <el-table-column label="经办人" prop="operatorName" width="110">
            <template #default="{ row }">{{ row.operatorName || '—' }}</template>
          </el-table-column>
        </el-table>
        <el-empty v-if="detail && detail.paymentRecords.length === 0" description="暂无缴费记录" />
      </div>
    </el-drawer>

    <!-- 登记缴费 -->
    <el-dialog v-model="payVisible" title="登记缴费" width="520px" destroy-on-close>
      <el-descriptions v-if="payBill" :column="1" border class="pay-info">
        <el-descriptions-item label="账单号">{{ payBill.billNo }}</el-descriptions-item>
        <el-descriptions-item label="学生">{{ payBill.studentName }} / {{ payBill.studentNo }}</el-descriptions-item>
        <el-descriptions-item label="未收金额">{{ payBill.unpaidAmount }}</el-descriptions-item>
      </el-descriptions>
      <el-form ref="payFormRef" :model="payForm" :rules="payRules" label-width="96px">
        <el-form-item label="缴费金额" prop="amount">
          <el-input v-model="payForm.amount" placeholder="如 1200.00" />
        </el-form-item>
        <el-form-item label="缴费方式" prop="paymentMethod">
          <el-select v-model="payForm.paymentMethod" placeholder="选择方式" class="full">
            <el-option v-for="item in PAYMENT_METHOD_OPTIONS" :key="item.value" :label="item.label" :value="item.value" />
          </el-select>
        </el-form-item>
        <el-form-item label="交易流水号" prop="transactionNo">
          <el-input v-model="payForm.transactionNo" maxlength="64" placeholder="线下 POS / 财务系统流水号" />
        </el-form-item>
        <el-form-item label="缴费时间" prop="paidTime">
          <el-date-picker
            v-model="payForm.paidTime"
            type="datetime"
            value-format="YYYY-MM-DD HH:mm:ss"
            placeholder="选择缴费时间"
            class="full"
          />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="payVisible = false">取消</el-button>
        <el-button type="primary" :loading="paying" @click="submitPay">确认登记</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, type FormInstance, type FormRules } from 'element-plus'
import {
  FEE_BILL_STATUS_OPTIONS,
  PAYMENT_METHOD_OPTIONS,
  billTypeMeta,
  createPaymentRecord,
  exportFeeBills,
  feeStatusMeta,
  fetchFeeBillDetail,
  fetchFeeBillSummary,
  fetchFeeBills,
  saveBlob,
  type FeeBillRecord,
  type FeeBillSummary,
  type PaymentRecordInput
} from '@/api/enrollment'
import { fetchOptions, type BaseOption } from '@/api/base'

const loading = ref(false)
const exporting = ref(false)
const rows = ref<FeeBillRecord[]>([])
const pageNum = ref(1)
const pageSize = ref(20)
const total = ref('0')
const termOptions = ref<BaseOption[]>([])
const filter = reactive({ termId: '', status: '', keyword: '' })
const summary = reactive<FeeBillSummary>({
  termId: '',
  termName: '',
  owes: false,
  status: '',
  totalAmount: '0',
  paidAmount: '0',
  unpaidAmount: '0',
  billCount: 0,
  dueDate: ''
})

const detailVisible = ref(false)
const detailLoading = ref(false)
const detail = ref<FeeBillRecord | null>(null)

const payVisible = ref(false)
const paying = ref(false)
const payBill = ref<FeeBillRecord | null>(null)
const payFormRef = ref<FormInstance>()
const payForm = reactive<PaymentRecordInput>({
  amount: '',
  paymentMethod: '',
  transactionNo: '',
  paidTime: ''
})

const payRules: FormRules = {
  amount: [
    { required: true, message: '请输入缴费金额', trigger: 'blur' },
    {
      validator: (_rule: unknown, value: string, callback: (error?: Error) => void) => {
        if (!value) return callback()
        const amount = Number(value)
        if (!Number.isFinite(amount) || amount <= 0) return callback(new Error('金额必须大于 0'))
        callback()
      },
      trigger: 'blur'
    }
  ],
  paymentMethod: [{ required: true, message: '请选择缴费方式', trigger: 'change' }],
  paidTime: [{ required: true, message: '请选择缴费时间', trigger: 'change' }]
}

function paymentMethodLabel(value?: string): string {
  return PAYMENT_METHOD_OPTIONS.find((item) => item.value === value)?.label ?? (value || '—')
}

async function load(): Promise<void> {
  loading.value = true
  try {
    const page = await fetchFeeBills({
      pageNum: pageNum.value,
      pageSize: pageSize.value,
      termId: filter.termId || undefined,
      status: filter.status || undefined,
      keyword: filter.keyword.trim() || undefined
    })
    rows.value = page.records
    total.value = page.total
  } finally {
    loading.value = false
  }
}

async function loadSummary(): Promise<void> {
  try {
    const data = await fetchFeeBillSummary(filter.termId || undefined)
    Object.assign(summary, data)
  } catch {
    // 汇总失败不影响列表。
  }
}

function applyFilters(): void {
  pageNum.value = 1
  void load()
  void loadSummary()
}

function resetFilters(): void {
  filter.termId = ''
  filter.status = ''
  filter.keyword = ''
  applyFilters()
}

function handleSizeChange(): void {
  pageNum.value = 1
  void load()
}

async function onTermChange(): Promise<void> {
  applyFilters()
}

async function openDetail(row: FeeBillRecord): Promise<void> {
  detailVisible.value = true
  detailLoading.value = true
  detail.value = null
  try {
    detail.value = await fetchFeeBillDetail(row.id)
  } catch {
    detail.value = row
  } finally {
    detailLoading.value = false
  }
}

function openPay(row: FeeBillRecord): void {
  payBill.value = row
  payForm.amount = row.unpaidAmount || row.totalAmount || ''
  payForm.paymentMethod = ''
  payForm.transactionNo = ''
  payForm.paidTime = ''
  payVisible.value = true
}

async function submitPay(): Promise<void> {
  const valid = await payFormRef.value?.validate().catch(() => false)
  if (!valid || !payBill.value) return
  paying.value = true
  try {
    await createPaymentRecord(payBill.value.id, { ...payForm })
    ElMessage.success('缴费登记成功')
    payVisible.value = false
    await Promise.all([load(), loadSummary()])
  } finally {
    paying.value = false
  }
}

async function handleExport(): Promise<void> {
  exporting.value = true
  try {
    const blob = await exportFeeBills({
      termId: filter.termId || undefined,
      status: filter.status || undefined,
      keyword: filter.keyword.trim() || undefined
    })
    saveBlob(blob, `收费账单-${new Date().toISOString().slice(0, 10)}.csv`)
    ElMessage.success('账单已导出')
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '导出失败')
  } finally {
    exporting.value = false
  }
}

onMounted(async () => {
  try {
    termOptions.value = await fetchOptions('term')
  } catch {
    termOptions.value = []
  }
  try {
    await Promise.all([load(), loadSummary()])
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
  width: 170px;
}

.keyword {
  width: 220px;
}

.owe-alert {
  margin-bottom: 14px;
}

.summary-grid {
  margin-bottom: 16px;
}

.cell-sub {
  font-size: 12px;
  color: var(--jwc-muted);
}

.danger-text {
  color: #dc2626;
  font-weight: 600;
}

.full {
  width: 100%;
}

.block-title {
  margin: 20px 0 10px;
  font-size: 14px;
}

.pay-info {
  margin-bottom: 16px;
}

.pager {
  display: flex;
  justify-content: flex-end;
  margin-top: 14px;
}
</style>