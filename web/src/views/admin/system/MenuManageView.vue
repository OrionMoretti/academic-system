<template>
  <div class="page">
    <div class="page-heading">
      <div>
        <h2 class="page-title">菜单管理</h2>
        <p class="page-subtitle">维护目录、菜单与按钮权限；当前用户菜单由后端按角色过滤，前端据此生成动态路由。</p>
      </div>
      <el-button type="primary" @click="openCreate(0)">新增根菜单</el-button>
    </div>

    <el-card shadow="never">
      <el-table v-loading="loading" :data="rows" row-key="id" default-expand-all :tree-props="{ children: 'children' }">
        <el-table-column prop="menuName" label="菜单名称" min-width="220">
          <template #default="{ row }">
            <span class="menu-name">{{ row.menuName }}</span>
            <el-tag v-if="row.menuType === 'DIR'" size="small" type="info" class="ml8">目录</el-tag>
            <el-tag v-else-if="row.menuType === 'BUTTON'" size="small" type="warning" class="ml8">按钮</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="path" label="路由" min-width="160" />
        <el-table-column prop="component" label="组件" min-width="180" show-overflow-tooltip />
        <el-table-column prop="perm" label="权限标识" min-width="180" show-overflow-tooltip />
        <el-table-column prop="sortNo" label="排序" width="80" />
        <el-table-column prop="visible" label="显示" width="80">
          <template #default="{ row }">
            <el-tag :type="row.visible === 1 ? 'success' : 'info'" size="small">{{ row.visible === 1 ? '显示' : '隐藏' }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="status" label="状态" width="80">
          <template #default="{ row }">
            <el-tag :type="row.status === 1 ? 'success' : 'info'" size="small">{{ row.status === 1 ? '启用' : '停用' }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="220" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="openCreate(row.id)">新增下级</el-button>
            <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
            <el-button link type="danger" @click="remove(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
    </el-card>

    <el-dialog v-model="dialog.visible" :title="dialog.id ? '编辑菜单' : '新增菜单'" width="640px" destroy-on-close>
      <el-form ref="formRef" :model="form" :rules="rules" label-width="100px">
        <el-form-item label="上级菜单">
          <el-tree-select
            v-model="form.parentId"
            :data="parentOptions"
            node-key="id"
            :props="{ label: 'menuName', children: 'children' }"
            check-strictly
            style="width: 100%"
          />
        </el-form-item>
        <el-form-item label="菜单名称" prop="menuName">
          <el-input v-model="form.menuName" maxlength="50" />
        </el-form-item>
        <el-form-item label="菜单类型" prop="menuType">
          <el-radio-group v-model="form.menuType">
            <el-radio label="DIR">目录</el-radio>
            <el-radio label="MENU">菜单</el-radio>
            <el-radio label="BUTTON">按钮</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="路由路径">
          <el-input v-model="form.path" placeholder="如 user 或 /admin/system/user" />
        </el-form-item>
        <el-form-item label="组件路径">
          <el-input v-model="form.component" placeholder="如 admin/system/UserManageView" />
        </el-form-item>
        <el-form-item label="权限标识">
          <el-input v-model="form.perm" placeholder="如 system:user:add" />
        </el-form-item>
        <el-form-item label="图标">
          <el-input v-model="form.icon" placeholder="Element Plus 图标名，如 User" />
        </el-form-item>
        <el-form-item label="排序">
          <el-input-number v-model="form.sortNo" :min="0" :max="999" />
        </el-form-item>
        <el-form-item label="是否显示">
          <el-switch v-model="form.visible" :active-value="1" :inactive-value="0" />
        </el-form-item>
        <el-form-item label="是否缓存">
          <el-switch v-model="form.keepAlive" :active-value="1" :inactive-value="0" />
        </el-form-item>
        <el-form-item label="状态">
          <el-switch v-model="form.status" :active-value="1" :inactive-value="0" />
        </el-form-item>
        <el-form-item label="备注">
          <el-input v-model="form.remark" type="textarea" :rows="2" maxlength="255" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialog.visible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submit">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox, type FormInstance, type FormRules } from 'element-plus'
import { menuApi, type SystemMenu } from '@/api/system'

const loading = ref(false)
const saving = ref(false)
const rows = ref<SystemMenu[]>([])
const dialog = reactive({ visible: false, id: 0 })
const formRef = ref<FormInstance>()
const form = reactive({
  parentId: 0,
  menuName: '',
  menuType: 'MENU',
  path: '',
  component: '',
  queryParam: '',
  perm: '',
  icon: '',
  sortNo: 0,
  visible: 1,
  keepAlive: 0,
  status: 1,
  remark: ''
})

const rules: FormRules = {
  menuName: [{ required: true, message: '请输入菜单名称', trigger: 'blur' }],
  menuType: [{ required: true, message: '请选择菜单类型', trigger: 'change' }]
}

const parentOptions = computed(() => [{ id: 0, menuName: '根目录', children: rows.value }])

async function load() {
  loading.value = true
  try {
    rows.value = await menuApi.tree()
  } finally {
    loading.value = false
  }
}

function openCreate(parentId: number) {
  dialog.id = 0
  Object.assign(form, {
    parentId,
    menuName: '',
    menuType: parentId === 0 ? 'DIR' : 'MENU',
    path: '',
    component: '',
    queryParam: '',
    perm: '',
    icon: '',
    sortNo: 0,
    visible: 1,
    keepAlive: 0,
    status: 1,
    remark: ''
  })
  dialog.visible = true
}

async function openEdit(row: SystemMenu) {
  const d = await menuApi.detail(row.id)
  dialog.id = d.id
  Object.assign(form, {
    parentId: d.parentId,
    menuName: d.menuName,
    menuType: d.menuType,
    path: d.path || '',
    component: d.component || '',
    queryParam: d.queryParam || '',
    perm: d.perm || '',
    icon: d.icon || '',
    sortNo: d.sortNo,
    visible: d.visible,
    keepAlive: d.keepAlive,
    status: d.status,
    remark: d.remark || ''
  })
  dialog.visible = true
}

async function submit() {
  if (!formRef.value) return
  await formRef.value.validate()
  saving.value = true
  try {
    if (dialog.id) {
      await menuApi.update(dialog.id, { ...form })
    } else {
      await menuApi.create({ ...form })
    }
    ElMessage.success('保存成功')
    dialog.visible = false
    await load()
  } finally {
    saving.value = false
  }
}

async function remove(row: SystemMenu) {
  await ElMessageBox.confirm(`确认删除菜单 ${row.menuName}？有子菜单时不可删除。`, '删除菜单', { type: 'warning' })
  await menuApi.remove(row.id)
  ElMessage.success('已删除')
  load()
}

onMounted(load)
</script>

<style scoped>
.menu-name { font-weight: 600; }
.ml8 { margin-left: 8px; }
</style>