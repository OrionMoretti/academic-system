<template>
  <div class="grid-wrap">
    <div class="grid-scroll">
      <div class="week-grid" :style="gridStyle">
        <div class="corner">节次</div>
        <div v-for="day in dayCount" :key="`head-${day}`" class="day-head">
          {{ WEEKDAY_LABELS[day - 1] }}
        </div>

        <template v-for="section in sectionCount" :key="`row-${section}`">
          <div class="section-label">
            <span class="section-no">{{ section }}</span>
            <span v-if="sectionTimeText(section)" class="section-time">{{ sectionTimeText(section) }}</span>
          </div>
          <div
            v-for="day in dayCount"
            :key="`cell-${day}-${section}`"
            class="cell"
            :class="{ 'cell-clickable': editable }"
            @click="handleCellClick(day, section)"
          ></div>
        </template>

        <div
          v-for="entry in visibleEntries"
          :key="entry.id"
          class="entry"
          :class="[`tone-${entry.tone || 'theory'}`]"
          :style="entryStyle(entry)"
          :title="entryTooltip(entry)"
          @click.stop="$emit('entry-click', entry.id)"
        >
          <div class="entry-title">{{ entry.title }}</div>
          <div v-if="entry.subtitle" class="entry-sub">{{ entry.subtitle }}</div>
          <div v-if="entry.meta" class="entry-meta">{{ entry.meta }}</div>
        </div>
      </div>
    </div>
    <div class="legend">
      <span class="legend-item"><i class="dot tone-theory"></i>理论课</span>
      <span class="legend-item"><i class="dot tone-lab"></i>实验课</span>
      <span class="legend-item"><i class="dot tone-draft"></i>未发布</span>
      <span class="legend-item"><i class="dot tone-exam"></i>考试/停课</span>
    </div>
    <div v-if="!loading && visibleEntries.length === 0" class="empty-hint">当前周次暂无排课</div>
  </div>
</template>

<script setup lang="ts">
import { computed } from 'vue'
import { WEEKDAY_LABELS, weekMatches } from '@/utils/teachingLabels'
import type { TeachingTimeSlot } from '@/api/teaching'

export interface WeekGridEntry {
  id: string
  dayOfWeek: number
  sectionStart: number
  sectionEnd: number
  title: string
  subtitle?: string
  meta?: string
  tone?: 'theory' | 'lab' | 'draft' | 'exam'
  weekStart: number
  weekEnd: number
  weekPattern: string
}

const props = withDefaults(
  defineProps<{
    entries: WeekGridEntry[]
    timeSlots?: TeachingTimeSlot[]
    week?: number
    sectionCount?: number
    dayCount?: number
    editable?: boolean
    loading?: boolean
  }>(),
  {
    timeSlots: () => [],
    week: undefined,
    sectionCount: 12,
    dayCount: 7,
    editable: true,
    loading: false
  }
)

const emit = defineEmits<{
  (event: 'entry-click', id: string): void
  (event: 'cell-click', payload: { dayOfWeek: number; section: number; timeSlotId: string }): void
}>()

const sectionCount = computed(() => props.sectionCount)
const dayCount = computed(() => props.dayCount)
const gridStyle = computed(() => ({
  gridTemplateColumns: `72px repeat(${dayCount.value}, minmax(120px, 1fr))`,
  gridTemplateRows: `40px repeat(${sectionCount.value}, 56px)`
}))

/** 找到某天、某节次所属的时间片（时间片是 2 节连排）。 */
function findTimeSlot(day: number, section: number): TeachingTimeSlot | undefined {
  return props.timeSlots.find(
    (slot) =>
      slot.dayOfWeek === day && slot.sectionStart <= section && slot.sectionEnd >= section
  )
}

function sectionTimeText(section: number): string {
  if (!props.timeSlots.length) return ''
  const slot = props.timeSlots.find((item) => item.sectionStart === section)
  return slot?.startTime || ''
}

const visibleEntries = computed<WeekGridEntry[]>(() =>
  props.entries.filter((entry) => {
    if (!props.week) return true
    return weekMatches(entry.weekPattern, entry.weekStart, entry.weekEnd, props.week)
  })
)

function entryStyle(entry: WeekGridEntry): Record<string, string> {
  const column = Math.min(Math.max(entry.dayOfWeek, 1), dayCount.value) + 1
  const rowStart = Math.min(Math.max(entry.sectionStart, 1), sectionCount.value) + 1
  const span = Math.max(1, Math.min(entry.sectionEnd, sectionCount.value) - entry.sectionStart + 1)
  return {
    gridColumn: String(column),
    gridRow: `${rowStart} / span ${span}`
  }
}

function entryTooltip(entry: WeekGridEntry): string {
  const day = WEEKDAY_LABELS[Math.min(Math.max(entry.dayOfWeek, 1), 7) - 1]
  return `${day} 第${entry.sectionStart}-${entry.sectionEnd}节 ${entry.weekStart}-${entry.weekEnd}周`
}

function handleCellClick(day: number, section: number): void {
  if (!props.editable) return
  const slot = findTimeSlot(day, section)
  emit('cell-click', { dayOfWeek: day, section, timeSlotId: slot?.id ?? '' })
}
</script>

<style scoped>
.grid-wrap {
  position: relative;
}

.grid-scroll {
  overflow-x: auto;
  border: 1px solid var(--jwc-border);
  border-radius: 14px;
  background: #fff;
}

.week-grid {
  display: grid;
  min-width: 820px;
  position: relative;
}

.corner,
.day-head,
.section-label,
.cell {
  border-right: 1px solid rgba(24, 47, 92, 0.06);
  border-bottom: 1px solid rgba(24, 47, 92, 0.06);
}

.corner {
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 12px;
  color: var(--jwc-muted);
  background: #f7f9ff;
  position: sticky;
  left: 0;
  z-index: 3;
}

.day-head {
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 13px;
  font-weight: 600;
  color: var(--jwc-ink);
  background: #f7f9ff;
  position: sticky;
  top: 0;
  z-index: 2;
}

.section-label {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 2px;
  background: #fbfcff;
  color: var(--jwc-muted);
  font-size: 11px;
  position: sticky;
  left: 0;
  z-index: 2;
}

.section-no {
  font-size: 12px;
  font-weight: 600;
  color: var(--jwc-text);
}

.section-time {
  font-size: 9px;
  color: var(--jwc-muted);
}

.cell {
  background: #fff;
  transition: background 0.15s ease;
}

.cell-clickable {
  cursor: pointer;
}

.cell-clickable:hover {
  background: rgba(47, 107, 255, 0.06);
}

.entry {
  z-index: 1;
  margin: 3px 4px;
  padding: 6px 8px;
  border-radius: 10px;
  overflow: hidden;
  cursor: pointer;
  border: 1px solid transparent;
  transition: transform 0.15s ease, box-shadow 0.15s ease;
}

.entry:hover {
  transform: translateY(-1px);
  box-shadow: 0 8px 18px rgba(20, 33, 61, 0.14);
}

.entry-title {
  font-size: 12px;
  font-weight: 600;
  line-height: 1.35;
  overflow: hidden;
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
}

.entry-sub,
.entry-meta {
  margin-top: 2px;
  font-size: 10px;
  line-height: 1.3;
  opacity: 0.82;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.tone-theory {
  background: linear-gradient(135deg, #e8f0ff, #dbe8ff);
  border-color: rgba(47, 107, 255, 0.22);
  color: #1d469e;
}

.tone-lab {
  background: linear-gradient(135deg, #fff3e2, #ffe8cc);
  border-color: rgba(245, 158, 11, 0.28);
  color: #96560a;
}

.tone-draft {
  background: linear-gradient(135deg, #eef1f7, #e4e9f2);
  border-color: rgba(107, 122, 153, 0.24);
  color: #4b5a78;
  border-style: dashed;
}

.tone-exam {
  background: linear-gradient(135deg, #fdeaea, #fbdcdc);
  border-color: rgba(239, 68, 68, 0.24);
  color: #9b1c1c;
}

.legend {
  display: flex;
  gap: 16px;
  margin-top: 10px;
  font-size: 11px;
  color: var(--jwc-muted);
  flex-wrap: wrap;
}

.legend-item {
  display: inline-flex;
  align-items: center;
  gap: 6px;
}

.dot {
  width: 10px;
  height: 10px;
  border-radius: 3px;
  display: inline-block;
}

.empty-hint {
  margin-top: 10px;
  font-size: 12px;
  color: var(--jwc-muted);
}

@media (max-width: 900px) {
  .week-grid {
    min-width: 760px;
  }
}
</style>