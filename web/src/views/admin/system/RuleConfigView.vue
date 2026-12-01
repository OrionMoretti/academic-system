<template>
  <div class="page">
    <div class="page-heading">
      <div>
        <h2 class="page-title">规则参数</h2>
        <p class="page-subtitle">学制、毕业学分、绩点、预警、收费等制度参数集中配置；改参数不改代码，修改留痕可追溯。</p>
      </div>
    </div>

    <el-card shadow="never" class="toolbar-card">
      <el-form inline>
        <el-form-item label="规则组">
          <el-select v-model="query.group" clearable placeholder="全部规则组" style="width: 180px" @change="search">
            <el-option v-for="g in groups" :key="g" :label="groupText(g)" :value="g" />
          </el-select>
        </el-form-item>
        <el-form-item label="关键字">
          <el-input v-model="query.keyword" clearable placeholder="参数键/名称" style="width: 240px" @keyup.enter="search" />
        </el-form-item>
        <el-form-item>
          <el-button type="primary" @click="search">查询</el-button>
          <el-button @click="reset">重置</el-button>
        </el-form-item>
      </el-form>
    </el-card>

    <el-card shadow="never">
      <el-table v-loading="loading" :data="rows" stripe>
        <el-table-column prop="ruleGroup" label="规则组" width="120">
          <template #default="{ row }">{{ groupText(row.ruleGroup) }}</template>
        </el-table-column>
        <el-table-column prop="configKey" label="参数键" min-width="210" show-overflow-tooltip />
        <el-table-column prop="configName" label="参数名称" min-width="190" show-overflow-tooltip />
        <el-table-column prop="configValue" label="当前值" min-width="150">
          <template #default="{ row }">
            <span class="value">{{ row.configValue }}</span>
            <span v-if="row.unit" class="unit">{{ row.unit }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="valueType" label="类型" width="90" />
        <el-table-column prop="version" label="版本" width="80" />
        <el-table-column prop="editable" label="可改" width="80">
          <template #default="{ row }">
            <el-tag :type="row.editable === 1 ? 'success' : 'info'" size="small">{{ row.editable === 1 ? '是' : '否' }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="updateTime" label="更新时间" width="170" />
        <el-table-column label="操作" width="170" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" :disabled="row.editable !== 1" @click="openEdit(row)">修改</el-button>
            <el-button link type="primary" @click="openHistory(row)">历史</el-button>
          </template>
        </el-table-column>
      </el-table>
      <el-pagination
        v-model:current-page="query.pageNum"
        v-model:page-size="query.pageSize"
        class="pager"
        layout="total, sizes, prev, pager, next"
        :total="total"
        :page-sizes="[10, 20, 50, 100]"
        @change="load"
      />
    </el-card>

    <el-dialog v-model="dialog.visible" title="修改规则参数" width="560px" destroy-on-close>
      <el-alert type="warning" :closable="false" show-icon class="mb14">
        规则参数会影响后续业务判定；历史成绩、已审批结果不会自动重算。请填写修改原因。
      </el-alert>
      <el-form ref="formRef" :model="form" :rules="rules" label-width="100px">
        <el-form-item label="参数名称">
          <el-input :model-value="dialog.configName" disabled />
        </el-form-item>
        <el-form-item label="参数键">
          <el-input :model-value="dialog.configKey" disabled />
        </el-form-item>
        <el-form-item label="当前值">
          <el-input :model-value="dialog.oldValue" disabled />
        </el-form-item>
        <el-form-item label="新值" prop="configValue">
          <el-input v-model="form.configValue" maxlength="500" />
        </el-form-item>
        <el-form-item label="修改原因" prop="changeReason">
          <el-input v-model="form.changeReason" type="textarea" :rows="3" maxlength="500" show-word-limit />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialog.visible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submit">确认修改</el-button>
      </template>
    </el-dialog>

    <el-drawer v-model="history.visible" title="参数修改历史" size="620px" destroy-on-close>
      <el-timeline v-if="history.rows.length">
        <el-timeline-item v-for="item in history.rows" :key="item.id" :timestamp="item.operateTime" placement="top">
          <div class="history-item">
            <div class="history-key">{{ item.configKey }}</div>
            <div class="history-change"><span class="old">{{ item.oldValue }}</span> → <span class="new">{{ item.newValue }}</span></div>
            <div class="history-reason">原因：{{ item.changeReason }}</div>
          </div>
        </el-timeline-item>
      </el-timeline>
      <el-empty v-else description="暂无修改记录" />
    </el-drawer>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, type FormInstance, type FormRules } from 'element-plus'
import { ruleApi, type RuleConfig, type RuleConfigLog } from '@/api/system'

const loading = ref(false)
const saving = ref(false)
const groups = ref<string[]>([])
const rows = ref<RuleConfig[]>([])
const total = ref(0)
const query = reactive({ pageNum: 1, pageSize: 10, group: '', keyword: '' })
const dialog = reactive({ visible: false, id: 0, configName: '', configKey: '', oldValue: '' })
const history = reactive({ visible: false, rows: [] as RuleConfigLog[] })
const formRef = ref<FormInstance>()
const form = reactive({ configValue: '', changeReason: '' })
const rules: FormRules = {
  configValue: [{ required: true, message: '请输入新值', trigger: 'blur' }],
  changeReason: [{ required: true, message: '请填写修改原因', trigger: 'blur' }]
}

const groupNames: Record<string, string> = {
  STUDY: '学制与年限',
  CREDIT: '学分与毕业',
  FEE: '学分收费',
  SELECTION: '选课',
  GRADE: '成绩考核',
  GPA: '绩点',
  EXAM: '考试补缓考',
  EXEMPTION: '免修免听',
  MINOR: '辅修微专业',
  WARNING: '学业预警',
  SCHOLARSHIP: '奖学金',
  SCHEDULE: '排课',
  WORKFLOW: '审批流'
}

function groupText(group: string) {
  return groupNames[group] || group
}

async function load() {
  loading.value = true
  try {
    const res = await ruleApi.page(query)
    rows.value = res.records
    total.value = Number(res.total)
  } finally {
    loading.value = false
  }
}

function search() {
  query.pageNum = 1
  load()
}

function reset() {
  query.group = ''
  query.keyword = ''
  query.pageNum = 1
  load()
}

function openEdit(row: RuleConfig) {
  dialog.id = row.id
  dialog.configName = row.configName
  dialog.configKey = row.configKey
  dialog.oldValue = row.configValue
  form.configValue = row.configValue
  form.changeReason = ''
  dialog.visible = true
}

async function submit() {
  if (!formRef.value) return
  await formRef.value.validate()
  saving.value = true
  try {
    await ruleApi.update(dialog.id, { ...form })
    ElMessage.success('参数已修改并记录历史')
    dialog.visible = false
    await load()
  } finally {
    saving.value = false
  }
}

async function openHistory(row: RuleConfig) {
  history.rows = await ruleApi.history(row.id)
  history.visible = true
}

onMounted(async () => {
  groups.value = await ruleApi.groups()
  await load()
})
</script>

<style scoped>
.value { font-weight: 700; color: var(--jwc-brand-deep); }
.unit { margin-left: 4px; color: var(--jwc-muted); font-size: 12px; }
.mb14 { margin-bottom: 14px; }
.history-item { padding-bottom: 8px; }
.history-key { font-weight: 700; color: var(--jwc-ink); }
.history-change { margin: 8px 0; font-size: 15px; }
.old { color: #98a3b8; text-decoration: line-through; }
.new { color: var(--jwc-brand); font-weight: 700; }
.history-reason { color: var(--jwc-muted); font-size: 13px; }
</style>