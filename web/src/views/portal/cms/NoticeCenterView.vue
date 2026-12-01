<template>
  <div class="page">
    <div class="page-heading">
      <div>
        <h2 class="page-title">通知中心</h2>
        <p class="page-subtitle">重要通知置顶展示；打开详情后自动标记已读。</p>
      </div>
      <el-badge :value="unread" :hidden="unread === 0" class="unread-badge">
        <el-tag type="warning" effect="plain">未读 {{ unread }} 条</el-tag>
      </el-badge>
    </div>

    <div v-if="important.length" class="important-list">
      <div v-for="item in important" :key="item.id" class="important-card" @click="openDetail(item)">
        <div class="important-label">重要</div>
        <div class="important-main">
          <div class="important-title">{{ item.title }}</div>
          <div class="important-summary">{{ item.summary || item.content }}</div>
        </div>
        <div class="important-time">{{ item.publishTime }}</div>
      </div>
    </div>

    <el-card shadow="never">
      <div class="filter-row">
        <el-radio-group v-model="noticeType" @change="load">
          <el-radio-button label="">全部</el-radio-button>
          <el-radio-button label="NORMAL">普通通知</el-radio-button>
          <el-radio-button label="IMPORTANT">重要通知</el-radio-button>
        </el-radio-group>
      </div>

      <el-empty v-if="!loading && !rows.length" description="暂无通知" />
      <div v-else v-loading="loading" class="notice-list">
        <div v-for="item in rows" :key="item.id" class="notice-row" @click="openDetail(item)">
          <div class="dot" :class="{ unread: !item.readFlag }"></div>
          <div class="notice-main">
            <div class="notice-title">
              {{ item.title }}
              <el-tag v-if="item.topFlag === 1" size="small" type="danger" effect="plain">置顶</el-tag>
            </div>
            <div class="notice-summary">{{ item.summary || stripHtml(item.content || '') }}</div>
          </div>
          <div class="notice-time">{{ item.publishTime }}</div>
        </div>
      </div>

      <el-pagination
        v-model:current-page="pageNum"
        v-model:page-size="pageSize"
        class="pager"
        layout="total, prev, pager, next"
        :total="total"
        @change="load"
      />
    </el-card>

    <el-drawer v-model="drawer.visible" size="620px" :title="current?.title" destroy-on-close>
      <template v-if="current">
        <div class="detail-meta">
          <span>{{ current.publisherName || '教务部' }}</span>
          <span>{{ current.publishTime }}</span>
          <el-tag v-if="current.noticeType === 'IMPORTANT'" type="warning" size="small">重要通知</el-tag>
        </div>
        <div class="detail-content" v-html="current.content"></div>
      </template>
    </el-drawer>
  </div>
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { portalImportantNotices, portalNoticeDetail, portalNotices, portalUnreadCount, type Notice } from '@/api/cms'

const loading = ref(false)
const rows = ref<Notice[]>([])
const important = ref<Notice[]>([])
const unread = ref(0)
const total = ref(0)
const pageNum = ref(1)
const pageSize = ref(10)
const noticeType = ref('')
const drawer = ref({ visible: false })
const current = ref<Notice | null>(null)

function stripHtml(html: string) {
  return html.replace(/<[^>]+>/g, '').slice(0, 120)
}

async function load() {
  loading.value = true
  try {
    const [page, importants, count] = await Promise.all([
      portalNotices({ noticeType: noticeType.value || undefined, pageNum: pageNum.value, pageSize: pageSize.value }),
      portalImportantNotices(),
      portalUnreadCount()
    ])
    rows.value = page.records
    total.value = Number(page.total)
    important.value = importants
    unread.value = Number(count)
  } finally {
    loading.value = false
  }
}

async function openDetail(item: Notice) {
  current.value = await portalNoticeDetail(item.id)
  drawer.value.visible = true
  await load()
}

onMounted(load)
</script>

<style scoped>
.page {
  padding: 4px;
}
.unread-badge {
  margin-right: 8px;
}
.important-list {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 14px;
  margin-bottom: 18px;
}
.important-card {
  display: flex;
  align-items: center;
  gap: 14px;
  padding: 16px 18px;
  border-radius: 16px;
  background: linear-gradient(135deg, #fff7ed, #ffffff 60%);
  border: 1px solid #ffe2bf;
  cursor: pointer;
  transition: transform 0.2s ease, box-shadow 0.2s ease;
}
.important-card:hover {
  transform: translateY(-2px);
  box-shadow: 0 12px 28px rgba(223, 142, 42, 0.12);
}
.important-label {
  flex: 0 0 42px;
  height: 42px;
  border-radius: 12px;
  background: #f59e0b;
  color: #fff;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 13px;
  font-weight: 600;
}
.important-main {
  min-width: 0;
  flex: 1;
}
.important-title {
  font-size: 15px;
  font-weight: 600;
  color: #14213d;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.important-summary {
  margin-top: 4px;
  font-size: 12px;
  color: #6b7a99;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.important-time {
  flex: 0 0 auto;
  font-size: 12px;
  color: #9aa7bd;
}
.filter-row {
  margin-bottom: 8px;
}
.notice-list {
  min-height: 160px;
}
.notice-row {
  display: flex;
  align-items: flex-start;
  gap: 12px;
  padding: 16px 6px;
  border-bottom: 1px solid #eef2f9;
  cursor: pointer;
}
.notice-row:hover .notice-title {
  color: #2f6bff;
}
.dot {
  width: 8px;
  height: 8px;
  margin-top: 7px;
  border-radius: 50%;
  background: #d8e0ee;
}
.dot.unread {
  background: #2f6bff;
  box-shadow: 0 0 0 4px rgba(47, 107, 255, 0.12);
}
.notice-main {
  min-width: 0;
  flex: 1;
}
.notice-title {
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 15px;
  font-weight: 500;
  color: #14213d;
}
.notice-summary {
  margin-top: 6px;
  font-size: 13px;
  color: #6b7a99;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.notice-time {
  flex: 0 0 auto;
  font-size: 12px;
  color: #9aa7bd;
}
.pager {
  margin-top: 16px;
  justify-content: flex-end;
}
.detail-meta {
  display: flex;
  align-items: center;
  gap: 14px;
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
@media (max-width: 900px) {
  .important-list {
    grid-template-columns: 1fr;
  }
}
</style>