<template>
  <div class="page-shell">
    <div class="page-heading">
      <div>
        <h2 class="page-title">教师管理</h2>
        <p class="page-subtitle">维护教师档案与任课资格；新增教师时自动创建登录账号（工号即用户名）。</p>
      </div>
      <el-tag effect="plain" type="success">初始密码 123456</el-tag>
    </div>

    <el-alert
      class="tip"
      type="info"
      :closable="false"
      show-icon
      title="新增教师会在同一事务内创建 sys_user 与 TEACHER 角色，删除教师不会自动删除历史账号。"
    />

    <el-card shadow="never" class="panel">
      <CrudTable
        resource="teachers"
        :columns="columns"
        :fields="fields"
        :create-defaults="{ status: 1, gender: 0, teacherType: 'FULL_TIME' }"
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

const genderOptions = [
  { label: '未知', value: 0 },
  { label: '男', value: 1 },
  { label: '女', value: 2 }
]
const teacherTypeOptions = [
  { label: '专任教师', value: 'FULL_TIME' },
  { label: '兼职教师', value: 'PART_TIME' },
  { label: '外聘教师', value: 'EXTERNAL' }
]

const columns = computed<AdminColumn[]>(() => [
  { prop: 'teacherNo', label: '工号', width: 120 },
  { prop: 'teacherName', label: '姓名', width: 120 },
  { prop: 'deptId', label: '所属院系', format: (row) => labelOf('dept', row.deptId) },
  { prop: 'title', label: '职称', width: 110 },
  { prop: 'degree', label: '学位', width: 110 },
  { prop: 'teacherType', label: '教师类型', width: 120 },
  { prop: 'phone', label: '手机号', width: 140 },
  { prop: 'status', label: '状态', width: 90, type: 'status' }
])

const fields = computed<AdminField[]>(() => [
  { prop: 'teacherNo', label: '工号', required: true },
  { prop: 'teacherName', label: '姓名', required: true },
  { prop: 'deptId', label: '所属院系', type: 'select', required: true, options: opts('dept') },
  { prop: 'gender', label: '性别', type: 'select', options: genderOptions },
  { prop: 'title', label: '职称' },
  { prop: 'degree', label: '学位' },
  { prop: 'phone', label: '手机号' },
  { prop: 'email', label: '邮箱' },
  { prop: 'teacherType', label: '教师类型', type: 'select', options: teacherTypeOptions },
  { prop: 'hireDate', label: '入职日期', placeholder: 'YYYY-MM-DD' },
  { prop: 'status', label: '状态', type: 'switch' }
])

onMounted(async () => {
  options.dept = await fetchOptions('dept')
})
</script>

<style scoped>
.page-shell {
  padding: 26px 30px 34px;
}

.tip {
  margin-top: 16px;
  border-radius: 12px;
}

.panel {
  margin-top: 16px;
  border: 1px solid var(--jwc-border);
  border-radius: var(--jwc-radius);
}
</style>