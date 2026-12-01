<template>
  <div class="page rag-page">
    <div class="page-heading">
      <div>
        <h2 class="page-title">智能教务问答</h2>
        <p class="page-subtitle">基于学院教务制度与办事指南检索，回答会标注依据；资料不足时会明确说明。</p>
      </div>
      <div class="status-line">
        <el-tag :type="status?.llmEnabled ? 'success' : 'warning'" effect="light" round>
          {{ status?.llmEnabled ? `智能生成 · ${status?.model || 'LLM'}` : '离线摘录模式' }}
        </el-tag>
        <span class="status-meta">知识库 {{ status?.documentCount || 0 }} 篇 / {{ status?.chunkCount || 0 }} 个片段</span>
      </div>
    </div>

    <div class="rag-shell">
      <aside class="conversation-panel">
        <el-button class="new-chat" type="primary" :icon="Plus" @click="newConversation">新建对话</el-button>
        <div class="conversation-title">历史对话</div>
        <el-empty v-if="!conversations.length" :image-size="64" description="还没有对话" />
        <div v-else class="conversation-list">
          <div
            v-for="item in conversations"
            :key="item.id"
            class="conversation-item"
            :class="{ active: item.id === currentConversationId }"
            @click="openConversation(item.id)"
          >
            <el-icon class="conversation-icon"><ChatDotRound /></el-icon>
            <div class="conversation-main">
              <div class="conversation-name">{{ item.title || '未命名对话' }}</div>
              <div class="conversation-time">{{ item.lastMessageTime || item.createTime }}</div>
            </div>
            <el-button
              class="conversation-delete"
              text
              :icon="Delete"
              @click.stop="removeConversation(item.id)"
            />
          </div>
        </div>
      </aside>

      <section class="chat-panel">
        <div ref="messageListRef" v-loading="loadingMessages" class="message-list">
          <div v-if="!messages.length" class="welcome">
            <div class="welcome-icon"><el-icon><MagicStick /></el-icon></div>
            <h3>同学，今天想了解什么？</h3>
            <p>我会先检索教务知识库，再依据资料回答；没有依据时不会编造。</p>
            <div class="suggestions">
              <button v-for="item in suggestions" :key="item" class="suggestion" @click="askSuggestion(item)">
                {{ item }}
              </button>
            </div>
          </div>

          <div
            v-for="message in messages"
            :key="message.id"
            class="message-row"
            :class="{ mine: message.role === 'USER' }"
          >
            <div class="avatar" :class="{ assistant: message.role === 'ASSISTANT' }">
              <el-icon v-if="message.role === 'ASSISTANT'"><MagicStick /></el-icon>
              <el-icon v-else><UserFilled /></el-icon>
            </div>
            <div class="message-body">
              <div class="bubble">
                <div class="answer-text">{{ message.content }}</div>

                <div v-if="message.citations?.length" class="citations">
                  <div class="citations-title"><el-icon><Link /></el-icon> 参考依据</div>
                  <div
                    v-for="(citation, index) in message.citations"
                    :key="`${message.id}-${citation.chunkId}`"
                    class="citation-card"
                  >
                    <div class="citation-head">
                      <span class="citation-no">[{{ index + 1 }}]</span>
                      <span class="citation-title">{{ citation.title }}</span>
                      <span class="citation-score">相关度 {{ citation.score }}</span>
                    </div>
                    <div class="citation-snippet">{{ citation.snippet }}</div>
                  </div>
                </div>
              </div>

              <div v-if="message.role === 'ASSISTANT'" class="message-footer">
                <span class="meta">
                  {{ message.model || '知识库摘录' }}
                  <template v-if="message.latencyMs"> · {{ message.latencyMs }} ms</template>
                  <el-tag v-if="message.status === 'FALLBACK'" size="small" type="warning" effect="plain">离线摘录</el-tag>
                  <el-tag v-if="message.status === 'NO_CONTEXT'" size="small" type="info" effect="plain">无依据</el-tag>
                </span>
                <span class="feedback">
                  <el-button
                    text
                    size="small"
                    :type="feedbackMap[message.id] === 'USEFUL' ? 'success' : 'default'"
                    @click="sendFeedback(message.id, 'USEFUL')"
                  >
                    有用
                  </el-button>
                  <el-button
                    text
                    size="small"
                    :type="feedbackMap[message.id] === 'NOT_USEFUL' ? 'danger' : 'default'"
                    @click="sendFeedback(message.id, 'NOT_USEFUL')"
                  >
                    没帮助
                  </el-button>
                </span>
              </div>
            </div>
          </div>

          <div v-if="sending" class="message-row">
            <div class="avatar assistant"><el-icon><MagicStick /></el-icon></div>
            <div class="bubble thinking">正在检索知识库并生成回答…</div>
          </div>
        </div>

        <div class="composer">
          <el-input
            v-model="question"
            type="textarea"
            :rows="2"
            maxlength="500"
            show-word-limit
            resize="none"
            placeholder="输入教务问题，例如：补考成绩怎么记？Ctrl + Enter 发送"
            @keydown.ctrl.enter.prevent="send"
          />
          <div class="composer-actions">
            <span class="composer-tip">回答仅供教务办理参考，最终以学院文件为准</span>
            <el-button type="primary" :loading="sending" :disabled="!question.trim()" @click="send">
              发送
            </el-button>
          </div>
        </div>
      </section>
    </div>
  </div>
</template>

<script setup lang="ts">
import { nextTick, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  ChatDotRound,
  Delete,
  Link,
  MagicStick,
  Plus,
  UserFilled
} from '@element-plus/icons-vue'
import {
  ragApi,
  type RagConversation,
  type RagMessage,
  type RagStatus
} from '@/api/rag'

const suggestions = [
  '每学期最多能选多少学分？',
  '补考成绩怎么记？',
  '毕业需要修满多少学分？',
  '申请辅修学位需要什么条件？'
]

const status = ref<RagStatus | null>(null)
const conversations = ref<RagConversation[]>([])
const messages = ref<RagMessage[]>([])
const currentConversationId = ref<string | null>(null)
const question = ref('')
const sending = ref(false)
const loadingMessages = ref(false)
const messageListRef = ref<HTMLElement>()
const feedbackMap = reactive<Record<string, 'USEFUL' | 'NOT_USEFUL'>>({})

async function loadStatus() {
  try {
    status.value = await ragApi.status()
  } catch {
    status.value = null
  }
}

async function loadConversations() {
  conversations.value = await ragApi.conversations()
}

async function openConversation(id: string) {
  if (sending.value) return
  currentConversationId.value = id
  loadingMessages.value = true
  try {
    messages.value = await ragApi.messages(id)
    await scrollToBottom()
  } finally {
    loadingMessages.value = false
  }
}

function newConversation() {
  if (sending.value) return
  currentConversationId.value = null
  messages.value = []
  question.value = ''
}

async function send() {
  const text = question.value.trim()
  if (!text || sending.value) return
  sending.value = true
  question.value = ''
  const tempUser: RagMessage = {
    id: `temp-${Date.now()}`,
    role: 'USER',
    content: text,
    citations: [],
    model: null,
    latencyMs: null,
    status: 'SUCCESS',
    createTime: null
  }
  messages.value.push(tempUser)
  await scrollToBottom()
  try {
    const result = await ragApi.chat({
      question: text,
      conversationId: currentConversationId.value
    })
    currentConversationId.value = result.conversationId
    await openConversation(result.conversationId)
    await loadConversations()
  } finally {
    sending.value = false
  }
}

function askSuggestion(text: string) {
  question.value = text
  send()
}

async function sendFeedback(messageId: string, rating: 'USEFUL' | 'NOT_USEFUL') {
  try {
    await ragApi.feedback(messageId, rating)
    feedbackMap[messageId] = rating
    ElMessage.success('感谢反馈')
  } catch {
    // 统一错误提示已由 http 拦截器处理
  }
}

async function removeConversation(id: string) {
  try {
    await ElMessageBox.confirm('确认删除该对话？删除后不可恢复。', '提示', { type: 'warning' })
    await ragApi.deleteConversation(id)
    if (currentConversationId.value === id) newConversation()
    await loadConversations()
    ElMessage.success('已删除')
  } catch {
    // 取消删除时不提示
  }
}

async function scrollToBottom() {
  await nextTick()
  const el = messageListRef.value
  if (el) el.scrollTop = el.scrollHeight
}

onMounted(async () => {
  await Promise.all([loadStatus(), loadConversations()])
})
</script>

<style scoped>
.rag-page {
  display: flex;
  flex-direction: column;
  min-height: calc(100vh - 160px);
}

.status-line {
  display: flex;
  flex-direction: column;
  align-items: flex-end;
  gap: 6px;
}

.status-meta {
  color: var(--jwc-muted);
  font-size: 12px;
}

.rag-shell {
  display: grid;
  grid-template-columns: 280px minmax(0, 1fr);
  gap: 18px;
  flex: 1;
  min-height: 620px;
}

.conversation-panel,
.chat-panel {
  background: #fff;
  border: 1px solid rgba(20, 33, 61, 0.06);
  border-radius: var(--jwc-radius);
  box-shadow: 0 18px 50px rgba(20, 33, 61, 0.06);
}

.conversation-panel {
  display: flex;
  flex-direction: column;
  padding: 16px;
}

.new-chat {
  width: 100%;
  border-radius: 12px;
}

.conversation-title {
  margin: 20px 6px 8px;
  color: var(--jwc-muted);
  font-size: 12px;
  letter-spacing: 0.08em;
}

.conversation-list {
  overflow: auto;
  flex: 1;
}

.conversation-item {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 10px;
  margin-bottom: 6px;
  border-radius: 12px;
  cursor: pointer;
  transition: background 0.18s ease;
}

.conversation-item:hover,
.conversation-item.active {
  background: rgba(47, 107, 255, 0.08);
}

.conversation-icon {
  color: var(--jwc-brand);
}

.conversation-main {
  flex: 1;
  min-width: 0;
}

.conversation-name {
  overflow: hidden;
  color: var(--jwc-ink);
  font-size: 13px;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.conversation-time {
  margin-top: 3px;
  color: var(--jwc-muted);
  font-size: 11px;
}

.conversation-delete {
  opacity: 0;
}

.conversation-item:hover .conversation-delete {
  opacity: 1;
}

.chat-panel {
  display: flex;
  flex-direction: column;
  overflow: hidden;
}

.message-list {
  flex: 1;
  padding: 24px 28px;
  overflow-y: auto;
  background: linear-gradient(180deg, #f8faff 0%, #ffffff 42%);
}

.welcome {
  max-width: 640px;
  margin: 42px auto;
  text-align: center;
}

.welcome-icon {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 64px;
  height: 64px;
  margin-bottom: 12px;
  border-radius: 20px;
  background: linear-gradient(135deg, var(--jwc-brand), var(--jwc-cyan));
  color: #fff;
  font-size: 28px;
}

.welcome h3 {
  margin: 0 0 8px;
  color: var(--jwc-ink);
  font-size: 20px;
}

.welcome p {
  margin: 0;
  color: var(--jwc-muted);
  font-size: 13px;
}

.suggestions {
  display: flex;
  flex-wrap: wrap;
  justify-content: center;
  gap: 8px;
  margin-top: 22px;
}

.suggestion {
  padding: 8px 12px;
  border: 1px solid rgba(47, 107, 255, 0.16);
  border-radius: 999px;
  background: #fff;
  color: var(--jwc-brand-deep);
  cursor: pointer;
  font-size: 12px;
}

.suggestion:hover {
  background: rgba(47, 107, 255, 0.06);
}

.message-row {
  display: flex;
  align-items: flex-start;
  gap: 10px;
  margin-bottom: 20px;
}

.message-row.mine {
  flex-direction: row-reverse;
}

.avatar {
  display: flex;
  flex: 0 0 34px;
  align-items: center;
  justify-content: center;
  width: 34px;
  height: 34px;
  border-radius: 11px;
  background: #e8eefb;
  color: var(--jwc-brand-deep);
}

.avatar.assistant {
  background: linear-gradient(135deg, var(--jwc-brand), var(--jwc-cyan));
  color: #fff;
}

.message-body {
  max-width: min(760px, 84%);
}

.message-row.mine .message-body {
  max-width: min(680px, 78%);
}

.bubble {
  padding: 14px 16px;
  border: 1px solid rgba(20, 33, 61, 0.06);
  border-radius: 4px 16px 16px 16px;
  background: #fff;
  box-shadow: 0 8px 24px rgba(20, 33, 61, 0.05);
}

.message-row.mine .bubble {
  border-radius: 16px 4px 16px 16px;
  background: linear-gradient(135deg, #2f6bff, #4f8cff);
  color: #fff;
  box-shadow: 0 10px 24px rgba(47, 107, 255, 0.18);
}

.answer-text {
  color: inherit;
  font-size: 14px;
  line-height: 1.8;
  white-space: pre-wrap;
  word-break: break-word;
}

.thinking {
  color: var(--jwc-muted);
  font-size: 13px;
}

.citations {
  margin-top: 14px;
  padding-top: 12px;
  border-top: 1px dashed rgba(20, 33, 61, 0.1);
}

.citations-title {
  display: flex;
  align-items: center;
  gap: 5px;
  margin-bottom: 8px;
  color: var(--jwc-muted);
  font-size: 12px;
}

.citation-card {
  padding: 10px 12px;
  margin-bottom: 8px;
  border: 1px solid rgba(47, 107, 255, 0.12);
  border-radius: 10px;
  background: rgba(47, 107, 255, 0.035);
}

.citation-head {
  display: flex;
  align-items: center;
  gap: 6px;
  margin-bottom: 5px;
  font-size: 12px;
}

.citation-no {
  color: var(--jwc-brand);
  font-weight: 700;
}

.citation-title {
  overflow: hidden;
  flex: 1;
  color: var(--jwc-ink);
  text-overflow: ellipsis;
  white-space: nowrap;
}

.citation-score {
  color: var(--jwc-muted);
  font-size: 11px;
}

.citation-snippet {
  display: -webkit-box;
  overflow: hidden;
  color: var(--jwc-muted);
  font-size: 12px;
  line-height: 1.6;
  -webkit-box-orient: vertical;
  -webkit-line-clamp: 3;
}

.message-footer {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 4px 4px 0;
}

.meta {
  display: flex;
  align-items: center;
  gap: 6px;
  color: var(--jwc-muted);
  font-size: 11px;
}

.feedback {
  display: flex;
  gap: 2px;
}

.composer {
  padding: 14px 18px 16px;
  border-top: 1px solid rgba(20, 33, 61, 0.06);
  background: #fff;
}

.composer-actions {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-top: 10px;
}

.composer-tip {
  color: var(--jwc-muted);
  font-size: 11px;
}

@media (max-width: 1000px) {
  .rag-shell {
    grid-template-columns: 1fr;
  }

  .conversation-panel {
    max-height: 220px;
  }

  .status-line {
    align-items: flex-start;
  }

  .message-body {
    max-width: 88%;
  }
}
</style>