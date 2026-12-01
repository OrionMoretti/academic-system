<template>
  <div class="page">
    <div class="page-heading">
      <div>
        <h2 class="page-title">角色管理</h2>
        <p class="page-subtitle">配置角色、菜单权限与数据范围；内置角色不可删除、角色编码不可修改。</p>
      </div>
      <el-button type="primary" @click="openCreate">新增角色</el-button>
    </div>

    <el-card shadow="never" class="toolbar-card">
      <el-form inline>
        <el-form-item label="关键字">
          <el-input v-model="query.keyword" clearable placeholder="角色编码/名称" style="width: 220px" @keyup.enter="load" />
        </el-form-item>
        <el-form-item label="状态">
          <el-select v-model="query.status" clearable placeholder="全部" style="width: 110px">
            <el-option label="启用" :value="1" />
            <el-option label="停用" :value="0" />
          </el-select>
        </el-form-item>
        <el-form-item>
          <el-button type="primary" @click="load">查询</el-button>
          <el-button @click="reset">重置</el-button>
        </el-form-item>
      </el-form>
    </el-card>

    <el-card shadow="never">
      <el-table v-loading="loading" :data="rows" stripe>
        <el-table-column prop="id" label="ID" width="70" />
        <el-table-column prop="roleCode" label="角色编码" width="170" />
        <el-table-column prop="roleName" label="角色名称" min-width="150" />
        <el-table-column prop="dataScope" label="数据范围" width="150">
          <template #default="{ row }">{{ dataScopeText(row.dataScope) }}</template>
        </el-table-column>
        <el-table-column prop="sortNo" label="排序" width="80" />
        <el-table-column prop="isBuiltin" label="类型" width="90">
          <template #default="{ row }">
            <el-tag :type="row.isBuiltin === 1 ? 'warning' : 'info'" size="small">
              {{ row.isBuiltin === 1 ? '内置' : '自定义' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="status" label="状态" width="80">
          <template #default="{ row }">
            <el-tag :type="row.status === 1 ? 'success' : 'info'">{{ row.status === 1 ? '启用' : '停用' }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="remark" label="备注" min-width="160" show-overflow-tooltip />
        <el-table-column label="操作" width="230" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
            <el-button link type="primary" @click="openGrant(row)">分配权限</el-button>
            <el-button link type="danger" :disabled="row.isBuiltin === 1" @click="remove(row)">删除</el-button>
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

    <el-dialog v-model="dialog.visible" :title="dialog.id ? '编辑角色' : '新增角色'" width="600px" destroy-on-close>
      <el-form ref="formRef" :model="form" :rules="rules" label-width="100px">
        <el-form-item label="角色编码" prop="roleCode">
          <el-input v-model="form.roleCode" maxlength="50" :disabled="dialog.id > 0" />
        </el-form-item>
        <el-form-item label="角色名称" prop="roleName">
          <el-input v-model="form.roleName" maxlength="50" />
        </el-form-item>
        <el-form-item label="数据范围">
          <el-select v-model="form.dataScope" style="width: 220px">
            <el-option label="全部数据" value="ALL" />
            <el-option label="本部门" value="DEPT" />
            <el-option label="本部门及下级" value="DEPT_AND_CHILD" />
            <el-option label="仅本人" value="SELF" />
            <el-option label="自定义院系" value="CUSTOM" />
          </el-select>
        </el-form-item>
        <el-form-item v-if="form.dataScope === 'CUSTOM'" label="院系 ID">
          <el-input v-model="deptIdsText" placeholder="多个院系 ID 用英文逗号分隔，如 1,2,3" />
        </el-form-item>
        <el-form-item label="排序">
          <el-input-number v-model="form.sortNo" :min="0" :max="999" />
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

    <el-drawer v-model="grant.visible" title="分配权限" size="480px" destroy-on-close>
      <div class="grant-head">
        <span>{{ grant.roleName }}</span>
        <span class="grant-tip">勾选后保存，父级菜单会自动保留</span>
      </div>
      <el-tree
        ref="treeRef"
        :data="menuTree"
        node-key="id"
        show-checkbox
        default-expand-all
        :props="{ label: 'menuName', children: 'children' }"
        class="menu-tree"
      />
      <div class="drawer-footer">
        <el-button @click="grant.visible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="saveGrant">保存权限</el-button>
      </div>
    </el-drawer>
  </div>
</template>

<script setup lang="ts">
import { nextTick, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox, ElTree, type FormInstance, type FormRules } from 'element-plus'
import { menuApi, roleApi, type SystemMenu, type SystemRole } from '@/api/system'

const loading = ref(false)
const saving = ref(false)
const rows = ref<SystemRole[]>([])
const total = ref(0)
const menuTree = ref<SystemMenu[]>([])
const treeRef = ref<InstanceType<typeof ElTree>>()
const deptIdsText = ref('')

const query = reactive({ pageNum: 1, pageSize: 10, keyword: '', status: undefined as number | undefined })
const dialog = reactive({ visible: false, id: 0 })
const grant = reactive({ visible: false, id: 0, roleName: '' })
const formRef = ref<FormInstance>()
const form = reactive({
  roleCode: '',
  roleName: '',
  dataScope: 'SELF',
  sortNo: 0,
  status: 1,
  remark: ''
})

const rules: FormRules = {
  roleCode: [{ required: true, message: '请输入角色编码', trigger: 'blur' }],
  roleName: [{ required: true, message: '请输入角色名称', trigger: 'blur' }]
}

function dataScopeText(scope: string) {
  return { ALL: '全部数据', DEPT: '本部门', DEPT_AND_CHILD: '本部门及下级', SELF: '仅本人', CUSTOM: '自定义' }[scope] || scope
}

async function load() {
  loading.value = true
  try {
    const res = await roleApi.page(query)
    rows.value = res.records
    total.value = Number(res.total)
  } finally {
    loading.value = false
  }
}

function reset() {
  query.keyword = ''
  query.status = undefined
  query.pageNum = 1
  load()
}

function openCreate() {
  dialog.id = 0
  Object.assign(form, { roleCode: '', roleName: '', dataScope: 'SELF', sortNo: 0, status: 1, remark: '' })
  deptIdsText.value = ''
  dialog.visible = true
}

async function openEdit(row: SystemRole) {
  dialog.id = row.id
  const d = await roleApi.detail(row.id)
  Object.assign(form, {
    roleCode: d.roleCode,
    roleName: d.roleName,
    dataScope: d.dataScope,
    sortNo: d.sortNo,
    status: d.status,
    remark: d.remark || ''
  })
  deptIdsText.value = (d.deptIds || []).join(',')
  dialog.visible = true
}

async function submit() {
  if (!formRef.value) return
  await formRef.value.validate()
  const deptIds = deptIdsText.value
    .split(',')
    .map((v) => Number(v.trim()))
    .filter((v) => Number.isFinite(v) && v > 0)
  if (form.dataScope === 'CUSTOM' && deptIds.length === 0) {
    ElMessage.warning('自定义数据范围至少填写一个院系 ID')
    return
  }
  saving.value = true
  try {
    const payload = { ...form, deptIds }
    if (dialog.id) {
      await roleApi.update(dialog.id, payload)
    } else {
      await roleApi.create(payload)
    }
    ElMessage.success('保存成功')
    dialog.visible = false
    await load()
  } finally {
    saving.value = false
  }
}

async function openGrant(row: SystemRole) {
  grant.id = row.id
  grant.roleName = row.roleName
  grant.visible = true
  const d = await roleApi.detail(row.id)
  await nextTick()
  treeRef.value?.setCheckedKeys(d.menuIds || [], false)
}

async function saveGrant() {
  const menuIds = (treeRef.value?.getCheckedKeys(false) || []) as number[]
  saving.value = true
  try {
    await roleApi.menus(grant.id, menuIds)
    ElMessage.success('权限已保存')
    grant.visible = false
  } finally {
    saving.value = false
  }
}

async function remove(row: SystemRole) {
  await ElMessageBox.confirm(`确认删除角色 ${row.roleName}？`, '删除角色', { type: 'warning' })
  await roleApi.remove(row.id)
  ElMessage.success('已删除')
  load()
}

onMounted(async () => {
  menuTree.value = await menuApi.tree()
  await load()
})
</script>

<style scoped>
.grant-head { display: flex; align-items: center; justify-content: space-between; margin-bottom: 12px; color: var(--jwc-muted); }
.grant-tip { font-size: 12px; }
.menu-tree { border: 1px solid #e7ecf7; border-radius: 12px; padding: 10px; min-height: 320px; }
.drawer-footer { display: flex; justify-content: flex-end; gap: 10px; margin-top: 16px; }
</style>