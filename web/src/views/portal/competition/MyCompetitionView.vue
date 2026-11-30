<template>
  <div class="page page-container">
    <header class="page-heading">
      <div>
        <h2 class="page-title">我的竞赛</h2>
        <p class="page-subtitle">查看竞赛报名审核进度、获奖记录以及已认定的竞赛学分。</p>
      </div>
      <div class="heading-actions">
        <el-button type="primary" @click="goCompetitionList">
          <el-icon><Search /></el-icon>
          去报名
        </el-button>
      </div>
    </header>

    <el-card class="section-card" shadow="never">
      <el-tabs v-model="activeTab">
        <el-tab-pane label="我的报名" name="registrations">
          <el-table
            v-loading="loading.registrations"
            :data="registrations"
            stripe
            empty-text="暂无报名记录"
          >
            <el-table-column label="竞赛" min-width="220">
              <template #default="{ row }">
                <div class="cell-main">{{ row.competitionName || '-' }}</div>
                <div class="cell-sub">
                  {{ competitionTypeStatus(row.competitionType).label }} ·
                  {{ competitionLevelStatus(row.competitionLevel).label }}
                  <span v-if="row.competitionDate"> · {{ row.competitionDate }}</span>
                </div>
              </template>
            </el-table-column>
            <el-table-column label="团队" min-width="150">
              <template #default="{ row }">
                <div>{{ row.teamName || '个人参赛' }}</div>
                <el-tag :type="teamRoleStatus(row.teamRole).type" effect="plain" size="small">
                  {{ teamRoleStatus(row.teamRole).label }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column label="指导教师" width="120">
              <template #default="{ row }">{{ row.advisorTeacherName || '-' }}</template>
            </el-table-column>
            <el-table-column label="报名时间" width="160">
              <template #default="{ row }">{{ formatDateTime(row.applyTime) }}</template>
            </el-table-column>
            <el-table-column label="状态" width="100">
              <template #default="{ row }">
                <el-tag :type="registrationStatusStatus(row.status).type" effect="light" size="small">
                  {{ registrationStatusStatus(row.status).label }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column label="审核意见" min-width="160">
              <template #default="{ row }">
                <span class="cell-sub">{{ row.auditComment || '—' }}</span>
              </template>
            </el-table-column>
            <el-table-column label="操作" width="110" fixed="right">
              <template #default="{ row }">
                <el-button
                  v-if="row.status === 'PENDING' || row.status === 'APPROVED'"
                  link
                  type="danger"
                  @click="cancelRegistration(row)"
                >
                  取消报名
                </el-button>
                <span v-else class="cell-sub">—</span>
              </template>
            </el-table-column>
          </el-table>
        </el-tab-pane>

        <el-tab-pane label="我的获奖" name="awards">
          <el-table v-loading="loading.awards" :data="awards" stripe empty-text="暂无获奖记录">
            <el-table-column label="竞赛" min-width="220">
              <template #default="{ row }">
                <div class="cell-main">{{ row.competitionName || '-' }}</div>
                <div class="cell-sub">
                  {{ competitionTypeStatus(row.competitionType).label }} ·
                  {{ competitionLevelStatus(row.competitionLevel).label }}
                </div>
              </template>
            </el-table-column>
            <el-table-column label="奖项" width="140">
              <template #default="{ row }">
                <el-tag :type="awardLevelStatus(row.awardLevel).type" effect="light" size="small">
                  {{ awardLevelStatus(row.awardLevel).label }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column prop="awardName" label="奖项名称" min-width="180">
              <template #default="{ row }">{{ row.awardName || '-' }}</template>
            </el-table-column>
            <el-table-column label="获奖日期" width="120">
              <template #default="{ row }">{{ row.awardDate || '-' }}</template>
            </el-table-column>
            <el-table-column label="证书编号" width="150">
              <template #default="{ row }">{{ row.certificateNo || '-' }}</template>
            </el-table-column>
            <el-table-column label="审核状态" width="100">
              <template #default="{ row }">
                <el-tag :type="awardStatusStatus(row.status).type" effect="light" size="small">
                  {{ awardStatusStatus(row.status).label }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column label="学分折算" width="150">
              <template #default="{ row }">
                <el-tag v-if="row.creditGenerated" type="success" effect="light" size="small">
                  {{ creditGeneratedLabel(true, row.credit) }}
                </el-tag>
                <el-tag v-else type="info" effect="plain" size="small">未折算</el-tag>
              </template>
            </el-table-column>
          </el-table>
        </el-tab-pane>

        <el-tab-pane label="竞赛认定学分" name="credits">
          <div class="credit-summary">
            <div class="summary-item">
              <span class="label">累计认定学分</span>
              <span class="value primary">{{ totalCredits }}</span>
            </div>
            <div class="summary-item">
              <span class="label">认定记录</span>
              <span class="value">{{ credits.length }}</span>
            </div>
          </div>
          <el-table v-loading="loading.credits" :data="credits" stripe empty-text="暂无竞赛学分认定记录">
            <el-table-column label="竞赛 / 认定项目" min-width="220">
              <template #default="{ row }">
                <div class="cell-main">{{ row.competitionName || row.title || '-' }}</div>
                <div v-if="row.awardName" class="cell-sub">{{ row.awardName }}</div>
              </template>
            </el-table-column>
            <el-table-column label="奖项等级" width="110">
              <template #default="{ row }">
                <el-tag v-if="row.awardLevel" :type="awardLevelStatus(row.awardLevel).type" effect="plain" size="small">
                  {{ awardLevelStatus(row.awardLevel).label }}
                </el-tag>
                <span v-else class="cell-sub">—</span>
              </template>
            </el-table-column>
            <el-table-column label="认定学分" width="100" align="center">
              <template #default="{ row }">
                <span class="credit-value">{{ row.credits || '-' }}</span>
              </template>
            </el-table-column>
            <el-table-column label="认定类别" width="140">
              <template #default="{ row }">{{ row.categoryName || '-' }}</template>
            </el-table-column>
            <el-table-column label="状态" width="100">
              <template #default="{ row }">
                <el-tag :type="creditStatusMeta(row.status).type" effect="light" size="small">
                  {{ creditStatusMeta(row.status).label }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column label="认定时间" width="160">
              <template #default="{ row }">{{ formatDateTime(row.createTime) }}</template>
            </el-table-column>
          </el-table>
        </el-tab-pane>
      </el-tabs>
    </el-card>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Search } from '@element-plus/icons-vue'
import {
  cancelCompetitionRegistration,
  fetchMyAwards,
  fetchMyCompetitionCredits,
  fetchMyRegistrations
} from '@/api/competitions'
import type { AwardRow, MyCreditRow, RegistrationRow } from '@/api/competitions'
import { formatDateTime } from '@/utils/teachingLabels'
import type { StatusMeta } from '@/utils/competitionLabels'
import {
  awardLevelStatus,
  awardStatusStatus,
  competitionLevelStatus,
  competitionTypeStatus,
  creditGeneratedLabel,
  registrationStatusStatus,
  teamRoleStatus
} from '@/utils/competitionLabels'

defineOptions({ name: 'MyCompetitionView' })

const router = useRouter()

const activeTab = ref('registrations')
const loading = reactive({ registrations: false, awards: false, credits: false })
const registrations = ref<RegistrationRow[]>([])
const awards = ref<AwardRow[]>([])
const credits = ref<MyCreditRow[]>([])

const totalCredits = computed(() => {
  const total = credits.value.reduce((sum, item) => {
    const value = Number(item.credits)
    return sum + (Number.isFinite(value) ? value : 0)
  }, 0)
  return total.toFixed(1)
})

function creditStatusMeta(status?: string): StatusMeta {
  const normalized = (status || '').trim().toUpperCase()
  if (['APPROVED', 'CONFIRMED', 'PASS', '1'].includes(normalized)) {
    return { label: '已认定', type: 'success' }
  }
  if (['PENDING', 'AUDITING', '0'].includes(normalized)) {
    return { label: '审核中', type: 'warning' }
  }
  if (['REJECTED', 'INVALID', '2'].includes(normalized)) {
    return { label: '未通过', type: 'info' }
  }
  return { label: status || '已认定', type: 'success' }
}

async function loadRegistrations() {
  loading.registrations = true
  try {
    registrations.value = await fetchMyRegistrations()
  } catch {
    // 错误提示由 http 层统一处理
  } finally {
    loading.registrations = false
  }
}

async function loadAwards() {
  loading.awards = true
  try {
    awards.value = await fetchMyAwards()
  } catch {
    // 错误提示由 http 层统一处理
  } finally {
    loading.awards = false
  }
}

async function loadCredits() {
  loading.credits = true
  try {
    credits.value = await fetchMyCompetitionCredits()
  } catch {
    // 错误提示由 http 层统一处理
  } finally {
    loading.credits = false
  }
}

async function cancelRegistration(row: RegistrationRow) {
  const confirmed = await ElMessageBox.confirm(
    `确定取消「${row.competitionName || '该竞赛'}」的报名吗？`,
    '取消报名',
    { type: 'warning', confirmButtonText: '取消报名', cancelButtonText: '再想想' }
  )
    .then(() => true)
    .catch(() => false)
  if (!confirmed) return

  try {
    await cancelCompetitionRegistration(row.id)
    ElMessage.success('报名已取消')
    await loadRegistrations()
  } catch {
    // 错误提示由 http 层统一处理
  }
}

function goCompetitionList() {
  void router.push('/portal/competitions')
}

onMounted(async () => {
  await Promise.all([loadRegistrations(), loadAwards(), loadCredits()])
})
</script>

<style scoped>
.page {
  padding-bottom: 40px;
}

.cell-main {
  font-weight: 600;
  color: var(--jwc-ink);
}

.cell-sub {
  font-size: 12px;
  color: var(--jwc-muted);
}

.credit-value {
  font-weight: 600;
  color: var(--jwc-brand-deep);
}

.credit-summary {
  display: flex;
  align-items: center;
  gap: 32px;
  padding: 14px 18px;
  margin-bottom: 16px;
  border-radius: 14px;
  background: var(--jwc-bg);
}

.credit-summary .summary-item {
  display: flex;
  flex-direction: column;
  gap: 4px;
}

.credit-summary .label {
  font-size: 12px;
  color: var(--jwc-muted);
}

.credit-summary .value {
  font-size: 20px;
  font-weight: 700;
  color: var(--jwc-ink);
}

.credit-summary .value.primary {
  color: var(--jwc-brand);
}
</style>