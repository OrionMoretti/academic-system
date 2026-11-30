<template>
  <div class="scope-editor">
    <div v-if="rows.length === 0" class="scope-empty">尚未配置开课范围，请至少添加一条（行政班 / 专业 / 方向 / 年级 / 学生）。</div>

    <div v-for="(row, index) in rows" :key="index" class="scope-row">
      <el-select v-model="row.scopeType" class="scope-type" placeholder="范围类型" @change="onTypeChange(index)">
        <el-option v-for="item in SCOPE_TYPE_OPTIONS" :key="item.value" :label="item.label" :value="item.value" />
      </el-select>

      <el-select
        v-if="row.scopeType === 'CLASS'"
        v-model="row.refId"
        class="scope-ref"
        filterable
        placeholder="选择行政班"
      >
        <el-option v-for="item in classOptions" :key="item.id" :label="item.name" :value="item.id" />
      </el-select>
      <el-select
        v-else-if="row.scopeType === 'MAJOR'"
        v-model="row.refId"
        class="scope-ref"
        filterable
        placeholder="选择专业"
      >
        <el-option v-for="item in majorOptions" :key="item.id" :label="item.name" :value="item.id" />
      </el-select>
      <el-select
        v-else-if="row.scopeType === 'DIRECTION'"
        v-model="row.refId"
        class="scope-ref"
        filterable
        placeholder="选择专业方向"
      >
        <el-option v-for="item in directionOptions" :key="item.id" :label="item.name" :value="item.id" />
      </el-select>
      <el-input
        v-else
        v-model="row.refId"
        class="scope-ref"
        :placeholder="row.scopeType === 'STUDENT' ? '输入学号' : '输入年级，如 2023'"
      />

      <el-checkbox v-model="row.isRequired">必修</el-checkbox>
      <el-button link type="danger" @click="removeRow(index)">移除</el-button>
    </div>

    <el-button class="scope-add" plain @click="addRow">添加范围</el-button>
  </div>
</template>

<script setup lang="ts">
import { computed } from 'vue'
import { SCOPE_TYPE_OPTIONS } from '@/utils/teachingLabels'
import type { TeachingOption, TeachingScopeItem } from '@/api/teaching'

const props = withDefaults(
  defineProps<{
    modelValue: TeachingScopeItem[]
    classOptions?: TeachingOption[]
    majorOptions?: TeachingOption[]
    directionOptions?: TeachingOption[]
  }>(),
  {
    classOptions: () => [],
    majorOptions: () => [],
    directionOptions: () => []
  }
)

const emit = defineEmits<{
  (event: 'update:modelValue', value: TeachingScopeItem[]): void
}>()

const rows = computed(() => props.modelValue)

function patch(next: TeachingScopeItem[]): void {
  emit('update:modelValue', next)
}

function addRow(): void {
  patch([...rows.value, { scopeType: 'CLASS', refId: '', isRequired: true }])
}

function removeRow(index: number): void {
  patch(rows.value.filter((_, rowIndex) => rowIndex !== index))
}

function onTypeChange(index: number): void {
  patch(rows.value.map((row, rowIndex) => (rowIndex === index ? { ...row, refId: '' } : row)))
}
</script>

<style scoped>
.scope-editor {
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.scope-empty {
  padding: 12px 14px;
  border: 1px dashed var(--jwc-border);
  border-radius: 10px;
  color: var(--jwc-muted);
  font-size: 12px;
  background: #fafbff;
}

.scope-row {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 8px 10px;
  border: 1px solid var(--jwc-border);
  border-radius: 10px;
  background: #fbfcff;
}

.scope-type {
  width: 140px;
  flex: none;
}

.scope-ref {
  flex: 1;
  min-width: 180px;
}

.scope-add {
  align-self: flex-start;
}

@media (max-width: 720px) {
  .scope-row {
    flex-wrap: wrap;
  }

  .scope-ref {
    min-width: 140px;
  }
}
</style>