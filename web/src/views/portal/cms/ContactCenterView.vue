<template>
  <div class="page">
    <div class="page-heading">
      <div>
        <h2 class="page-title">教学管理人员联系方式</h2>
        <p class="page-subtitle">按院系查看教务管理人员、办公地点与联系电话。</p>
      </div>
    </div>

    <el-card v-loading="loading" shadow="never">
      <el-empty v-if="!loading && !groups.length" description="暂无联系方式" />
      <div v-for="group in groups" :key="group.deptName" class="dept-group">
        <div class="dept-title">
          <el-icon><OfficeBuilding /></el-icon>
          <span>{{ group.deptName }}</span>
        </div>
        <div class="contact-grid">
          <div v-for="item in group.items" :key="item.id" class="contact-card">
            <div class="contact-head">
              <div class="avatar">{{ item.contactName.slice(0, 1) }}</div>
              <div>
                <div class="contact-name">{{ item.contactName }}</div>
                <div class="contact-duty">{{ item.duty || '教学管理' }}</div>
              </div>
            </div>
            <div class="contact-line">
              <el-icon><Phone /></el-icon>
              <span>{{ item.phone || '—' }}</span>
            </div>
            <div class="contact-line">
              <el-icon><Location /></el-icon>
              <span>{{ item.officeRoom || '—' }}</span>
            </div>
            <div class="contact-line">
              <el-icon><Message /></el-icon>
              <span>{{ item.email || '—' }}</span>
            </div>
          </div>
        </div>
      </div>
    </el-card>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { Location, Message, OfficeBuilding, Phone } from '@element-plus/icons-vue'
import { portalContacts, type Contact } from '@/api/cms'

const loading = ref(false)
const rows = ref<Contact[]>([])

const groups = computed(() => {
  const map = new Map<string, Contact[]>()
  for (const item of rows.value) {
    const key = item.deptName || '校级教务部门'
    if (!map.has(key)) map.set(key, [])
    map.get(key)!.push(item)
  }
  return Array.from(map.entries()).map(([deptName, items]) => ({ deptName, items }))
})

async function load() {
  loading.value = true
  try {
    rows.value = await portalContacts()
  } finally {
    loading.value = false
  }
}
onMounted(load)
</script>

<style scoped>
.page {
  padding: 4px;
}
.dept-group {
  margin-bottom: 28px;
}
.dept-title {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 14px;
  font-size: 16px;
  font-weight: 600;
  color: #14213d;
}
.contact-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(260px, 1fr));
  gap: 14px;
}
.contact-card {
  padding: 18px;
  border-radius: 16px;
  border: 1px solid #eef2f9;
  background: #fff;
  transition: transform 0.2s ease, box-shadow 0.2s ease;
}
.contact-card:hover {
  transform: translateY(-2px);
  box-shadow: 0 12px 28px rgba(20, 33, 61, 0.08);
}
.contact-head {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-bottom: 14px;
}
.avatar {
  width: 42px;
  height: 42px;
  border-radius: 12px;
  background: linear-gradient(135deg, #2f6bff, #14b8d4);
  color: #fff;
  display: flex;
  align-items: center;
  justify-content: center;
  font-weight: 600;
}
.contact-name {
  font-size: 15px;
  font-weight: 600;
  color: #14213d;
}
.contact-duty {
  margin-top: 3px;
  font-size: 12px;
  color: #6b7a99;
}
.contact-line {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-top: 8px;
  font-size: 13px;
  color: #4d5d7a;
}
</style>