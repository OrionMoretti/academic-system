<template>
  <div class="page-shell">
    <div class="page-heading">
      <div>
        <h2 class="page-title">课程管理</h2>
        <p class="page-subtitle">维护课程库：学分、学时构成、考核方式与成绩记录方式。</p>
      </div>
      <el-tag effect="plain" type="info">课程库</el-tag>
    </div>

    <el-card shadow="never" class="panel">
      <CrudTable
        resource="courses"
        :columns="columns"
        :fields="fields"
        :create-defaults="createDefaults"
      />
    </el-card>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive } from 'vue'
import { fetchOptions, type BaseOption } from '@/api/base'
import CrudTable, { type AdminColumn, type AdminField } from '@/components/admin/CrudTable.vue'

const options = reactive<Record<string, BaseOption[]>>({})

function opts(type: string) {
  return (options[type] || []).map((item) => ({ label: item.name, value: Number(item.id) }))
}

function labelOf(type: string, id: unknown) {
  return (options[type] || []).find((item) => String(item.id) === String(id))?.name || '-'
}

const assessOptions = [
  { label: '考试', value: 'EXAM' },
  { label: '考查', value: 'CHECK' }
]
const scoreOptions = [
  { label: '百分制', value: 'PERCENT' },
  { label: '五级制', value: 'FIVE_LEVEL' },
  { label: '两级制', value: 'TWO_LEVEL' }
]
const courseTypeOptions = [
  { label: '理论课', value: 'THEORY' },
  { label: '实验课', value: 'EXPERIMENT' },
  { label: '实践课', value: 'PRACTICE' }
]

const columns = computed<AdminColumn[]>(() => [
  { prop: 'courseCode', label: '课程号', width: 130 },
  { prop: 'courseName', label: '课程名称' },
  { prop: 'categoryId', label: '课程类别', format: (row) => labelOf('category', row.categoryId) },
  { prop: 'deptId', label: '开课院系', format: (row) => labelOf('dept', row.deptId) },
  { prop: 'courseType', label: '课程类型', width: 110 },
  { prop: 'credit', label: '学分', width: 80 },
  { prop: 'totalHours', label: '总学时', width: 90 },
  { prop: 'assessType', label: '考核方式', width: 110 },
  { prop: 'scoreMode', label: '成绩记录', width: 110 },
  { prop: 'status', label: '状态', width: 90, type: 'status' }
])

const fields = computed<AdminField[]>(() => [
  { prop: 'courseCode', label: '课程号', required: true },
  { prop: 'courseName', label: '课程名称', required: true },
  { prop: 'categoryId', label: '课程类别', type: 'select', required: true, options: opts('category') },
  { prop: 'deptId', label: '开课院系', type: 'select', required: true, options: opts('dept') },
  { prop: 'courseType', label: '课程类型', type: 'select', options: courseTypeOptions },
  { prop: 'credit', label: '学分', type: 'number', precision: 1, step: 0.5, min: 0, max: 20, required: true },
  { prop: 'totalHours', label: '总学时', type: 'number', min: 0, max: 500 },
  { prop: 'theoryHours', label: '理论学时', type: 'number', min: 0, max: 500 },
  { prop: 'experimentHours', label: '实验学时', type: 'number', min: 0, max: 500 },
  { prop: 'practiceHours', label: '实践学时', type: 'number', min: 0, max: 500 },
  { prop: 'practiceWeeks', label: '实践周数', type: 'number', precision: 1, min: 0, max: 20 },
  { prop: 'assessType', label: '考核方式', type: 'select', required: true, options: assessOptions },
  { prop: 'scoreMode', label: '成绩记录方式', type: 'select', required: true, options: scoreOptions },
  { prop: 'makeupAllowed', label: '允许补考', type: 'switch' },
  { prop: 'isPublicBasic', label: '公共基础课', type: 'switch' },
  { prop: 'intro', label: '课程简介', type: 'textarea' },
  { prop: 'status', label: '状态', type: 'switch' }
])

const createDefaults = {
  status: 1,
  makeupAllowed: 1,
  isPublicBasic: 0,
  courseType: 'THEORY',
  assessType: 'EXAM',
  scoreMode: 'PERCENT',
  totalHours: 0,
  theoryHours: 0,
  experimentHours: 0,
  practiceHours: 0,
  practiceWeeks: 0,
  credit: 2
}

onMounted(async () => {
  const types = ['category', 'dept'] as const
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
</style>