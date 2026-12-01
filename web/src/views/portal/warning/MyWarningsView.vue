<template>
  <div class="my-warning-page">
    <div class="page-heading">
      <div>
        <div class="page-title">学业预警</div>
        <div class="page-subtitle">查看本人收到的成绩警告与学业危机预警，及时联系辅导员或系部教学秘书制定帮扶计划。</div>
      </div>
      <el-tag :type="activeCount > 0 ? 'warning' : 'success'" effect="light" size="large">
        {{ activeCount > 0 ? `待处理 ${activeCount} 条` : '当前无待处理预警' }}
      </el-tag>
    </div>

    <el-alert
      type="info"
      :closable="false"
      show-icon
      title="预警依据"
      description="学期 GPA 低于 1.5 记成绩警告；学年不及格学分超过修读总学分 1/2，或第二学年结束累计不及格学分达到两学年总学分 1/4，记学业危机警告。补考通过后可按最新成绩复核。"
    />

    <div class="summary-grid">
      <div class="summary-item">
        <div class="summary-label">累计预警</div>
        <div class="summary-value">{{ total }}</div>
        <div class="summary-hint">全部学期</div>
      </div>
      <div class="summary-item">
        <div class="summary-label">待处理</div>
        <div class="summary-value warn">{{ activeCount }}</div>
        <div class="summary-hint">请尽快联系系部</div>
      </div>
      <div class="summary-item">
        <div class="summary-label">已跟进</div>
        <div class="summary-value blue">{{ handledCount }}</div>
        <div class="summary-hint">已登记帮扶记录</div>
      </div>
      <div class="summary-item">
        <div class="summary-label">最近预警</div>
        <div class="summary-value small">{{ latestLevel }}</div>
        <div class="summary-hint">{{ latestTime || '暂无记录' }}</div>
      </div>
    </div>

    <el-card class="panel" shadow="never">
      <el-table :data="records" v-loading="loading" stripe>
        <el-table-column label="预警类型" width="130">
          <template #default="{ row }">
            <el-tag :type="row.warnType === 'SCORE_WARNING' ? 'warning' : 'danger'" effect="light">
              {{ row.warnType === 'SCORE_WARNING' ? '成绩警告' : '学业危机' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="级别" width="100">
          <template #default="{ row }">{{ levelLabel(row.level) }}</template>
        </el-table-column>
        <el-table-column label="学期" width="150">
          <template #default="{ row }">{{ row.termCode || row.termId }}</template>
        </el-table-column>
        <el-table-column label="GPA" width="100" align="right">
          <template #default="{ row }">{{ row.gpa ?? '-' }}</template>
        </el-table-column>
        <el-table-column label="不及格/修读学分" width="160" align="center">
          <template #default="{ row }">{{ row.failedCredits ?? '-' }} / {{ row.totalCredits ?? '-' }}</template>
        </el-table-column>
        <el-table-column label="不及格占比" width="120" align="right">
          <template #default="{ row }">{{ formatRatio(row.ratio) }}</template>
        </el-table-column>
        <el-table-column label="处理状态" width="110">
          <template #default="{ row }">
            <el-tag :type="statusTone(row.status)" effect="light">{{ statusLabel(row.status) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="createTime" label="预警时间" min-width="160" />
      </el-table>

      <div class="pager">
        <el-pagination
          v-model:current-page="page.pageNum"
          v-model:page-size="page.pageSize"
          :total="pageTotal"
          :page-sizes="[10, 20, 50]"
          layout="total, sizes, prev, pager, next"
          @change="load"
        />
      </div>
    </el-card>

    <el-card class="panel help-card" shadow="never">
      <div class="help-title">收到预警后可以做什么</div>
      <div class="help-list">
        <div class="help-item"><span class="dot"></span>联系辅导员或系部教学秘书，登记谈心谈话与帮扶计划；</div>
        <div class="help-item"><span class="dot"></span>核对不及格课程，按学校规定报名补考或重修；</div>
        <div class="help-item"><span class="dot"></span>如对成绩有疑问，可在成绩公布后按流程申请成绩复核；</div>
        <div class="help-item"><span class="dot"></span>调整后续学期选课计划，优先完成必修课与先修课程。</div>
      </div>
    </el-card>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { getMyWarnings, type WarningRecord } from '@/api/warning'

const records = ref<WarningRecord[]>([])
const loading = ref(false)
const page = reactive({ pageNum: 1, pageSize: 10 })
const pageTotal = ref(0)

const total = computed(() => pageTotal.value)
const activeCount = computed(() => records.value.filter((item) => item.status === 'ACTIVE').length)
const handledCount = computed(() => records.value.filter((item) => item.status === 'HANDLED').length)
const latestLevel = computed(() => (records.value.length ? levelLabel(records.value[0].level) : '-'))
const latestTime = computed(() => records.value[0]?.createTime || '')

onMounted(load)

async function load() {
  loading.value = true
  try {
    const data = await getMyWarnings({ pageNum: page.pageNum, pageSize: page.pageSize })
    records.value = data.records
    pageTotal.value = Number(data.total || 0)
  } finally {
    loading.value = false
  }
}

function levelLabel(level: string) {
  return { SEMESTER: '学期预警', YEAR: '学年预警', TWO_YEAR: '两学年预警' }[level] || level
}

function statusLabel(status: string) {
  return { ACTIVE: '待处理', HANDLED: '已跟进', CLOSED: '已关闭' }[status] || status
}

function statusTone(status: string): 'warning' | 'primary' | 'success' {
  return status === 'ACTIVE' ? 'warning' : status === 'HANDLED' ? 'primary' : 'success'
}

function formatRatio(ratio?: string) {
  if (ratio === undefined || ratio === null || ratio === '') return '-'
  return `${(Number(ratio) * 100).toFixed(1)}%`
}
</script>

<style scoped>
.my-warning-page {
  display: flex;
  flex-direction: column;
  gap: 18px;
}

.summary-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 14px;
}

.summary-item {
  padding: 18px 20px;
  border-radius: var(--jwc-radius);
  background: #fff;
  border: 1px solid rgba(37, 83, 168, 0.08);
  box-shadow: 0 10px 26px rgba(21, 52, 112, 0.06);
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

.summary-value.small {
  font-size: 20px;
  line-height: 1.5;
}

.summary-value.warn { color: #d97706; }
.summary-value.blue { color: #2563eb; }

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

.pager {
  display: flex;
  justify-content: flex-end;
  margin-top: 16px;
}

.help-card {
  background: linear-gradient(120deg, #ffffff, #f5f9ff);
}

.help-title {
  font-weight: 700;
  color: var(--jwc-ink);
  margin-bottom: 10px;
}

.help-list {
  display: grid;
  gap: 8px;
}

.help-item {
  display: flex;
  align-items: flex-start;
  gap: 8px;
  color: #51607c;
  font-size: 13px;
  line-height: 1.6;
}

.dot {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  margin-top: 7px;
  flex: none;
  background: var(--jwc-brand);
}

@media (max-width: 900px) {
  .summary-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}
</style>