<template>
  <div class="stat-bars">
    <div v-for="item in items" :key="item.label" class="stat-bar">
      <span class="bar-label">{{ item.label }}</span>
      <div class="bar-track">
        <div class="bar-fill" :style="{ width: widthOf(item.value), background: color }"></div>
      </div>
      <span class="bar-value">{{ item.value }}</span>
    </div>
    <el-empty v-if="items.length === 0" description="暂无数据" :image-size="64" />
  </div>
</template>

<script setup lang="ts">
import { computed } from 'vue'

const props = withDefaults(
  defineProps<{
    items: Array<{ label: string; value: number }>
    color?: string
  }>(),
  { color: 'linear-gradient(90deg, var(--jwc-brand), var(--jwc-cyan))' }
)

const maxValue = computed(() => Math.max(1, ...props.items.map((item) => item.value)))

function widthOf(value: number): string {
  return `${Math.max(value > 0 ? 4 : 0, Math.round((value / maxValue.value) * 100))}%`
}
</script>

<style scoped>
.stat-bars {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.stat-bar {
  display: grid;
  grid-template-columns: 96px 1fr 48px;
  align-items: center;
  gap: 12px;
}

.bar-label {
  color: var(--jwc-muted);
  font-size: 13px;
  font-variant-numeric: tabular-nums;
}

.bar-track {
  height: 10px;
  overflow: hidden;
  border-radius: 999px;
  background: #edf1f9;
}

.bar-fill {
  height: 100%;
  border-radius: 999px;
  transition: width 0.45s ease;
}

.bar-value {
  color: var(--jwc-ink);
  font-size: 13px;
  font-weight: 600;
  text-align: right;
  font-variant-numeric: tabular-nums;
}
</style>