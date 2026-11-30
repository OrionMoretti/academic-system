<template>
  <div class="page-shell">
    <div class="page-heading">
      <div>
        <h2 class="page-title">组织架构</h2>
        <p class="page-subtitle">维护院系、专业方向、年级与班级等教学组织数据。</p>
      </div>
      <el-tag effect="plain" type="info">基础数据</el-tag>
    </div>

    <el-card shadow="never" class="panel">
      <el-tabs v-model="tab" class="resource-tabs">
        <el-tab-pane label="院系" name="depts">
          <CrudTable
            resource="depts"
            :columns="deptColumns"
            :fields="deptFields"
            :create-defaults="{ status: 1, sortNo: 0 }"
          />
        </el-tab-pane>
        <el-tab-pane label="专业" name="majors">
          <CrudTable
            resource="majors"
            :columns="majorColumns"
            :fields="majorFields"
            :create-defaults="{ status: 1, studyForm: 'FULL_TIME', standardDuration: 4, graduationCredits: 165 }"
          />
        </el-tab-pane>
        <el-tab-pane label="专业方向" name="directions">
          <CrudTable
            resource="directions"
            :columns="directionColumns"
            :fields="directionFields"
            :create-defaults="{ status: 1 }"
          />
        </el-tab-pane>
        <el-tab-pane label="年级" name="grades">
          <CrudTable
            resource="grades"
            :columns="gradeColumns"
            :fields="gradeFields"
            :create-defaults="{ status: 1 }"
          />
        </el-tab-pane>
        <el-tab-pane label="班级" name="classes">
          <CrudTable
            resource="classes"
            :columns="classColumns"
            :fields="classFields"
            :create-defaults="{ status: 1 }"
          />
        </el-tab-pane>
      </el-tabs>
    </el-card>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { fetchOptions, type BaseOption } from '@/api/base'
import CrudTable, { type AdminColumn, type AdminField } from '@/components/admin/CrudTable.vue'

const tab = ref('depts')
const options = reactive<Record<string, BaseOption[]>>({})

function optionOf(type: string, id: unknown): string {
  const list = options[type] || []
  const hit = list.find((item) => String(item.id) === String(id))
  return hit ? hit.name : '-'
}

function selects(type: string) {
  return (options[type] || []).map((item) => ({ label: item.name, value: Number(item.id) }))
}

const deptColumns = computed<AdminColumn[]>(() => [
  { prop: 'deptCode', label: '院系编码', width: 140 },
  { prop: 'deptName', label: '院系名称' },
  { prop: 'parentId', label: '上级院系', format: (row) => optionOf('dept', row.parentId) },
  { prop: 'deptType', label: '类型', width: 110 },
  { prop: 'status', label: '状态', width: 90, type: 'status' }
])
const deptFields = computed<AdminField[]>(() => [
  { prop: 'deptCode', label: '院系编码', required: true },
  { prop: 'deptName', label: '院系名称', required: true },
  { prop: 'parentId', label: '上级院系', type: 'select', options: selects('dept') },
  { prop: 'deptType', label: '类型', type: 'text', placeholder: '如 COLLEGE / DEPARTMENT' },
  { prop: 'sortNo', label: '排序', type: 'number' },
  { prop: 'status', label: '状态', type: 'switch' }
])

const majorColumns = computed<AdminColumn[]>(() => [
  { prop: 'majorCode', label: '专业代码', width: 140 },
  { prop: 'majorName', label: '专业名称' },
  { prop: 'deptId', label: '所属院系', format: (row) => optionOf('dept', row.deptId) },
  { prop: 'disciplineType', label: '学科类型', width: 120 },
  { prop: 'standardDuration', label: '学制', width: 80 },
  { prop: 'graduationCredits', label: '毕业学分', width: 100 },
  { prop: 'status', label: '状态', width: 90, type: 'status' }
])
const majorFields = computed<AdminField[]>(() => [
  { prop: 'majorCode', label: '专业代码', required: true },
  { prop: 'majorName', label: '专业名称', required: true },
  { prop: 'deptId', label: '所属院系', type: 'select', required: true, options: selects('dept') },
  { prop: 'disciplineType', label: '学科类型', placeholder: 'ENGINEERING / MANAGEMENT / ARTS' },
  { prop: 'studyForm', label: '学习形式', placeholder: 'FULL_TIME' },
  { prop: 'standardDuration', label: '标准学制', type: 'number', min: 2, max: 8 },
  { prop: 'graduationCredits', label: '毕业学分', type: 'number', precision: 1, min: 0, max: 300 },
  { prop: 'status', label: '状态', type: 'switch' }
])

const directionColumns = computed<AdminColumn[]>(() => [
  { prop: 'directionCode', label: '方向编码', width: 140 },
  { prop: 'directionName', label: '方向名称' },
  { prop: 'majorId', label: '所属专业', format: (row) => optionOf('major', row.majorId) },
  { prop: 'status', label: '状态', width: 90, type: 'status' }
])
const directionFields = computed<AdminField[]>(() => [
  { prop: 'directionCode', label: '方向编码', required: true },
  { prop: 'directionName', label: '方向名称', required: true },
  { prop: 'majorId', label: '所属专业', type: 'select', required: true, options: selects('major') },
  { prop: 'status', label: '状态', type: 'switch' }
])

const gradeColumns = computed<AdminColumn[]>(() => [
  { prop: 'gradeYear', label: '年级', width: 100 },
  { prop: 'gradeName', label: '年级名称' },
  { prop: 'enrollmentYear', label: '入学年份', width: 120 },
  { prop: 'status', label: '状态', width: 90, type: 'status' }
])
const gradeFields = computed<AdminField[]>(() => [
  { prop: 'gradeYear', label: '年级', type: 'number', required: true, min: 2000, max: 2200 },
  { prop: 'gradeName', label: '年级名称', required: true },
  { prop: 'enrollmentYear', label: '入学年份', type: 'number', required: true, min: 2000, max: 2200 },
  { prop: 'status', label: '状态', type: 'switch' }
])

const classColumns = computed<AdminColumn[]>(() => [
  { prop: 'classCode', label: '班级编码', width: 140 },
  { prop: 'className', label: '班级名称' },
  { prop: 'majorId', label: '所属专业', format: (row) => optionOf('major', row.majorId) },
  { prop: 'gradeYear', label: '年级', width: 90 },
  { prop: 'deptId', label: '所属院系', format: (row) => optionOf('dept', row.deptId) },
  { prop: 'status', label: '状态', width: 90, type: 'status' }
])
const classFields = computed<AdminField[]>(() => [
  { prop: 'classCode', label: '班级编码', required: true },
  { prop: 'className', label: '班级名称', required: true },
  { prop: 'majorId', label: '所属专业', type: 'select', required: true, options: selects('major') },
  { prop: 'gradeYear', label: '年级', type: 'number', required: true, min: 2000, max: 2200 },
  { prop: 'deptId', label: '所属院系', type: 'select', required: true, options: selects('dept') },
  { prop: 'status', label: '状态', type: 'switch' }
])

onMounted(async () => {
  const types = ['dept', 'major'] as const
  await Promise.all(
    types.map(async (type) => {
      options[type] = await fetchOptions(type)
    })
  )
})
</script>

<style scoped>
.page-shell {
  padding: 26px 30px 34px;
}

.panel {
  margin-top: 18px;
  border: 1px solid var(--jwc-border);
  border-radius: var(--jwc-radius);
}

.resource-tabs :deep(.el-tabs__header) {
  margin-bottom: 14px;
}
</style>