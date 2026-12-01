<template>
  <div class="page-wrap">
    <div class="page-heading">
      <div>
        <h2 class="page-title">统一申请与审批中心</h2>
        <p class="page-subtitle">流程定义、待办审批、实例台账统一在此处理。</p>
      </div>
      <el-tag effect="plain" type="info">模块 9 · WORKFLOW</el-tag>
    </div>

    <el-row :gutter="16" class="stat-row">
      <el-col :xs="12" :sm="6">
        <div class="summary-item"><span>待办任务</span><strong>{{ todo.length }}</strong></div>
      </el-col>
      <el-col :xs="12" :sm="6">
        <div class="summary-item"><span>已办任务</span><strong>{{ done.length }}</strong></div>
      </el-col>
      <el-col :xs="12" :sm="6">
        <div class="summary-item"><span>流程定义</span><strong>{{ definitions.length }}</strong></div>
      </el-col>
      <el-col :xs="12" :sm="6">
        <div class="summary-item"><span>流程实例</span><strong>{{ instances.length }}</strong></div>
      </el-col>
    </el-row>

    <el-card shadow="never" class="main-card">
      <el-tabs v-model="tab">
        <el-tab-pane label="待办审批" name="todo">
          <el-table v-loading="loading" :data="todo" stripe>
            <el-table-column prop="instanceNo" label="流程编号" width="180" />
            <el-table-column prop="title" label="申请事项" min-width="180" />
            <el-table-column prop="businessType" label="业务类型" width="200" />
            <el-table-column prop="nodeCode" label="当前节点" width="150" />
            <el-table-column prop="submitTime" label="提交时间" width="170" />
            <el-table-column label="操作" width="190" fixed="right">
              <template #default="{ row }">
                <el-button type="primary" link @click="openAudit(row, 'approve')">通过</el-button>
                <el-button type="danger" link @click="openAudit(row, 'reject')">驳回</el-button>
              </template>
            </el-table-column>
          </el-table>
          <el-empty v-if="!loading && todo.length === 0" description="暂无待办，审批已清空" />
        </el-tab-pane>

        <el-tab-pane label="已办" name="done">
          <el-table v-loading="loading" :data="done" stripe>
            <el-table-column prop="instanceNo" label="流程编号" width="180" />
            <el-table-column prop="title" label="申请事项" min-width="180" />
            <el-table-column prop="nodeCode" label="处理节点" width="150" />
            <el-table-column prop="instanceStatus" label="流程状态" width="130" />
            <el-table-column prop="submitTime" label="提交时间" width="170" />
          </el-table>
        </el-tab-pane>

        <el-tab-pane label="流程定义" name="definitions">
          <el-table v-loading="loading" :data="definitions" stripe>
            <el-table-column prop="flowCode" label="流程编码" width="220" />
            <el-table-column prop="flowName" label="流程名称" min-width="180" />
            <el-table-column prop="businessType" label="业务类型" width="200" />
            <el-table-column prop="nodeCount" label="节点数" width="90" />
            <el-table-column prop="status" label="状态" width="100">
              <template #default="{ row }">
                <el-tag :type="row.status === 1 ? 'success' : 'info'">{{ row.status === 1 ? '启用' : '停用' }}</el-tag>
              </template>
            </el-table-column>
            <el-table-column label="操作" width="150" fixed="right">
              <template #default="{ row }">
                <el-button type="primary" link @click="openDefinition(row)">查看节点</el-button>
              </template>
            </el-table-column>
          </el-table>
        </el-tab-pane>

        <el-tab-pane label="流程实例" name="instances">
          <el-form inline class="filters">
            <el-form-item label="状态">
              <el-select v-model="instanceStatus" clearable placeholder="全部" style="width: 140px" @change="loadInstances">
                <el-option label="审批中" value="PENDING" />
                <el-option label="已通过" value="APPROVED" />
                <el-option label="已驳回" value="REJECTED" />
                <el-option label="已撤回" value="WITHDRAWN" />
              </el-select>
            </el-form-item>
          </el-form>
          <el-table v-loading="loading" :data="instances" stripe>
            <el-table-column prop="instanceNo" label="流程编号" width="190" />
            <el-table-column prop="title" label="申请事项" min-width="180" />
            <el-table-column prop="businessType" label="业务类型" width="200" />
            <el-table-column prop="status" label="状态" width="110" />
            <el-table-column prop="submitTime" label="提交时间" width="170" />
            <el-table-column label="操作" width="150" fixed="right">
              <template #default="{ row }">
                <el-button type="primary" link @click="openInstance(row)">查看进度</el-button>
              </template>
            </el-table-column>
          </el-table>
        </el-tab-pane>
      </el-tabs>
    </el-card>

    <el-dialog v-model="auditDialog" :title="auditAction === 'approve' ? '审批通过' : '审批驳回'" width="520px">
      <el-form label-width="90px">
        <el-form-item label="申请事项"><el-input :model-value="currentTask?.title" disabled /></el-form-item>
        <el-form-item label="审批意见">
          <el-input v-model="auditComment" type="textarea" :rows="4" maxlength="500" show-word-limit />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="auditDialog = false">取消</el-button>
        <el-button :type="auditAction === 'approve' ? 'primary' : 'danger'" :loading="submitting" @click="submitAudit">
          确认{{ auditAction === 'approve' ? '通过' : '驳回' }}
        </el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="instanceDialog" title="流程进度" width="760px">
      <el-descriptions :column="2" border>
        <el-descriptions-item label="流程编号">{{ currentInstance?.instanceNo }}</el-descriptions-item>
        <el-descriptions-item label="申请事项">{{ currentInstance?.title }}</el-descriptions-item>
        <el-descriptions-item label="当前状态">{{ currentInstance?.status }}</el-descriptions-item>
        <el-descriptions-item label="提交时间">{{ currentInstance?.submitTime }}</el-descriptions-item>
      </el-descriptions>
      <el-timeline v-if="records.length" class="timeline">
        <el-timeline-item v-for="item in records" :key="String(item.id)" :timestamp="String(item.operateTime || '')">
          {{ item.action }} · {{ item.operatorName || item.operatorId || '' }} {{ item.comment || '' }}
        </el-timeline-item>
      </el-timeline>
      <el-empty v-else description="暂无流转记录" />
    </el-dialog>

    <el-dialog v-model="definitionDialog" title="流程节点" width="680px">
      <el-descriptions v-if="currentDefinition" :column="2" border>
        <el-descriptions-item label="流程编码">{{ currentDefinition.flowCode }}</el-descriptions-item>
        <el-descriptions-item label="流程名称">{{ currentDefinition.flowName }}</el-descriptions-item>
      </el-descriptions>
      <el-table :data="definitionNodes" class="node-table">
        <el-table-column prop="nodeOrder" label="顺序" width="70" />
        <el-table-column prop="nodeCode" label="节点编码" width="180" />
        <el-table-column prop="nodeName" label="节点名称" />
        <el-table-column prop="approverType" label="审批人类型" width="130" />
        <el-table-column prop="approverValue" label="审批角色" width="160" />
      </el-table>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  approveTask,
  fetchDefinitionDetail,
  fetchDefinitions,
  fetchDoneTasks,
  fetchInstanceDetail,
  fetchInstanceRecords,
  fetchInstances,
  fetchTodoTasks,
  rejectTask,
  type WorkflowDefinition,
  type WorkflowInstance,
  type WorkflowTask
} from '@/api/workflow'

const tab = ref('todo')
const loading = ref(false)
const submitting = ref(false)
const todo = ref<WorkflowTask[]>([])
const done = ref<WorkflowTask[]>([])
const definitions = ref<WorkflowDefinition[]>([])
const instances = ref<WorkflowInstance[]>([])
const instanceStatus = ref('')
const auditDialog = ref(false)
const auditAction = ref<'approve' | 'reject'>('approve')
const auditComment = ref('同意')
const currentTask = ref<WorkflowTask | null>(null)
const instanceDialog = ref(false)
const currentInstance = ref<WorkflowInstance | null>(null)
const records = ref<Record<string, unknown>[]>([])
const definitionDialog = ref(false)
const currentDefinition = ref<WorkflowDefinition | null>(null)
const definitionNodes = ref<Record<string, unknown>[]>([])

async function loadAll() {
  loading.value = true
  try {
    const [todoList, doneList, definitionPage, instancePage] = await Promise.all([
      fetchTodoTasks(),
      fetchDoneTasks(),
      fetchDefinitions({ pageNum: 1, pageSize: 50 }),
      fetchInstances({ pageNum: 1, pageSize: 50, status: instanceStatus.value || undefined })
    ])
    todo.value = todoList
    done.value = doneList
    definitions.value = definitionPage.records
    instances.value = instancePage.records
  } finally {
    loading.value = false
  }
}

async function loadInstances() {
  const page = await fetchInstances({ pageNum: 1, pageSize: 50, status: instanceStatus.value || undefined })
  instances.value = page.records
}

function openAudit(row: WorkflowTask, action: 'approve' | 'reject') {
  currentTask.value = row
  auditAction.value = action
  auditComment.value = action === 'approve' ? '同意' : ''
  auditDialog.value = true
}

async function submitAudit() {
  if (!currentTask.value) return
  if (auditAction.value === 'reject' && !auditComment.value.trim()) {
    ElMessage.warning('驳回必须填写审批意见')
    return
  }
  submitting.value = true
  try {
    if (auditAction.value === 'approve') {
      await approveTask(currentTask.value.taskId, auditComment.value)
    } else {
      await rejectTask(currentTask.value.taskId, auditComment.value)
    }
    ElMessage.success('审批已提交')
    auditDialog.value = false
    await loadAll()
  } finally {
    submitting.value = false
  }
}

async function openInstance(row: WorkflowInstance) {
  currentInstance.value = row
  instanceDialog.value = true
  records.value = []
  try {
    currentInstance.value = (await fetchInstanceDetail(row.id)) as unknown as WorkflowInstance
    records.value = await fetchInstanceRecords(row.id)
  } catch {
    ElMessage.error('流程详情加载失败')
  }
}

async function openDefinition(row: WorkflowDefinition) {
  currentDefinition.value = row
  definitionNodes.value = []
  definitionDialog.value = true
  try {
    const detail = await fetchDefinitionDetail(row.id)
    currentDefinition.value = detail
    definitionNodes.value = (detail.nodes ?? []) as unknown as Record<string, unknown>[]
  } catch {
    definitionNodes.value = []
  }
}

onMounted(loadAll)
</script>

<style scoped>
.page-wrap { max-width: 100%; margin: 0 auto; padding: 0 10px 20px; box-sizing: border-box; }
.page-heading { display: flex; align-items: flex-start; justify-content: space-between; margin-bottom: 20px; }
.page-title { margin: 0; font-size: 24px; color: var(--jwc-ink); }
.page-subtitle { margin: 6px 0 0; color: var(--jwc-muted); font-size: 13px; }
.stat-row { margin-bottom: 18px; margin-left: 0 !important; margin-right: 0 !important; }
.summary-item { background: #fff; border: 1px solid var(--jwc-border); border-radius: 14px; padding: 16px 18px; display: flex; flex-direction: column; gap: 6px; }
.summary-item span { color: var(--jwc-muted); font-size: 12px; }
.summary-item strong { font-size: 26px; color: var(--jwc-ink); }
.main-card { border-radius: 18px; }
.filters { margin-bottom: 4px; }
.timeline { margin-top: 18px; padding-left: 6px; }
.node-table { margin-top: 14px; }
</style>