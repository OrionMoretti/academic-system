<template>
  <div class="page-shell">
    <div class="page-heading">
      <div>
        <h2 class="page-title">教室管理</h2>
        <p class="page-subtitle">维护教学楼与教室容量、类型，为排课与考试安排提供资源。</p>
      </div>
      <el-tag effect="plain" type="info">教学资源</el-tag>
    </div>

    <el-card shadow="never" class="panel">
      <el-tabs v-model="tab">
        <el-tab-pane label="教学楼" name="buildings">
          <CrudTable
            resource="buildings"
            :columns="buildingColumns"
            :fields="buildingFields"
            :create-defaults="{ status: 1, floors: 1 }"
          />
        </el-tab-pane>
        <el-tab-pane label="教室" name="classrooms">
          <CrudTable
            resource="classrooms"
            :columns="roomColumns"
            :fields="roomFields"
            :create-defaults="{ status: 1, capacity: 60, examCapacity: 60, roomType: 'NORMAL' }"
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

const tab = ref('buildings')
const options = reactive<Record<string, BaseOption[]>>({})

function opts(type: string) {
  return (options[type] || []).map((item) => ({ label: item.name, value: Number(item.id) }))
}

function labelOf(type: string, id: unknown) {
  return (options[type] || []).find((item) => String(item.id) === String(id))?.name || '-'
}

const roomTypeOptions = [
  { label: '普通教室', value: 'NORMAL' },
  { label: '多媒体教室', value: 'MULTIMEDIA' },
  { label: '机房', value: 'LAB' },
  { label: '阶梯教室', value: 'LECTURE' }
]

const buildingColumns: AdminColumn[] = [
  { prop: 'buildingCode', label: '教学楼编码', width: 150 },
  { prop: 'buildingName', label: '教学楼名称' },
  { prop: 'campus', label: '校区', width: 130 },
  { prop: 'floors', label: '楼层数', width: 100 },
  { prop: 'address', label: '地址' },
  { prop: 'status', label: '状态', width: 90, type: 'status' }
]
const buildingFields: AdminField[] = [
  { prop: 'buildingCode', label: '教学楼编码', required: true },
  { prop: 'buildingName', label: '教学楼名称', required: true },
  { prop: 'campus', label: '校区' },
  { prop: 'floors', label: '楼层数', type: 'number', min: 1, max: 60 },
  { prop: 'address', label: '地址' },
  { prop: 'status', label: '状态', type: 'switch' }
]

const roomColumns = computed<AdminColumn[]>(() => [
  { prop: 'buildingId', label: '教学楼', format: (row) => labelOf('building', row.buildingId) },
  { prop: 'roomNo', label: '教室号', width: 120 },
  { prop: 'roomName', label: '教室名称' },
  { prop: 'floorNo', label: '楼层', width: 80 },
  { prop: 'capacity', label: '容量', width: 90 },
  { prop: 'examCapacity', label: '考场容量', width: 100 },
  { prop: 'roomType', label: '类型', width: 120 },
  { prop: 'status', label: '状态', width: 90, type: 'status' }
])
const roomFields = computed<AdminField[]>(() => [
  { prop: 'buildingId', label: '教学楼', type: 'select', required: true, options: opts('building') },
  { prop: 'roomNo', label: '教室号', required: true },
  { prop: 'roomName', label: '教室名称' },
  { prop: 'floorNo', label: '楼层', type: 'number', min: 1, max: 60 },
  { prop: 'capacity', label: '容量', type: 'number', required: true, min: 1, max: 500 },
  { prop: 'examCapacity', label: '考场容量', type: 'number', required: true, min: 1, max: 500 },
  { prop: 'roomType', label: '类型', type: 'select', options: roomTypeOptions },
  { prop: 'equipment', label: '设备', type: 'textarea' },
  { prop: 'status', label: '状态', type: 'switch' }
])

onMounted(async () => {
  options.building = await fetchOptions('building')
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