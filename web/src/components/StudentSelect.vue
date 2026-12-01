<template>
  <el-select
    :model-value="modelValue"
    filterable
    remote
    clearable
    :remote-method="search"
    :loading="loading"
    :placeholder="placeholder"
    style="width: 100%"
    @update:model-value="(value: string) => emit('update:modelValue', value)"
  >
    <el-option v-for="item in options" :key="item.id" :label="`${item.studentNo} ${item.studentName}`" :value="item.id" />
  </el-select>
</template>

<script setup lang="ts">
import { ref } from 'vue'
import { listStudents, type StudentRow } from '@/api/student'

withDefaults(defineProps<{ modelValue?: string; placeholder?: string }>(), {
  modelValue: '',
  placeholder: '输入学号或姓名搜索'
})
const emit = defineEmits<{ 'update:modelValue': [value: string] }>()
const options = ref<StudentRow[]>([])
const loading = ref(false)

async function search(keyword: string) {
  loading.value = true
  try {
    const page = await listStudents({ keyword, pageNum: 1, pageSize: 20 })
    options.value = page.records
  } finally {
    loading.value = false
  }
}

search('')
</script>