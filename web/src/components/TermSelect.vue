<template>
  <el-select
    :model-value="modelValue"
    clearable
    :placeholder="placeholder"
    style="width: 100%"
    @update:model-value="(value: string) => emit('update:modelValue', value)"
  >
    <el-option v-for="item in options" :key="String(item.id)" :label="String(item.termCode ?? item.name ?? item.id)" :value="String(item.id)" />
  </el-select>
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { fetchBaseAll, type BaseRecord } from '@/api/base'

withDefaults(defineProps<{ modelValue?: string; placeholder?: string }>(), {
  modelValue: '',
  placeholder: '请选择学期'
})
const emit = defineEmits<{ 'update:modelValue': [value: string] }>()
const options = ref<BaseRecord[]>([])

onMounted(async () => {
  options.value = await fetchBaseAll<BaseRecord>('terms', { status: 1 })
})
</script>