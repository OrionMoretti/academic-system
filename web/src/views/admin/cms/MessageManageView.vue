<template>
  <div class="page">
    <div class="page-heading">
      <div>
        <h2 class="page-title">留言监管</h2>
        <p class="page-subtitle">查看师生留言、回复并关闭会话；回复内容对双方可见。</p>
      </div>
    </div>

    <el-card shadow="never" class="toolbar-card">
      <el-form inline>
        <el-form-item label="关键字">
          <el-input v-model="query.keyword" clearable placeholder="标题/内容" style="width: 200px" @keyup.enter="load" />
        </el-form-item>
        <el-form-item label="状态">
          <el-select v-model="query.status" clearable placeholder="全部" style="width: 130px">
            <el-option label="进行中" value="NORMAL" />
            <el-option label="已关闭" value="CLOSED" />
          </el-select>
        </el-form-item>
        <el-form-item label="已读">
          <el-select v-model="query.isRead" clearable placeholder="全部" style="width: 110px">
            <el-option label="已读" :value="1" />
            <el-option label="未读" :value="0" />
          </el-select>
        </el-form-item>
        <el-form-item>
          <el-button type="primary" @click="load">查询</el-button>
          <el-button @click="reset">重置</el-button>
        </el-form-item>
      </el-form>
    </el-card>

    <el-card shadow="never">
      <el-table v-loading="loading" :data="rows" stripe @row-click="openThread">
        <el-table-column prop="title" label="标题" min-width="220" />
        <el-table-column prop="senderName" label="发起人" width="120" />
        <el-table-column prop="receiverName" label="接收人" width="120" />
        <el-table-column prop="messageType" label="类型" width="100" />
        <el-table-column prop="status" label="状态" width="100">
          <template #default="{ row }">
            <el-tag :type="row.status === 'CLOSED' ? 'info' : 'success'">
              {{ row.status === 'CLOSED' ? '已关闭' : '进行中' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="createTime" label="发起时间" width="170" />
        <el-table-column label="操作" width="120">
          <template #default="{ row }">
            <el-button link type="primary" @click.stop="openThread(row)">查看</el-button>
          </template>
        </el-table-column>
      </el-table>
      <el-pagination
        v-model:current-page="query.pageNum"
        v-model:page-size="query.pageSize"
        class="pager"
        layout="total, sizes, prev, pager, next"
        :total="total"
        :page-sizes="[10, 20, 50]"
        @change="load"
      />
    </el-card>

    <el-drawer v-model="drawer.visible" title="留言详情" size="620px" destroy-on-close>
      <template v-if="thread">
        <div class="thread-head">
          <div>
            <div class="thread-title">{{ thread.root.title }}</div>
            <div class="thread-meta">
              {{ thread.root.senderName }} → {{ thread.root.receiverName }} ·
              {{ thread.root.createTime }}
            </div>
          </div>
          <el-tag :type="thread.status === 'CLOSED' ? 'info' : 'success'">
            {{ thread.status === 'CLOSED' ? '已关闭' : '进行中' }}
          </el-tag>
        </div>

        <div class="bubble-list">
          <div v-for="item in allMessages" :key="item.id" class="bubble" :class="{ mine: item.senderId === myId }">
            <div class="bubble-meta">{{ item.senderName }} · {{ item.createTime }}</div>
            <div class="bubble-text">{{ item.content }}</div>
          </div>
        </div>

        <div v-if="thread.status !== 'CLOSED'" class="reply-box">
          <el-input v-model="replyContent" type="textarea" :rows="3" maxlength="2000" show-word-limit placeholder="输入回复内容" />
          <div class="reply-actions">
            <el-button @click="closeThread">关闭会话</el-button>
            <el-button type="primary" :loading="replying" @click="sendReply">回复</el-button>
          </div>
        </div>
        <el-alert v-else type="info" :closable="false" title="会话已关闭" />
      </template>
    </el-drawer>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  adminCloseMessage,
  adminMessages,
  adminReply,
  adminThread,
  type Message,
  type MessageThread
} from '@/api/cms'
import { useAuthStore } from '@/stores/auth'

const auth = useAuthStore()
const loading = ref(false)
const replying = ref(false)
const rows = ref<Message[]>([])
const total = ref(0)
const query = reactive({
  keyword: '',
  status: '',
  isRead: '' as number | string,
  pageNum: 1,
  pageSize: 10
})
const drawer = reactive({ visible: false })
const thread = ref<MessageThread | null>(null)
const replyContent = ref('')
const myId = computed(() => String(auth.user?.userId || ''))

const allMessages = computed(() => {
  if (!thread.value) return []
  return [thread.value.root, ...thread.value.replies]
})

async function load() {
  loading.value = true
  try {
    const page = await adminMessages(query)
    rows.value = page.records
    total.value = Number(page.total)
  } finally {
    loading.value = false
  }
}
function reset() {
  query.keyword = ''
  query.status = ''
  query.isRead = ''
  query.pageNum = 1
  load()
}
async function openThread(row: Message) {
  thread.value = await adminThread(row.id)
  replyContent.value = ''
  drawer.visible = true
  load()
}
async function sendReply() {
  if (!thread.value) return
  if (!replyContent.value.trim()) {
    ElMessage.warning('请输入回复内容')
    return
  }
  replying.value = true
  try {
    await adminReply(thread.value.root.id, replyContent.value.trim())
    replyContent.value = ''
    thread.value = await adminThread(thread.value.root.id)
    ElMessage.success('回复成功')
    load()
  } finally {
    replying.value = false
  }
}
async function closeThread() {
  if (!thread.value) return
  await ElMessageBox.confirm('确认关闭该留言会话？关闭后双方不能再回复。', '提示', { type: 'warning' })
  await adminCloseMessage(thread.value.root.id)
  thread.value = await adminThread(thread.value.root.id)
  ElMessage.success('会话已关闭')
  load()
}
onMounted(load)
</script>

<style scoped>
.page {
  padding: 4px;
}
.toolbar-card {
  margin-bottom: 16px;
}
.pager {
  margin-top: 16px;
  justify-content: flex-end;
}
.thread-head {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  gap: 12px;
  padding-bottom: 16px;
  border-bottom: 1px solid #eef2f9;
}
.thread-title {
  font-size: 17px;
  font-weight: 600;
  color: #14213d;
}
.thread-meta {
  margin-top: 6px;
  font-size: 12px;
  color: #6b7a99;
}
.bubble-list {
  margin: 18px 0;
  display: flex;
  flex-direction: column;
  gap: 12px;
}
.bubble {
  max-width: 88%;
  padding: 12px 14px;
  border-radius: 12px;
  background: #f3f6fd;
}
.bubble.mine {
  align-self: flex-end;
  background: #e8f0ff;
}
.bubble-meta {
  font-size: 12px;
  color: #6b7a99;
  margin-bottom: 6px;
}
.bubble-text {
  line-height: 1.7;
  color: #14213d;
  white-space: pre-wrap;
}
.reply-actions {
  display: flex;
  justify-content: flex-end;
  gap: 8px;
  margin-top: 12px;
}
</style>