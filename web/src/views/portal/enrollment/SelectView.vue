<template>
  <div class="page page-container" v-loading="roundsLoading">
    <div class="page-heading">
      <div>
        <h2 class="page-title">选课中心</h2>
        <p class="page-subtitle">
          选择当前开放的选课轮次与教学班。提交前系统会先校验学分上限、时间冲突、先修课与余量等条件。
        </p>
      </div>
      <div class="heading-actions">
        <el-button :loading="offeringsLoading || selectionsLoading" @click="refreshAll">刷新数据</el-button>
      </div>
    </div>

    <el-empty v-if="rounds.length === 0 && !roundsLoading" description="当前没有开放的选课轮次" :image-size="80">
      <el-button type="primary" @click="loadRounds">重新查询</el-button>
    </el-empty>

    <template v-else>
      <div class="round-list">
        <div
          v-for="item in rounds"
          :key="item.id"
          class="round-card"
          :class="{ active: item.id === activeRoundId }"
          @click="selectRound(item.id)"
        >
          <div class="round-top">
            <span class="round-name">{{ item.roundName || item.roundCode || '未命名轮次' }}</span>
            <el-tag :type="roundStatusMeta(item.status).tag" effect="plain">
              {{ roundStatusMeta(item.status).label }}
            </el-tag>
          </div>
          <div class="round-meta">
            <el-tag size="small" :type="roundModeMeta(item.mode).tag" effect="light">
              {{ roundModeMeta(item.mode).label }}
            </el-tag>
            <span v-if="item.roundType">{{ item.roundType }}</span>
            <span v-if="item.allowWithdraw">可退选</span>
          </div>
          <p class="round-time">
            <span>选课时间：{{ item.startTime || '—' }} 至 {{ item.endTime || '—' }}</span>
            <span v-if="item.lotteryTime">抽签时间：{{ item.lotteryTime }}</span>
          </p>
        </div>
      </div>

      <el-alert
        v-if="isLottery"
        class="tip"
        type="warning"
        :closable="false"
        show-icon
        title="当前为抽签轮次：每个教学班需要填写 1-5 的志愿序号，抽签结束后公布中签结果。"
      />
      <el-alert
        v-else
        class="tip"
        type="info"
        :closable="false"
        show-icon
        title="当前为先到先得轮次：余量充足时提交即可选中，请留意时间冲突与学分上限。"
      />

      <div class="toolbar">
        <el-input
          v-model="keyword"
          class="keyword"
          placeholder="搜索课程号 / 课程名 / 教师"
          clearable
          @keyup.enter="loadOfferings"
          @clear="loadOfferings"
        />
        <el-button type="primary" :loading="offeringsLoading" @click="loadOfferings">查询教学班</el-button>
        <span class="muted">
          共 {{ offerings.length }} 个教学班<span v-if="currentRound"> · {{ currentRound.roundName }}</span>
        </span>
      </div>

      <el-card class="section-card" shadow="never">
        <template #header>
          <div class="card-header">
            <span>可选教学班</span>
            <span class="muted">已选 {{ selectedCount }} 门 · 合计 {{ selectedCredits }} 学分</span>
          </div>
        </template>
        <el-table :data="offerings" v-loading="offeringsLoading" border stripe size="small" empty-text="暂无教学班数据">
          <el-table-column prop="courseCode" label="课程号" width="110" />
          <el-table-column label="课程" min-width="200">
            <template #default="{ row }">
              <div class="cell-main">{{ row.courseName }}</div>
              <div class="cell-sub">
                {{ row.classCode || row.className || '—' }} · {{ row.credit }} 学分
              </div>
            </template>
          </el-table-column>
          <el-table-column prop="teacherNames" label="教师" min-width="130" show-overflow-tooltip>
            <template #default="{ row }">{{ row.teacherNames || '待安排' }}</template>
          </el-table-column>
          <el-table-column prop="timeText" label="时间地点" min-width="200" show-overflow-tooltip>
            <template #default="{ row }">{{ row.timeText || '未安排' }}</template>
          </el-table-column>
          <el-table-column label="容量" width="110" align="center">
            <template #default="{ row }">{{ row.selectedCount }} / {{ row.capacity }}</template>
          </el-table-column>
          <el-table-column label="余量" width="90" align="center">
            <template #default="{ row }">
              <span :class="row.available > 0 ? 'available' : 'danger-text'">{{ row.available }}</span>
            </template>
          </el-table-column>
          <el-table-column label="状态" width="110" align="center">
            <template #default="{ row }">
              <el-tag v-if="row.conflict" type="danger" size="small" effect="plain">
                {{ row.conflictText || '时间冲突' }}
              </el-tag>
              <span v-else class="muted">{{ row.available > 0 ? '可选' : '已满' }}</span>
            </template>
          </el-table-column>
          <el-table-column label="操作" width="130" align="center" fixed="right">
            <template #default="{ row }">
              <el-button
                link
                type="primary"
                :disabled="row.available <= 0"
                :loading="checkingClassId === row.classId"
                @click="handleSelect(row)"
              >
                {{ isLottery ? '填报志愿' : '选课' }}
              </el-button>
            </template>
          </el-table-column>
        </el-table>
      </el-card>

      <el-card class="section-card" shadow="never">
        <template #header>
          <div class="card-header">
            <span>本学期已选</span>
            <span class="muted">如需退选，请前往「我的选课」提交退选申请</span>
          </div>
        </template>
        <el-table :data="selections" v-loading="selectionsLoading" border stripe size="small" empty-text="尚未选课">
          <el-table-column label="课程" min-width="200">
            <template #default="{ row }">
              <div class="cell-main">{{ row.courseName }}</div>
              <div class="cell-sub">{{ row.classCode || '—' }}</div>
            </template>
          </el-table-column>
          <el-table-column prop="teacherNames" label="教师" min-width="130" show-overflow-tooltip>
            <template #default="{ row }">{{ row.teacherNames || '—' }}</template>
          </el-table-column>
          <el-table-column prop="timeText" label="时间地点" min-width="200" show-overflow-tooltip>
            <template #default="{ row }">{{ row.timeText || '未安排' }}</template>
          </el-table-column>
          <el-table-column prop="credit" label="学分" width="80" align="center" />
          <el-table-column label="选课类型" width="110" align="center">
            <template #default="{ row }">{{ applyTypeMeta(row.applyType).label }}</template>
          </el-table-column>
          <el-table-column label="状态" width="110" align="center">
            <template #default="{ row }">
              <el-tag :type="selectionStatusMeta(row.status).tag" size="small" effect="plain">
                {{ selectionStatusMeta(row.status).label }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column label="志愿 / 候补" width="130" align="center">
            <template #default="{ row }">{{ selectionFlag(row) }}</template>
          </el-table-column>
        </el-table>
      </el-card>
    </template>

    <el-dialog v-model="choiceVisible" title="填报抽签志愿" width="440px" destroy-on-close @closed="resetChoice">
      <p class="muted dialog-course">课程：{{ pendingOffering?.courseName || '—' }}</p>
      <el-form label-width="90px">
        <el-form-item label="志愿序号">
          <el-select v-model="choiceNo" style="width: 100%">
            <el-option v-for="seq in 5" :key="seq" :label="`第 ${seq} 志愿`" :value="seq" />
          </el-select>
        </el-form-item>
      </el-form>
      <el-alert
        type="info"
        :closable="false"
        show-icon
        title="志愿序号 1 为最优先，抽签时按轮次规则依次录取，请结合上课时间合理排序。"
      />
      <template #footer>
        <el-button @click="choiceVisible = false">取消</el-button>
        <el-button type="primary" :loading="checkingClassId !== ''" @click="confirmChoice">提交志愿</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  applyTypeMeta,
  checkSelection,
  createSelection,
  fetchActiveRounds,
  fetchOfferings,
  fetchSelections,
  roundModeMeta,
  roundStatusMeta,
  selectionStatusMeta,
  type OfferingRecord,
  type RoundRecord,
  type SelectionReason,
  type SelectionRecord
} from '@/api/enrollment'

const rounds = ref<RoundRecord[]>([])
const roundsLoading = ref(false)
const activeRoundId = ref('')
const offerings = ref<OfferingRecord[]>([])
const offeringsLoading = ref(false)
const keyword = ref('')
const selections = ref<SelectionRecord[]>([])
const selectionsLoading = ref(false)
const checkingClassId = ref('')
const choiceVisible = ref(false)
const choiceNo = ref(1)
const pendingOffering = ref<OfferingRecord | null>(null)

const currentRound = computed<RoundRecord | undefined>(() =>
  rounds.value.find((item) => item.id === activeRoundId.value)
)
const isLottery = computed(() => currentRound.value?.mode === 'LOTTERY')
const selectedCount = computed(
  () => selections.value.filter((item) => item.status === 'SELECTED').length
)
const selectedCredits = computed(() => {
  const total = selections.value
    .filter((item) => item.status === 'SELECTED')
    .reduce((sum, item) => sum + Number(item.credit || 0), 0)
  return total.toFixed(1)
})

async function loadRounds(): Promise<void> {
  roundsLoading.value = true
  try {
    rounds.value = await fetchActiveRounds()
    if (!activeRoundId.value || !rounds.value.some((item) => item.id === activeRoundId.value)) {
      activeRoundId.value = rounds.value[0]?.id ?? ''
    }
    await Promise.all([loadOfferings(), loadSelections()])
  } catch {
    rounds.value = []
  } finally {
    roundsLoading.value = false
  }
}

async function loadOfferings(): Promise<void> {
  if (!activeRoundId.value) {
    offerings.value = []
    return
  }
  offeringsLoading.value = true
  try {
    offerings.value = await fetchOfferings({
      roundId: activeRoundId.value,
      termId: currentRound.value?.termId || undefined,
      keyword: keyword.value.trim() || undefined
    })
  } catch {
    offerings.value = []
  } finally {
    offeringsLoading.value = false
  }
}

async function loadSelections(): Promise<void> {
  selectionsLoading.value = true
  try {
    selections.value = await fetchSelections()
  } catch {
    selections.value = []
  } finally {
    selectionsLoading.value = false
  }
}

async function refreshAll(): Promise<void> {
  await Promise.all([loadOfferings(), loadSelections()])
}

function selectRound(id: string): void {
  if (activeRoundId.value === id) return
  activeRoundId.value = id
  keyword.value = ''
  void loadOfferings()
}

function selectionFlag(row: SelectionRecord): string {
  if (row.status === 'WAITLIST' && row.waitNo > 0) return `候补第 ${row.waitNo} 位`
  if (row.choiceNo > 0) return `第 ${row.choiceNo} 志愿`
  return '—'
}

function escapeHtml(text: string): string {
  return text.replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;')
}

function showReasons(row: OfferingRecord, reasons: SelectionReason[]): void {
  const list = reasons.length > 0 ? reasons : [{ code: '', message: '选课条件校验未通过' }]
  const content = list.map((item) => `· ${escapeHtml(item.message || item.code)}`).join('<br/>')
  const html = `<div style="line-height:1.7">课程：<strong>${escapeHtml(row.courseName)}</strong><br/>${content}</div>`
  void ElMessageBox.alert(html, '选课条件未通过', {
    dangerouslyUseHTMLString: true,
    confirmButtonText: '知道了',
    type: 'warning'
  }).catch(() => undefined)
}

async function handleSelect(row: OfferingRecord): Promise<void> {
  if (checkingClassId.value) return
  if (row.available <= 0) {
    ElMessage.warning('该教学班余量为 0，暂不可选')
    return
  }
  checkingClassId.value = row.classId
  try {
    const result = await checkSelection({
      roundId: activeRoundId.value,
      classId: row.classId,
      applyType: 'NORMAL',
      choiceNo: isLottery.value ? 1 : undefined
    })
    if (!result.pass || result.reasons.length > 0) {
      showReasons(row, result.reasons)
      return
    }
    if (isLottery.value) {
      pendingOffering.value = row
      choiceNo.value = 1
      choiceVisible.value = true
      return
    }
    await confirmCreate(row, undefined, result.creditAfter, result.available)
  } catch {
    // 错误提示由 HTTP 拦截器统一处理
  } finally {
    checkingClassId.value = ''
  }
}

async function confirmChoice(): Promise<void> {
  const row = pendingOffering.value
  if (!row) return
  choiceVisible.value = false
  checkingClassId.value = row.classId
  try {
    const result = await checkSelection({
      roundId: activeRoundId.value,
      classId: row.classId,
      applyType: 'NORMAL',
      choiceNo: choiceNo.value
    })
    if (!result.pass || result.reasons.length > 0) {
      showReasons(row, result.reasons)
      return
    }
    await confirmCreate(row, choiceNo.value, result.creditAfter, result.available)
  } catch {
    // 错误提示由 HTTP 拦截器统一处理
  } finally {
    checkingClassId.value = ''
    pendingOffering.value = null
  }
}

async function confirmCreate(
  row: OfferingRecord,
  choice: number | undefined,
  creditAfter: string,
  available: number
): Promise<void> {
  try {
    await ElMessageBox.confirm(
      `课程：${row.courseName}；教学班：${row.classCode || row.className || '—'}；` +
        `时间：${row.timeText || '未安排'}；选课后学分：${creditAfter || '—'}；班级余量：${available}。`,
      isLottery.value ? '确认填报志愿' : '确认选课',
      { confirmButtonText: isLottery.value ? '提交志愿' : '确认选课', cancelButtonText: '取消', type: 'info' }
    )
  } catch {
    return
  }
  try {
    await createSelection({
      roundId: activeRoundId.value,
      classId: row.classId,
      applyType: 'NORMAL',
      choiceNo: choice
    })
    ElMessage.success(
      isLottery.value
        ? `已提交第 ${choice ?? 1} 志愿，请等待抽签结果`
        : `选课成功：${row.courseName}`
    )
    await Promise.all([loadOfferings(), loadSelections()])
  } catch {
    // 错误提示由 HTTP 拦截器统一处理
  }
}

function resetChoice(): void {
  pendingOffering.value = null
  choiceNo.value = 1
}

onMounted(() => {
  void loadRounds()
})
</script>

<style scoped>
.heading-actions {
  display: flex;
  gap: 10px;
}

.round-list {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(280px, 1fr));
  gap: 14px;
  margin-bottom: 16px;
}

.round-card {
  padding: 16px 18px;
  border-radius: 16px;
  border: 1px solid var(--jwc-border);
  background: #ffffff;
  box-shadow: 0 8px 22px rgba(24, 47, 92, 0.06);
  cursor: pointer;
  transition: transform 0.18s ease, box-shadow 0.18s ease, border-color 0.18s ease;
}

.round-card:hover {
  transform: translateY(-2px);
  box-shadow: 0 16px 32px rgba(24, 47, 92, 0.12);
}

.round-card.active {
  border-color: var(--jwc-brand);
  background: linear-gradient(135deg, rgba(47, 107, 255, 0.08), rgba(20, 184, 212, 0.06)), #ffffff;
  box-shadow: 0 16px 34px rgba(47, 107, 255, 0.18);
}

.round-top {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
}

.round-name {
  font-weight: 600;
  color: var(--jwc-ink);
}

.round-meta {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px;
  margin: 10px 0 6px;
  font-size: 12px;
  color: var(--jwc-muted);
}

.round-time {
  display: flex;
  flex-direction: column;
  gap: 2px;
  margin: 4px 0 0;
  font-size: 12px;
  color: var(--jwc-muted);
}

.tip {
  margin-bottom: 16px;
}

.keyword {
  width: 320px;
}

.cell-main {
  font-weight: 600;
  color: var(--jwc-ink);
}

.cell-sub {
  margin-top: 2px;
  font-size: 12px;
  color: var(--jwc-muted);
}

.available {
  color: #0f9f6e;
  font-weight: 600;
}

.dialog-course {
  margin: 0 0 12px;
}

@media (max-width: 900px) {
  .keyword {
    width: 100%;
  }

  .round-list {
    grid-template-columns: 1fr;
  }
}
</style>