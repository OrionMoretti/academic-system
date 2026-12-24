<template>
  <section class="crud-page">
    <div class="crud-toolbar">
      <el-input
        v-model="keyword"
        class="keyword"
        placeholder="输入名称/编号搜索"
        clearable
        @keyup.enter="reload"
        @clear="reload"
      >
        <template #prefix><el-icon><Search /></el-icon></template>
      </el-input>
      <el-button type="primary" :disabled="!canCreate" @click="openCreate">
        <el-icon><Plus /></el-icon> 新增
      </el-button>
      <slot name="extra" />
    </div>

    <el-table v-loading="loading" :data="rows" class="data-table" stripe>
      <el-table-column
        v-for="col in columns"
        :key="col.prop"
        :prop="col.prop"
        :label="col.label"
        :width="col.width"
        show-overflow-tooltip
      >
        <template #default="{ row }">
          <template v-if="col.type === 'status'">
            <el-tag :type="Number(row[col.prop]) === 1 ? 'success' : 'info'" effect="light">
              {{ Number(row[col.prop]) === 1 ? '启用' : '停用' }}
            </el-tag>
          </template>
          <template v-else-if="col.type === 'bool'">
            <el-tag :type="Number(row[col.prop]) === 1 ? 'success' : 'info'" effect="light">
              {{ Number(row[col.prop]) === 1 ? '是' : '否' }}
            </el-tag>
          </template>
          <template v-else>
            {{ col.format ? col.format(row) : display(row[col.prop]) }}
          </template>
        </template>
      </el-table-column>
      <el-table-column label="操作" width="230" fixed="right">
        <template #default="{ row }">
          <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
          <el-button link type="danger" :disabled="!canDelete" @click="remove(row)">删除</el-button>
          <slot name="row-actions" :row="row" />
        </template>
      </el-table-column>
      <template #empty>
        <el-empty description="暂无数据" />
      </template>
    </el-table>

    <div class="pager">
      <el-pagination
        v-model:current-page="pageNum"
        v-model:page-size="pageSize"
        :total="total"
        :page-sizes="[10, 20, 50]"
        layout="total, sizes, prev, pager, next"
        background
        @current-change="load"
        @size-change="reload"
      />
    </div>

    <el-dialog
      v-model="dialogVisible"
      :title="editingId ? '编辑' : '新增'"
      width="620px"
      append-to-body
      destroy-on-close
    >
      <el-form ref="formRef" :model="form" :rules="rules" label-width="110px">
        <el-form-item v-for="field in fields" :key="field.prop" :label="field.label" :prop="field.prop">
          <el-input
            v-if="!field.type || field.type === 'text'"
            v-model="form[field.prop]"
            :placeholder="field.placeholder || ('请输入' + field.label)"
            clearable
          />
          <el-input
            v-else-if="field.type === 'textarea'"
            v-model="form[field.prop]"
            type="textarea"
            :rows="3"
            :placeholder="field.placeholder || ('请输入' + field.label)"
          />
          <el-input-number
            v-else-if="field.type === 'number'"
            v-model="form[field.prop]"
            :precision="field.precision ?? 0"
            :step="field.step ?? 1"
            :min="field.min"
            :max="field.max"
            class="full"
          />
          <el-select
            v-else-if="field.type === 'select'"
            v-model="form[field.prop]"
            :placeholder="'请选择' + field.label"
            clearable
            filterable
            class="full"
          >
            <el-option v-for="opt in field.options || []" :key="opt.value" :label="opt.label" :value="opt.value" />
          </el-select>
          <el-switch
            v-else-if="field.type === 'switch'"
            v-model="form[field.prop]"
            :active-value="1"
            :inactive-value="0"
          />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="save">保存</el-button>
      </template>
    </el-dialog>
  </section>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { ElMessage, ElMessageBox, type FormInstance, type FormRules } from 'element-plus'
import { Plus, Search } from '@element-plus/icons-vue'
import {
  createBaseRecord,
  deleteBaseRecord,
  fetchBaseDetail,
  fetchBasePage,
  updateBaseRecord
} from '@/api/base'

export interface AdminColumn {
  prop: string
  label: string
  width?: number | string
  type?: 'status' | 'bool'
  format?: (row: Record<string, unknown>) => string
}

export interface AdminField {
  prop: string
  label: string
  type?: 'text' | 'number' | 'textarea' | 'select' | 'switch'
  required?: boolean
  options?: Array<{ label: string; value: string | number }>
  placeholder?: string
  precision?: number
  step?: number
  min?: number
  max?: number
}

const props = withDefaults(
  defineProps<{
    resource: string
    columns: AdminColumn[]
    fields: AdminField[]
    canCreate?: boolean
    canDelete?: boolean
    createDefaults?: Record<string, unknown>
  }>(),
  { canCreate: true, canDelete: true, createDefaults: () => ({}) }
)

const rows = ref<Array<Record<string, unknown>>>([])
const loading = ref(false)
const saving = ref(false)
const keyword = ref('')
const pageNum = ref(1)
const pageSize = ref(10)
const total = ref(0)
const dialogVisible = ref(false)
const editingId = ref<string | null>(null)
const formRef = ref<FormInstance>()
const form = reactive<Record<string, unknown>>({})

const rules = computed<FormRules>(() => {
  const result: FormRules = {}
  for (const field of props.fields) {
    if (field.required) {
      result[field.prop] = [{ required: true, message: '请填写' + field.label, trigger: 'blur' }]
    }
  }
  return result
})

function display(value: unknown): string {
  if (value === null || value === undefined || value === '') return '-'
  return String(value)
}

async function load() {
  loading.value = true
  try {
    const page = await fetchBasePage(props.resource, {
      pageNum: pageNum.value,
      pageSize: pageSize.value,
      keyword: keyword.value || undefined
    })
    rows.value = page.records as Array<Record<string, unknown>>
    total.value = Number(page.total || 0)
  } finally {
    loading.value = false
  }
}

function reload() {
  pageNum.value = 1
  load()
}

function resetForm() {
  Object.keys(form).forEach((key) => delete form[key])
  Object.assign(form, JSON.parse(JSON.stringify(props.createDefaults)))
}

function openCreate() {
  editingId.value = null
  resetForm()
  dialogVisible.value = true
}

async function openEdit(row: Record<string, unknown>) {
  editingId.value = String(row.id)
  resetForm()
  const detail = await fetchBaseDetail<Record<string, unknown>>(props.resource, editingId.value)
  Object.assign(form, detail)
  dialogVisible.value = true
}

async function save() {
  if (!formRef.value) return
  await formRef.value.validate()
  saving.value = true
  try {
    if (editingId.value) {
      await updateBaseRecord(props.resource, editingId.value, form)
      ElMessage.success('修改成功')
    } else {
      await createBaseRecord(props.resource, form)
      ElMessage.success('新增成功')
    }
    dialogVisible.value = false
    await load()
  } finally {
    saving.value = false
  }
}

async function remove(row: Record<string, unknown>) {
  await ElMessageBox.confirm('确定删除该记录吗？删除后不可恢复。', '删除确认', {
    type: 'warning',
    confirmButtonText: '删除',
    cancelButtonText: '取消'
  })
  await deleteBaseRecord(props.resource, String(row.id))
  ElMessage.success('删除成功')
  await load()
}

watch(
  () => props.resource,
  () => {
    keyword.value = ''
    pageNum.value = 1
    load()
  }
)

onMounted(load)

defineExpose({ reload, load })
</script>

<style scoped>
.crud-page {
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.crud-toolbar {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
}

.keyword {
  width: 280px;
}

.data-table {
  border-radius: 14px;
  overflow: hidden;
}

.pager {
  display: flex;
  justify-content: flex-end;
}

.full {
  width: 100%;
}
</style>