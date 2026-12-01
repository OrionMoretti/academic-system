<template>
  <div class="page">
    <div class="page-heading">
      <div>
        <h2 class="page-title">我的留言</h2>
        <p class="page-subtitle">向教务管理员或任课教师提问，查看回复并关闭已解决的会话。</p>
      </div>
      <el-button type="primary" @click="openCreate">我要留言</el-button>
    </div>

    <el-card shadow="never">
      <div class="filter-row">
        <el-radio-group v-model="status" @change="load">
          <el-radio-button label="">全部</el-radio-button>
          <el-radio-button label="NORMAL">进行中</el-radio-button>
          <el-radio-button label="CLOSED">已关闭</el-radio-button>
        </el-radio-group>
      </div>

      <el-empty v-if="!loading && !rows.length" description="暂无留言" />
      <div v-else v-loading="loading" class="message-list">
        <div v-for="item in rows" :key="item.id" class="message-row" @click="openThread(item)">
          <div class="message-main">
            <div class="message-title">
              {{ item.title }}
              <el-tag v-if="item.status === 'CLOSED'" size="small" type="info">已关闭</el-tag>
              <el-tag v-else-if="!item.isRead" size="small" type="danger" effect="plain">有新回复</el-tag>
            </div>
            <div class="message-preview">{{ item.content }}</div>
          </div>
          <div class="message-side">
            <span>{{ item.receiverName }}</span>
            <span>{{ item.createTime }}</span>
          </div>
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

    <el-dialog v-model="createDialog" title="发起留言" width="560px" destroy-on-close>
      <el-form ref="formRef" :model="form" :rules="rules" label-width="80px">
        <el-form-item label="接收人" prop="receiverId">
          <el-select v-model="form.receiverId" filterable placeholder="选择教务管理员或教师" style="width: 100%">
            <el-option
              v-for="item in responders"
              :key="item.userId"
              :label="`${item.realName}（${item.roleNames || item.userType}${item.deptName ? ' · ' + item.deptName : ''}）`"
              :value="item.userId"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="标题" prop="title">
          <el-input v-model="form.title" maxlength="200" show-word-limit />
        </el-form-item>
        <el-form-item label="内容" prop="content">
          <el-input v-model="form.content" type="textarea" :rows="5" maxlength="2000" show-word-limit />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="createDialog = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submitCreate">提交</el-button>
      </template>
    </el-dialog>

    <el-drawer v-model="drawer.visible" size="600px" title="留言详情" destroy-on-close>
      <template v-if="thread">
        <div class="thread-head">
          <div class="thread-title">{{ thread.root.title }}</div>
          <div class="thread-meta">对方：{{ thread.counterpartName || thread.root.receiverName }}</div>
        </div>
        <div class="bubble-list">
          <div v-for="item in allMessages" :key="item.id" class="bubble" :class="{ mine: item.senderId === myId }">
            <div class="bubble-meta">{{ item.senderName }} · {{ item.createTime }}</div>
            <div class="bubble-text">{{ item.content }}</div>
          </div>
        </div>
        <div v-if="thread.status !== 'CLOSED'" class="reply-box">
          <el-input v-model="replyContent" type="textarea" :rows="3" maxlength="2000" show-word-limit placeholder="输入回复" />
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
import { ElMessage, ElMessageBox, type FormInstance, type FormRules } from 'element-plus'
import {
  closeMessage,
  createMessage,
  portalMessages,
  portalResponders,
  portalThread,
  replyMessage,
  type Message,
  type MessageThread,
  type Responder
} from '@/api/cms'
import { useAuthStore } from '@/stores/auth'

const auth = useAuthStore()
const loading = ref(false)
const saving = ref(false)
const replying = ref(false)
const rows = ref<Message[]>([])
const responders = ref<Responder[]>([])
const total = ref(0)
const status = ref('')
const pageNum = ref(1)
const pageSize = ref(10)
const createDialog = ref(false)
const drawer = ref({ visible: false })
const thread = ref<MessageThread | null>(null)
const replyContent = ref('')
const myId = computed(() => String(auth.user?.userId || ''))
const formRef = ref<FormInstance>()
const form = reactive({ receiverId: '', title: '', content: '' })
const rules: FormRules = {
  receiverId: [{ required: true, message: '请选择接收人', trigger: 'change' }],
  title: [{ required: true, message: '请输入标题', trigger: 'blur' }],
  content: [{ required: true, message: '请输入内容', trigger: 'blur' }]
}
const allMessages = computed(() => (thread.value ? [thread.value.root, ...thread.value.replies] : []))

async function load() {
  loading.value = true
  try {
    const page = await portalMessages({ status: status.value || undefined, pageNum: pageNum.value, pageSize: pageSize.value })
    rows.value = page.records
    total.value = Number(page.total)
  } finally {
    loading.value = false
  }
}

async function openCreate() {
  responders.value = await portalResponders()
  form.receiverId = ''
  form.title = ''
  form.content = ''
  createDialog.value = true
}

async function submitCreate() {
  if (!formRef.value) return
  await formRef.value.validate()
  saving.value = true
  try {
    await createMessage({ ...form })
    ElMessage.success('留言已提交')
    createDialog.value = false
    await load()
  } finally {
    saving.value = false
  }
}

async function openThread(item: Message) {
  thread.value = await portalThread(item.id)
  replyContent.value = ''
  drawer.value.visible = true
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
    await replyMessage(thread.value.root.id, replyContent.value.trim())
    replyContent.value = ''
    thread.value = await portalThread(thread.value.root.id)
    ElMessage.success('回复成功')
    load()
  } finally {
    replying.value = false
  }
}

async function closeThread() {
  if (!thread.value) return
  await ElMessageBox.confirm('确认关闭该留言？关闭后不能再回复。', '提示', { type: 'warning' })
  await closeMessage(thread.value.root.id)
  thread.value = await portalThread(thread.value.root.id)
  ElMessage.success('会话已关闭')
  load()
}

onMounted(load)
</script>

<style scoped>
.page {
  padding: 4px;
}
.filter-row {
  margin-bottom: 8px;
}
.message-list {
  min-height: 160px;
}
.message-row {
  display: flex;
  justify-content: space-between;
  gap: 18px;
  padding: 16px 6px;
  border-bottom: 1px solid #eef2f9;
  cursor: pointer;
}
.message-row:hover .message-title {
  color: #2f6bff;
}
.message-main {
  min-width: 0;
}
.message-title {
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 15px;
  font-weight: 500;
  color: #14213d;
}
.message-preview {
  margin-top: 6px;
  font-size: 13px;
  color: #6b7a99;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  max-width: 720px;
}
.message-side {
  flex: 0 0 auto;
  display: flex;
  flex-direction: column;
  align-items: flex-end;
  gap: 6px;
  font-size: 12px;
  color: #9aa7bd;
}
.pager {
  margin-top: 16px;
  justify-content: flex-end;
}
.thread-head {
  padding-bottom: 14px;
  margin-bottom: 16px;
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
  display: flex;
  flex-direction: column;
  gap: 12px;
  margin-bottom: 18px;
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
  margin-bottom: 6px;
  font-size: 12px;
  color: #6b7a99;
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