<template>
  <div class="page-container" v-loading="loading">
    <div class="page-heading">
      <div>
        <h2 class="page-title">学分账本</h2>
        <p class="page-subtitle">按六大课程类别核算已修、在修、认定与缺口学分。</p>
      </div>
    </div>

    <template v-if="ledger">
      <div class="summary-grid">
        <div class="summary-item">
          <div class="label">毕业要求总学分</div>
          <div class="value primary">{{ ledger.graduationRequiredCredits }}</div>
        </div>
        <div class="summary-item">
          <div class="label">已获得学分</div>
          <div class="value success">{{ ledger.summary.earnedCredits }}</div>
        </div>
        <div class="summary-item">
          <div class="label">在修学分</div>
          <div class="value">{{ ledger.summary.studyingCredits }}</div>
        </div>
        <div class="summary-item">
          <div class="label">认定/替代学分</div>
          <div class="value">{{ ledger.summary.recognizedCredits }}</div>
        </div>
        <div class="summary-item">
          <div class="label">当前缺口</div>
          <div class="value danger">{{ ledger.summary.gapCredits }}</div>
        </div>
        <div class="summary-item">
          <div class="label">修完在修后预计缺口</div>
          <div class="value">{{ ledger.summary.projectedGapCredits }}</div>
        </div>
      </div>

      <el-card class="section-card" shadow="never">
        <template #header>
          <div class="card-header">
            <span>按课程类别核算</span>
            <span class="muted">最近重算：{{ ledger.lastCalcTime }}</span>
          </div>
        </template>
        <el-table :data="ledger.categories" border stripe size="small">
          <el-table-column prop="categoryName" label="课程类别" min-width="220" show-overflow-tooltip />
          <el-table-column label="类别属性" width="130" align="center">
            <template #default="{ row }">{{ labelOf(CATEGORY_TYPE_LABELS, row.categoryType) }}</template>
          </el-table-column>
          <el-table-column prop="requiredCredits" label="要求学分" width="100" align="center" />
          <el-table-column prop="earnedCredits" label="已修学分" width="100" align="center" />
          <el-table-column prop="studyingCredits" label="在修学分" width="100" align="center" />
          <el-table-column prop="recognizedCredits" label="认定学分" width="100" align="center" />
          <el-table-column prop="gapCredits" label="缺口学分" width="100" align="center">
            <template #default="{ row }">
              <span :class="{ 'danger-text': Number(row.gapCredits) > 0 }">{{ row.gapCredits }}</span>
            </template>
          </el-table-column>
          <el-table-column label="完成度" min-width="180">
            <template #default="{ row }">
              <el-progress
                :percentage="toPercent(row.completionRate)"
                :status="toPercent(row.completionRate) >= 100 ? 'success' : undefined"
                :stroke-width="10"
              />
            </template>
          </el-table-column>
        </el-table>
      </el-card>

      <el-card class="section-card" shadow="never">
        <template #header>
          <div class="card-header">
            <span>院选课（通识选修）要求</span>
            <el-tag v-if="publicElective" effect="plain">
              要求 {{ publicElective.requiredCredits }} 学分
            </el-tag>
          </div>
        </template>

        <el-empty v-if="!publicElective || !publicElective.configured" description="本专业暂未配置院选课学分要求" :image-size="60" />
        <template v-else>
          <div class="summary-grid">
            <div class="summary-item">
              <div class="label">已获得</div>
              <div class="value success">{{ publicElective.earnedCredits }}</div>
            </div>
            <div class="summary-item">
              <div class="label">在修</div>
              <div class="value">{{ publicElective.studyingCredits }}</div>
            </div>
            <div class="summary-item">
              <div class="label">专业任选替代</div>
              <div class="value">{{ publicElective.substitutionCredits }} / 上限 {{ publicElective.substitutionCap }}</div>
            </div>
            <div class="summary-item">
              <div class="label">尚缺</div>
              <div class="value danger">{{ publicElective.gapCredits }}</div>
            </div>
          </div>

          <el-table :data="publicElective.details" border stripe size="small">
            <el-table-column prop="courseCode" label="课程号" width="120" />
            <el-table-column prop="courseName" label="课程名称" min-width="180" />
            <el-table-column prop="categoryName" label="所属类别" min-width="160" show-overflow-tooltip />
            <el-table-column prop="credit" label="学分" width="80" align="center" />
            <el-table-column prop="totalScore" label="成绩" width="80" align="center" />
            <el-table-column prop="levelResult" label="等级成绩" width="100" align="center" />
            <el-table-column label="来源" width="110" align="center">
              <template #default="{ row }">
                <el-tag :type="sourceType(row.sourceType)" size="small">{{ sourceText(row.sourceType) }}</el-tag>
              </template>
            </el-table-column>
            <el-table-column prop="termName" label="学期" width="140" />
            <template #empty>
              <el-empty description="暂无院选课记录" :image-size="60" />
            </template>
          </el-table>
        </template>
      </el-card>
    </template>
  </div>
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { fetchCreditLedger, fetchCreditSummary, fetchPublicElective } from '@/api/portal'
import type { CreditLedger, CreditSummary, PublicElective } from '@/api/types'
import { CATEGORY_TYPE_LABELS, labelOf } from '@/utils/labels'

const loading = ref(false)
const ledger = ref<CreditLedger | null>(null)
const summary = ref<CreditSummary | null>(null)
const publicElective = ref<PublicElective | null>(null)

function toPercent(rate: string | undefined): number {
  if (!rate) return 0
  return Math.max(0, Math.min(100, Number((Number(rate) * 100).toFixed(1))))
}

function sourceType(source: string) {
  switch (source) {
    case 'GRADE':
      return 'success'
    case 'STUDYING':
      return 'warning'
    case 'SUBSTITUTION':
    case 'RECOGNITION':
      return 'primary'
    default:
      return 'info'
  }
}

function sourceText(source: string) {
  switch (source) {
    case 'GRADE':
      return '已修'
    case 'STUDYING':
      return '在修'
    case 'SUBSTITUTION':
      return '专业任选替代'
    case 'RECOGNITION':
      return '学分认定'
    default:
      return source
  }
}

async function loadData() {
  loading.value = true
  try {
    const [ledgerData, summaryData, electiveData] = await Promise.all([
      fetchCreditLedger(),
      fetchCreditSummary(),
      fetchPublicElective()
    ])
    ledger.value = ledgerData
    summary.value = summaryData
    publicElective.value = electiveData
  } finally {
    loading.value = false
  }
}

onMounted(loadData)
</script>

<style scoped>
.danger-text {
  color: #f56c6c;
  font-weight: 600;
}
</style>