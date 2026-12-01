<template>
  <div class="page">
    <div class="page-heading">
      <div>
        <h2 class="page-title">操作日志</h2>
        <p class="page-subtitle">记录管理端写操作、操作人、IP、耗时与异常，用于审计与问题追踪。</p>
      </div>
    </div>

    <el-card shadow="never" class="toolbar-card">
      <el-form inline>
        <el-form-item label="关键字">
          <el-input v-model="query.keyword" clearable placeholder="标题/操作人/URL" style="width: 220px" @keyup.enter="search" />
        </el-form-item>
        <el-form-item label="状态">
          <el-select v-model="query.status" clearable placeholder="全部" style="width: 110px">
            <el-option label="成功" :value="1" />
            <el-option label="失败" :value="0" />
          </el-select>
        </el-form-item>
        <el-form-item label="日期">
          <el-date-picker v-model="dateRange" type="daterange" value-format="YYYY-MM-DD" start-placeholder="开始" end-placeholder="结束" style="width: 240px" />
        </el-form-item>
        <el-form-item>
          <el-button type="primary" @click="search">查询</el-button>
          <el-button @click="reset">重置</el-button>
        </el-form-item>
      </el-form>
    </el-card>

    <el-card shadow="never">
      <el-table v-loading="loading" :data="rows" stripe>
        <el-table-column prop="title" label="操作" min-width="160" />
        <el-table-column prop="businessType" label="类型" width="90" />
        <el-table-column prop="operName" label="操作人" width="100" />
        <el-table-column prop="deptName" label="院系" min-width="140" show-overflow-tooltip />
        <el-table-column prop="requestMethod" label="方法" width="80" />
        <el-table-column prop="operUrl" label="URL" min-width="220" show-overflow-tooltip />
        <el-table-column prop="operIp" label="IP" width="130" />
        <el-table-column prop="costTime" label="耗时(ms)" width="100" />
        <el-table-column prop="status" label="状态" width="80">
          <template #default="{ row }">
            <el-tag :type="row.status === 1 ? 'success' : 'danger'" size="small">{{ row.status === 1 ? '成功' : '失败' }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="operTime" label="操作时间" width="170" />
        <el-table-column label="详情" width="90" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="openDetail(row)">查看</el-button>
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

    <el-drawer v-model="detail.visible" title="操作日志详情" size="620px" destroy-on-close>
      <el-descriptions :column="2" border>
        <el-descriptions-item label="操作">{{ detail.row?.title }}</el-descriptions-item>
        <el-descriptions-item label="类型">{{ detail.row?.businessType }}</el-descriptions-item>
        <el-descriptions-item label="操作人">{{ detail.row?.operName }}</el-descriptions-item>
        <el-descriptions-item label="院系">{{ detail.row?.deptName || '-' }}</el-descriptions-item>
        <el-descriptions-item label="方法">{{ detail.row?.method }}</el-descriptions-item>
        <el-descriptions-item label="请求">{{ detail.row?.requestMethod }} {{ detail.row?.operUrl }}</el-descriptions-item>
        <el-descriptions-item label="IP">{{ detail.row?.operIp }}</el-descriptions-item>
        <el-descriptions-item label="耗时">{{ detail.row?.costTime }} ms</el-descriptions-item>
        <el-descriptions-item label="状态">{{ detail.row?.status === 1 ? '成功' : '失败' }}</el-descriptions-item>
        <el-descriptions-item label="时间">{{ detail.row?.operTime }}</el-descriptions-item>
      </el-descriptions>
      <div class="log-block">
        <div class="log-title">请求参数</div>
        <pre>{{ pretty(detail.row?.operParam) }}</pre>
      </div>
      <div class="log-block">
        <div class="log-title">返回结果</div>
        <pre>{{ pretty(detail.row?.jsonResult) }}</pre>
      </div>
      <div v-if="detail.row?.errorMsg" class="log-block error">
        <div class="log-title">异常信息</div>
        <pre>{{ detail.row?.errorMsg }}</pre>
      </div>
    </el-drawer>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { logApi, type OperLog } from '@/api/system'

const loading = ref(false)
const rows = ref<OperLog[]>([])
const total = ref(0)
const dateRange = ref<[string, string] | null>(null)
const query = reactive({ pageNum: 1, pageSize: 10, keyword: '', status: undefined as number | undefined })
const detail = reactive({ visible: false, row: null as OperLog | null })

async function load() {
  loading.value = true
  try {
    const res = await logApi.operPage({
      ...query,
      startDate: dateRange.value?.[0],
      endDate: dateRange.value?.[1]
    })
    rows.value = res.records
    total.value = Number(res.total)
  } finally {
    loading.value = false
  }
}

function search() {
  query.pageNum = 1
  load()
}

function reset() {
  query.keyword = ''
  query.status = undefined
  dateRange.value = null
  query.pageNum = 1
  load()
}

async function openDetail(row: OperLog) {
  detail.row = await logApi.operDetail(row.id)
  detail.visible = true
}

function pretty(value?: string | null) {
  if (!value) return '-'
  try {
    return JSON.stringify(JSON.parse(value), null, 2)
  } catch {
    return value
  }
}

onMounted(load)
</script>

<style scoped>
.log-block { margin-top: 18px; }
.log-title { font-weight: 700; margin-bottom: 8px; color: var(--jwc-ink); }
pre { white-space: pre-wrap; word-break: break-all; background: #f6f8fc; border: 1px solid #e7ecf7; border-radius: 10px; padding: 12px; margin: 0; color: #34405a; font-size: 12px; line-height: 1.6; }
.error pre { background: #fff4f4; border-color: #ffd6d6; color: #b42318; }
</style>