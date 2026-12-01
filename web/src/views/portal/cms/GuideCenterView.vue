<template>
  <div class="page">
    <div class="page-heading">
      <div>
        <h2 class="page-title">办事指南</h2>
        <p class="page-subtitle">按业务分类查看办理流程、所需材料与办理时限。</p>
      </div>
    </div>

    <el-card shadow="never" class="guide-card">
      <div class="guide-layout">
        <aside class="category-panel">
          <div
            v-for="item in categories"
            :key="item"
            class="category-item"
            :class="{ active: category === item }"
            @click="category = item"
          >
            {{ item }}
          </div>
        </aside>

        <section class="content-panel">
          <el-input v-model="keyword" clearable placeholder="搜索指南标题" class="search" @keyup.enter="load" />
          <el-empty v-if="!loading && !rows.length" description="暂无指南" />
          <div v-else v-loading="loading" class="guide-list">
            <div v-for="item in rows" :key="item.id" class="guide-item" @click="open(item)">
              <div class="guide-title">
                <el-icon><Document /></el-icon>
                <span>{{ item.title }}</span>
              </div>
              <div class="guide-meta">{{ item.category || '其他' }} · 更新于 {{ item.publishTime }}</div>
            </div>
          </div>
        </section>
      </div>
    </el-card>

    <el-drawer v-model="drawer.visible" size="640px" :title="current?.title" destroy-on-close>
      <template v-if="current">
        <div class="detail-meta">{{ current.category }} · {{ current.publishTime }}</div>
        <div class="detail-content" v-html="current.content"></div>
      </template>
    </el-drawer>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue'
import { Document } from '@element-plus/icons-vue'
import { portalGuideDetail, portalGuides, type Guide } from '@/api/cms'

const loading = ref(false)
const rows = ref<Guide[]>([])
const all = ref<Guide[]>([])
const category = ref('全部')
const keyword = ref('')
const drawer = ref({ visible: false })
const current = ref<Guide | null>(null)

const categories = computed(() => ['全部', ...Array.from(new Set(all.value.map((x) => x.category || '其他')))])

async function load() {
  loading.value = true
  try {
    all.value = await portalGuides({ keyword: keyword.value || undefined })
    rows.value = category.value === '全部'
      ? all.value
      : all.value.filter((x) => (x.category || '其他') === category.value)
  } finally {
    loading.value = false
  }
}

async function open(item: Guide) {
  current.value = await portalGuideDetail(item.id)
  drawer.value.visible = true
}

watch(category, load)
onMounted(load)
</script>

<style scoped>
.page {
  padding: 4px;
}
.guide-layout {
  display: flex;
  gap: 24px;
  min-height: 420px;
}
.category-panel {
  flex: 0 0 150px;
  border-right: 1px solid #eef2f9;
  padding-right: 16px;
}
.category-item {
  padding: 10px 12px;
  margin-bottom: 6px;
  border-radius: 10px;
  color: #4d5d7a;
  cursor: pointer;
  font-size: 14px;
}
.category-item:hover {
  background: #f3f6fd;
}
.category-item.active {
  background: linear-gradient(135deg, #2f6bff, #14b8d4);
  color: #fff;
  font-weight: 500;
}
.content-panel {
  flex: 1;
  min-width: 0;
}
.search {
  max-width: 280px;
  margin-bottom: 14px;
}
.guide-item {
  padding: 16px 6px;
  border-bottom: 1px solid #eef2f9;
  cursor: pointer;
}
.guide-title {
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 15px;
  color: #14213d;
}
.guide-item:hover .guide-title {
  color: #2f6bff;
}
.guide-meta {
  margin-top: 6px;
  font-size: 12px;
  color: #9aa7bd;
}
.detail-meta {
  padding-bottom: 14px;
  margin-bottom: 16px;
  border-bottom: 1px solid #eef2f9;
  font-size: 13px;
  color: #6b7a99;
}
.detail-content {
  line-height: 1.9;
  color: #14213d;
}
</style>