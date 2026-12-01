<template>
  <div class="page">
    <div class="page-heading">
      <div>
        <h2 class="page-title">数据字典</h2>
        <p class="page-subtitle">维护全局下拉项与状态码；业务代码按字典编码读取，禁止在前端写死选项。</p>
      </div>
      <el-button type="primary" @click="openTypeCreate">新增字典类型</el-button>
    </div>

    <div class="dict-layout">
      <el-card shadow="never" class="type-panel">
        <div class="panel-title">字典类型</div>
        <el-input v-model="typeQuery.keyword" clearable placeholder="搜索编码/名称" @keyup.enter="loadTypes" />
        <div v-loading="typeLoading" class="type-list">
          <div
            v-for="item in types"
            :key="item.id"
            class="type-item"
            :class="{ active: selectedType?.id === item.id }"
            @click="selectType(item)"
          >
            <div>
              <div class="type-name">{{ item.dictName }}</div>
              <div class="type-code">{{ item.dictCode }}</div>
            </div>
            <el-dropdown trigger="click" @command="(cmd: string) => typeCommand(cmd, item)">
              <el-button link>操作</el-button>
              <template #dropdown>
                <el-dropdown-menu>
                  <el-dropdown-item command="edit">编辑</el-dropdown-item>
                  <el-dropdown-item command="remove" divided>删除</el-dropdown-item>
                </el-dropdown-menu>
              </template>
            </el-dropdown>
          </div>
          <el-empty v-if="!types.length" description="暂无字典类型" />
        </div>
        <el-pagination
          v-model:current-page="typeQuery.pageNum"
          v-model:page-size="typeQuery.pageSize"
          small
          layout="prev, pager, next"
          :total="typeTotal"
          @change="loadTypes"
        />
      </el-card>

      <el-card shadow="never" class="data-panel">
        <div class="panel-head">
          <div>
            <span class="panel-title">{{ selectedType ? selectedType.dictName : '字典数据' }}</span>
            <span v-if="selectedType" class="type-code ml8">{{ selectedType.dictCode }}</span>
          </div>
          <el-button type="primary" :disabled="!selectedType" @click="openDataCreate">新增数据项</el-button>
        </div>
        <el-table v-loading="dataLoading" :data="dataRows" stripe>
          <el-table-column prop="dictLabel" label="标签" min-width="130" />
          <el-table-column prop="dictValue" label="值" min-width="100" />
          <el-table-column prop="dictSort" label="排序" width="80" />
          <el-table-column prop="isDefault" label="默认" width="80">
            <template #default="{ row }">{{ row.isDefault === 1 ? '是' : '否' }}</template>
          </el-table-column>
          <el-table-column prop="status" label="状态" width="80">
            <template #default="{ row }">
              <el-tag :type="row.status === 1 ? 'success' : 'info'" size="small">{{ row.status === 1 ? '启用' : '停用' }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column prop="remark" label="备注" min-width="150" show-overflow-tooltip />
          <el-table-column label="操作" width="150" fixed="right">
            <template #default="{ row }">
              <el-button link type="primary" @click="openDataEdit(row)">编辑</el-button>
              <el-button link type="danger" @click="removeData(row)">删除</el-button>
            </template>
          </el-table-column>
        </el-table>
        <el-pagination
          v-model:current-page="dataQuery.pageNum"
          v-model:page-size="dataQuery.pageSize"
          class="pager"
          layout="total, sizes, prev, pager, next"
          :total="dataTotal"
          :page-sizes="[10, 20, 50]"
          @change="loadData"
        />
      </el-card>
    </div>

    <el-dialog v-model="typeDialog.visible" :title="typeDialog.id ? '编辑字典类型' : '新增字典类型'" width="480px" destroy-on-close>
      <el-form ref="typeFormRef" :model="typeForm" :rules="typeRules" label-width="90px">
        <el-form-item label="字典编码" prop="dictCode">
          <el-input v-model="typeForm.dictCode" maxlength="64" :disabled="typeDialog.id > 0" />
        </el-form-item>
        <el-form-item label="字典名称" prop="dictName">
          <el-input v-model="typeForm.dictName" maxlength="100" />
        </el-form-item>
        <el-form-item label="状态">
          <el-switch v-model="typeForm.status" :active-value="1" :inactive-value="0" />
        </el-form-item>
        <el-form-item label="备注">
          <el-input v-model="typeForm.remark" type="textarea" :rows="2" maxlength="255" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="typeDialog.visible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="saveType">保存</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="dataDialog.visible" :title="dataDialog.id ? '编辑字典数据' : '新增字典数据'" width="520px" destroy-on-close>
      <el-form ref="dataFormRef" :model="dataForm" :rules="dataRules" label-width="90px">
        <el-form-item label="标签" prop="dictLabel">
          <el-input v-model="dataForm.dictLabel" maxlength="100" />
        </el-form-item>
        <el-form-item label="值" prop="dictValue">
          <el-input v-model="dataForm.dictValue" maxlength="100" />
        </el-form-item>
        <el-form-item label="排序">
          <el-input-number v-model="dataForm.dictSort" :min="0" :max="999" />
        </el-form-item>
        <el-form-item label="是否默认">
          <el-switch v-model="dataForm.isDefault" :active-value="1" :inactive-value="0" />
        </el-form-item>
        <el-form-item label="状态">
          <el-switch v-model="dataForm.status" :active-value="1" :inactive-value="0" />
        </el-form-item>
        <el-form-item label="备注">
          <el-input v-model="dataForm.remark" type="textarea" :rows="2" maxlength="255" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dataDialog.visible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="saveData">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox, type FormInstance, type FormRules } from 'element-plus'
import { dictApi, type DictData, type DictType } from '@/api/system'

const types = ref<DictType[]>([])
const typeTotal = ref(0)
const typeLoading = ref(false)
const selectedType = ref<DictType | null>(null)
const dataRows = ref<DictData[]>([])
const dataTotal = ref(0)
const dataLoading = ref(false)
const saving = ref(false)

const typeQuery = reactive({ pageNum: 1, pageSize: 10, keyword: '' })
const dataQuery = reactive({ pageNum: 1, pageSize: 10 })
const typeDialog = reactive({ visible: false, id: 0 })
const dataDialog = reactive({ visible: false, id: 0 })
const typeFormRef = ref<FormInstance>()
const dataFormRef = ref<FormInstance>()

const typeForm = reactive({ dictCode: '', dictName: '', status: 1, remark: '' })
const dataForm = reactive({ dictTypeId: 0, dictLabel: '', dictValue: '', dictSort: 0, isDefault: 0, status: 1, remark: '' })
const typeRules: FormRules = {
  dictCode: [{ required: true, message: '请输入字典编码', trigger: 'blur' }],
  dictName: [{ required: true, message: '请输入字典名称', trigger: 'blur' }]
}
const dataRules: FormRules = {
  dictLabel: [{ required: true, message: '请输入标签', trigger: 'blur' }],
  dictValue: [{ required: true, message: '请输入值', trigger: 'blur' }]
}

async function loadTypes() {
  typeLoading.value = true
  try {
    const res = await dictApi.typePage(typeQuery)
    types.value = res.records
    typeTotal.value = Number(res.total)
    if (!selectedType.value && types.value.length) {
      selectType(types.value[0])
    } else if (selectedType.value && !types.value.some((t) => t.id === selectedType.value?.id)) {
      selectedType.value = null
      dataRows.value = []
      dataTotal.value = 0
    }
  } finally {
    typeLoading.value = false
  }
}

function selectType(item: DictType) {
  selectedType.value = item
  dataQuery.pageNum = 1
  loadData()
}

async function loadData() {
  if (!selectedType.value) return
  dataLoading.value = true
  try {
    const res = await dictApi.dataPage({ ...dataQuery, typeId: selectedType.value.id })
    dataRows.value = res.records
    dataTotal.value = Number(res.total)
  } finally {
    dataLoading.value = false
  }
}

function openTypeCreate() {
  typeDialog.id = 0
  Object.assign(typeForm, { dictCode: '', dictName: '', status: 1, remark: '' })
  typeDialog.visible = true
}

function typeCommand(cmd: string, item: DictType) {
  if (cmd === 'edit') {
    typeDialog.id = item.id
    Object.assign(typeForm, { dictCode: item.dictCode, dictName: item.dictName, status: item.status, remark: item.remark || '' })
    typeDialog.visible = true
  } else {
    ElMessageBox.confirm(`确认删除字典类型 ${item.dictName}？`, '删除字典类型', { type: 'warning' })
      .then(async () => {
        await dictApi.removeType(item.id)
        ElMessage.success('已删除')
        if (selectedType.value?.id === item.id) selectedType.value = null
        loadTypes()
      })
      .catch(() => undefined)
  }
}

async function saveType() {
  if (!typeFormRef.value) return
  await typeFormRef.value.validate()
  saving.value = true
  try {
    if (typeDialog.id) {
      await dictApi.updateType(typeDialog.id, { ...typeForm })
    } else {
      await dictApi.createType({ ...typeForm })
    }
    ElMessage.success('保存成功')
    typeDialog.visible = false
    await loadTypes()
  } finally {
    saving.value = false
  }
}

function openDataCreate() {
  if (!selectedType.value) return
  dataDialog.id = 0
  Object.assign(dataForm, {
    dictTypeId: selectedType.value.id,
    dictLabel: '',
    dictValue: '',
    dictSort: 0,
    isDefault: 0,
    status: 1,
    remark: ''
  })
  dataDialog.visible = true
}

function openDataEdit(row: DictData) {
  dataDialog.id = row.id
  Object.assign(dataForm, {
    dictTypeId: row.dictTypeId,
    dictLabel: row.dictLabel,
    dictValue: row.dictValue,
    dictSort: row.dictSort,
    isDefault: row.isDefault,
    status: row.status,
    remark: row.remark || ''
  })
  dataDialog.visible = true
}

async function saveData() {
  if (!dataFormRef.value) return
  await dataFormRef.value.validate()
  saving.value = true
  try {
    if (dataDialog.id) {
      await dictApi.updateData(dataDialog.id, { ...dataForm })
    } else {
      await dictApi.createData({ ...dataForm })
    }
    ElMessage.success('保存成功')
    dataDialog.visible = false
    await loadData()
  } finally {
    saving.value = false
  }
}

async function removeData(row: DictData) {
  await ElMessageBox.confirm(`确认删除数据项 ${row.dictLabel}？`, '删除字典数据', { type: 'warning' })
  await dictApi.removeData(row.id)
  ElMessage.success('已删除')
  loadData()
}

onMounted(loadTypes)
</script>

<style scoped>
.dict-layout { display: grid; grid-template-columns: 320px minmax(0, 1fr); gap: 16px; }
.type-panel { display: flex; flex-direction: column; }
.panel-title { font-size: 16px; font-weight: 700; color: var(--jwc-ink); }
.panel-head { display: flex; align-items: center; justify-content: space-between; margin-bottom: 12px; }
.type-list { margin: 12px 0; display: flex; flex-direction: column; gap: 8px; min-height: 300px; }
.type-item { display: flex; align-items: center; justify-content: space-between; padding: 12px 14px; border-radius: 12px; border: 1px solid #e7ecf7; cursor: pointer; transition: all .2s; }
.type-item:hover { border-color: var(--jwc-brand); background: #f7f9ff; }
.type-item.active { border-color: var(--jwc-brand); background: linear-gradient(135deg, #eef4ff, #f7fbff); }
.type-name { font-weight: 600; }
.type-code { color: var(--jwc-muted); font-size: 12px; margin-top: 3px; }
.ml8 { margin-left: 8px; }
</style>