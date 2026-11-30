<template>
  <div class="page-container">
    <div class="page-heading">
      <div>
        <h2 class="page-title">考试安排管理</h2>
        <p class="page-subtitle">
          维护期末考试、补考、缓考与统考的考试安排，配置考场、监考与考生名单，完成冲突检测、自动排座与 CSV 导出。
        </p>
      </div>
      <div class="heading-actions">
        <el-button type="primary" :icon="Plus" @click="openCreate">新建考试</el-button>
      </div>
    </div>

    <el-card class="panel" shadow="never">
      <div class="filters">
        <el-select
          v-model="query.termId"
          placeholder="全部学期"
          class="filter filter-wide"
          clearable
          @change="handleSearch"
        >
          <el-option v-for="term in terms" :key="term.id" :label="termLabel(term)" :value="term.id" />
        </el-select>
        <el-select v-model="query.examType" placeholder="考试类型" class="filter" clearable @change="handleSearch">
          <el-option v-for="option in EXAM_TYPE_OPTIONS" :key="option.value" :label="option.label" :value="option.value" />
        </el-select>
        <el-select v-model="query.status" placeholder="考试状态" class="filter" clearable @change="handleSearch">
          <el-option v-for="option in EXAM_STATUS_OPTIONS" :key="option.value" :label="option.label" :value="option.value" />
        </el-select>
        <el-input
          v-model="query.keyword"
          placeholder="考试名称 / 考试编号 / 课程"
          class="filter filter-wide"
          clearable
          @keyup.enter="handleSearch"
        />
        <el-button type="primary" :icon="Search" @click="handleSearch">查询</el-button>
        <el-button :icon="RefreshLeft" @click="handleReset">重置</el-button>
        <el-button :icon="Download" :loading="exporting" @click="handleExport">导出 CSV</el-button>
      </div>
    </el-card>

    <div class="summary-grid">
      <div class="summary-item">
        <div class="label">考试总数</div>
        <div class="value">{{ statistics?.total ?? '—' }}</div>
      </div>
      <div class="summary-item">
        <div class="label">已发布</div>
        <div class="value success">{{ statistics?.published ?? '—' }}</div>
      </div>
      <div class="summary-item">
        <div class="label">草稿</div>
        <div class="value primary">{{ statistics?.draft ?? '—' }}</div>
      </div>
      <div class="summary-item">
        <div class="label">考场总数</div>
        <div class="value">{{ statistics?.roomCount ?? '—' }}</div>
      </div>
    </div>

    <el-card class="panel" shadow="never">
      <el-table
        v-loading="loading"
        :data="rows"
        stripe
        class="data-table"
        empty-text="暂无考试安排，请先新建考试"
      >
        <el-table-column prop="examNo" label="考试编号" min-width="150" show-overflow-tooltip />
        <el-table-column prop="examName" label="考试名称" min-width="190" show-overflow-tooltip />
        <el-table-column label="类型" width="100">
          <template #default="{ row }">
            <el-tag size="small" effect="plain">{{ examTypeLabel(row.examType) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="classCode" label="教学班" min-width="120" show-overflow-tooltip />
        <el-table-column prop="courseName" label="课程" min-width="150" show-overflow-tooltip />
        <el-table-column label="考试时间" min-width="210">
          <template #default="{ row }">
            <div>{{ row.examDate }}</div>
            <div class="muted">{{ row.startTime }} - {{ row.endTime }}（{{ row.durationMinutes }} 分钟）</div>
          </template>
        </el-table-column>
        <el-table-column label="考生 / 考场 / 监考" width="170">
          <template #default="{ row }">
            <div>{{ row.studentCount }} 人 / {{ row.roomCount }} 间</div>
            <div class="muted">监考 {{ row.invigilatorCount }} 人次</div>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="100">
          <template #default="{ row }">
            <el-tag :type="examStatusTagType(row.status)" effect="light" size="small">
              {{ examStatusLabel(row.status) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="发布时间" min-width="170">
          <template #default="{ row }">{{ formatDateTime(row.publishTime) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="330" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" :disabled="row.status !== 'DRAFT'" @click="openEdit(row)">编辑</el-button>
            <el-button link type="primary" @click="openArrange(row)">考场监考</el-button>
            <el-button link type="primary" @click="openStudents(row)">考生</el-button>
            <el-button link type="warning" @click="openConflict(row)">冲突检测</el-button>
            <el-button v-if="row.status === 'DRAFT'" link type="success" @click="handlePublish(row)">发布</el-button>
            <el-button
              v-if="row.status === 'DRAFT' || row.status === 'PUBLISHED'"
              link
              type="danger"
              @click="handleCancel(row)"
            >
              取消
            </el-button>
            <el-button v-if="row.status === 'DRAFT'" link type="danger" @click="handleDelete(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>

      <div class="pager">
        <el-pagination
          v-model:current-page="page.pageNum"
          v-model:page-size="page.pageSize"
          :total="page.total"
          :page-sizes="[10, 20, 50, 100]"
          layout="total, sizes, prev, pager, next"
          background
          @current-change="loadExams"
          @size-change="handleSizeChange"
        />
      </div>
    </el-card>

    <!-- 新建 / 编辑考试弹窗 -->
    <el-dialog
      v-model="formVisible"
      :title="editingId ? '编辑考试安排' : '新建考试安排'"
      width="680px"
      destroy-on-close
      @closed="resetForm"
    >
      <el-form ref="formRef" :model="form" :rules="formRules" label-width="100px">
        <el-form-item label="学期" prop="termId">
          <el-select v-model="form.termId" placeholder="请选择学期" class="form-control" filterable>
            <el-option v-for="term in terms" :key="term.id" :label="termLabel(term)" :value="term.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="教学班" prop="classId">
          <el-select
            v-model="form.classId"
            placeholder="请选择教学班（课程随教学班带出）"
            class="form-control"
            filterable
          >
            <el-option
              v-for="item in classOptions"
              :key="item.id"
              :label="`${item.classCode} · ${item.courseName} · ${item.className}`"
              :value="item.id"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="考试类型" prop="examType">
          <el-select v-model="form.examType" placeholder="请选择考试类型" class="form-control">
            <el-option v-for="option in EXAM_TYPE_OPTIONS" :key="option.value" :label="option.label" :value="option.value" />
          </el-select>
        </el-form-item>
        <el-form-item label="考试名称" prop="examName">
          <el-input v-model="form.examName" maxlength="100" show-word-limit placeholder="例如：2025-2026-1 高等数学期末考试" />
        </el-form-item>
        <el-form-item label="考试日期" prop="examDate">
          <el-date-picker
            v-model="form.examDate"
            type="date"
            class="form-control"
            value-format="YYYY-MM-DD"
            format="YYYY-MM-DD"
            placeholder="请选择考试日期"
          />
        </el-form-item>
        <el-form-item label="考试时间" prop="startTime">
          <div class="time-range">
            <el-time-picker
              v-model="form.startTime"
              format="HH:mm"
              value-format="HH:mm"
              placeholder="开始时间"
              class="time-picker"
            />
            <span class="muted">至</span>
            <el-time-picker
              v-model="form.endTime"
              format="HH:mm"
              value-format="HH:mm"
              placeholder="结束时间"
              class="time-picker"
            />
          </div>
        </el-form-item>
        <el-form-item label="考试时长">
          <div class="duration-row">
            <el-input-number v-model="form.durationMinutes" :min="1" :max="600" controls-position="right" />
            <span class="muted">分钟，留空则按开始 / 结束时间自动计算</span>
          </div>
        </el-form-item>
        <el-form-item label="备注">
          <el-input v-model="form.remark" type="textarea" :rows="2" maxlength="200" show-word-limit />
        </el-form-item>
      </el-form>
      <el-alert
        type="info"
        :closable="false"
        show-icon
        title="新建的考试默认为草稿状态：需先配置考场与监考，再执行发布。"
      />
      <template #footer>
        <el-button @click="formVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submitForm">保存</el-button>
      </template>
    </el-dialog>

    <!-- 考场与监考配置弹窗 -->
    <el-dialog v-model="arrangeVisible" title="考场与监考配置" width="900px" destroy-on-close @closed="resetArrange">
      <div v-loading="arrangeLoading">
        <div v-if="arrangeExam" class="arrange-meta">
          <div class="meta-title">{{ arrangeExam.examName }}</div>
          <div class="muted">
            {{ arrangeExam.examNo }} · {{ examTypeLabel(arrangeExam.examType) }} ·
            {{ arrangeExam.examDate }} {{ arrangeExam.startTime }}-{{ arrangeExam.endTime }} ·
            {{ examStatusLabel(arrangeExam.status) }}
          </div>
        </div>
        <el-alert
          v-if="arrangeEditable"
          type="warning"
          :closable="false"
          show-icon
          title="请先保存考场，再配置监考；修改考场会重建考场记录，需重新保存监考。发布前需至少一名主监考。"
        />
        <el-alert
          v-else
          type="info"
          :closable="false"
          show-icon
          title="只有草稿状态的考试可以修改考场与监考，当前为只读查看。"
        />

        <div class="section-title">考场安排</div>
        <el-table :data="roomDrafts" size="small" class="data-table" empty-text="暂无考场，请添加">
          <el-table-column label="顺序" width="110">
            <template #default="{ row }">
              <el-input-number
                v-model="row.roomOrder"
                :min="1"
                :max="99"
                size="small"
                controls-position="right"
                :disabled="!arrangeEditable"
              />
            </template>
          </el-table-column>
          <el-table-column label="教室" min-width="240">
            <template #default="{ row }">
              <el-select
                v-model="row.classroomId"
                placeholder="请选择教室"
                filterable
                class="form-control"
                :disabled="!arrangeEditable"
                @change="handleRoomClassroomChange(row)"
              >
                <el-option
                  v-for="room in classroomOptions"
                  :key="room.id"
                  :label="classroomLabel(room)"
                  :value="room.id"
                />
              </el-select>
            </template>
          </el-table-column>
          <el-table-column label="座位数" width="150">
            <template #default="{ row }">
              <el-input-number
                v-model="row.seatCount"
                :min="1"
                :max="999"
                size="small"
                controls-position="right"
                :disabled="!arrangeEditable"
              />
            </template>
          </el-table-column>
          <el-table-column label="操作" width="90">
            <template #default="{ $index }">
              <el-button v-if="arrangeEditable" link type="danger" @click="removeRoomRow($index)">移除</el-button>
            </template>
          </el-table-column>
        </el-table>
        <div v-if="arrangeEditable" class="section-actions">
          <el-button :icon="Plus" @click="addRoomRow">添加考场</el-button>
          <el-button type="primary" :loading="savingRooms" @click="submitRooms">保存考场</el-button>
        </div>

        <div class="section-title">监考安排</div>
        <el-table :data="invigilatorDrafts" size="small" class="data-table" empty-text="暂无监考，请添加">
          <el-table-column label="考场" min-width="220">
            <template #default="{ row }">
              <el-select
                v-model="row.roomId"
                placeholder="请选择考场"
                filterable
                class="form-control"
                :disabled="!arrangeEditable"
              >
                <el-option
                  v-for="room in savedRooms"
                  :key="room.id"
                  :label="`${room.buildingName || ''} ${room.roomNo || ''}`.trim()"
                  :value="room.id"
                />
              </el-select>
            </template>
          </el-table-column>
          <el-table-column label="监考教师" min-width="220">
            <template #default="{ row }">
              <el-select
                v-model="row.teacherId"
                placeholder="请选择教师"
                filterable
                class="form-control"
                :disabled="!arrangeEditable"
              >
                <el-option
                  v-for="teacher in teacherOptions"
                  :key="teacher.id"
                  :label="`${teacher.teacherNo} ${teacher.teacherName}`"
                  :value="teacher.id"
                />
              </el-select>
            </template>
          </el-table-column>
          <el-table-column label="角色" width="160">
            <template #default="{ row }">
              <el-select v-model="row.role" class="form-control" :disabled="!arrangeEditable">
                <el-option label="主监考" value="CHIEF" />
                <el-option label="监考" value="INVIGILATOR" />
              </el-select>
            </template>
          </el-table-column>
          <el-table-column label="操作" width="90">
            <template #default="{ $index }">
              <el-button v-if="arrangeEditable" link type="danger" @click="removeInvigilatorRow($index)">移除</el-button>
            </template>
          </el-table-column>
        </el-table>
        <div v-if="arrangeEditable" class="section-actions">
          <el-button :icon="Plus" :disabled="savedRooms.length === 0" @click="addInvigilatorRow">添加监考</el-button>
          <el-button type="primary" :loading="savingInvigilators" @click="submitInvigilators">保存监考</el-button>
        </div>
        <el-empty
          v-if="!arrangeLoading && savedRooms.length === 0 && roomDrafts.length === 0"
          description="尚未配置考场与监考"
          :image-size="72"
        />
      </div>
      <template #footer>
        <el-button @click="arrangeVisible = false">关闭</el-button>
      </template>
    </el-dialog>

    <!-- 冲突检测弹窗 -->
    <el-dialog v-model="conflictVisible" title="考试冲突检测" width="820px" destroy-on-close @closed="resetConflict">
      <div v-loading="conflictLoading">
        <div v-if="conflictExam" class="arrange-meta">
          <div class="meta-title">{{ conflictExam.examName }}</div>
          <div class="muted">
            {{ conflictExam.examDate }} {{ conflictExam.startTime }}-{{ conflictExam.endTime }} ·
            教室 {{ conflictClassroomIds.length }} 间 · 监考 {{ conflictTeacherCount }} 人
          </div>
        </div>
        <div class="filters conflict-actions">
          <el-button type="primary" :icon="Search" :loading="conflictLoading" @click="runConflictDetect">重新检测</el-button>
        </div>
        <el-alert
          v-if="conflictResult"
          :type="conflictResult.conflict ? 'error' : 'success'"
          :title="conflictResult.conflict ? '检测到冲突，请调整考试时间、考场或监考教师' : '未检测到冲突，可以发布考试'"
          :closable="false"
          show-icon
        />
        <template v-if="conflictResult && conflictResult.conflict">
          <div v-for="section in conflictSections" :key="section.key" class="conflict-section">
            <div class="section-title">{{ section.title }}（{{ section.items.length }}）</div>
            <el-table :data="section.items" size="small" class="data-table" empty-text="无">
              <el-table-column
                v-for="column in section.columns"
                :key="column.prop"
                :label="column.label"
                min-width="130"
                show-overflow-tooltip
              >
                <template #default="{ row }">{{ conflictCell(row, column) }}</template>
              </el-table-column>
            </el-table>
          </div>
        </template>
        <el-empty
          v-else-if="!conflictLoading && !conflictResult"
          description="暂无检测结果，请点击「重新检测」"
          :image-size="72"
        />
      </div>
      <template #footer>
        <el-button @click="conflictVisible = false">关闭</el-button>
      </template>
    </el-dialog>

    <!-- 考生名单抽屉 -->
    <el-drawer v-model="studentsVisible" title="考生名单与排座" size="860px" destroy-on-close @closed="resetStudents">
      <div v-if="studentsExam" class="arrange-meta">
        <div class="meta-title">{{ studentsExam.examName }}</div>
        <div class="muted">
          {{ studentsExam.examNo }} · {{ studentsExam.examDate }} {{ studentsExam.startTime }}-{{
            studentsExam.endTime
          }}
        </div>
      </div>
      <div class="filters">
        <el-select v-model="studentQuery.roomId" placeholder="全部考场" class="filter" clearable @change="handleStudentSearch">
          <el-option
            v-for="room in studentRooms"
            :key="room.id"
            :label="`${room.buildingName || ''} ${room.roomNo || ''}`.trim()"
            :value="room.id"
          />
        </el-select>
        <el-input
          v-model="studentQuery.keyword"
          placeholder="学号 / 姓名"
          class="filter filter-wide"
          clearable
          @keyup.enter="handleStudentSearch"
        />
        <el-button type="primary" :icon="Search" @click="handleStudentSearch">查询</el-button>
        <el-button :icon="Refresh" :loading="syncing" @click="handleSyncStudents">同步选课名单</el-button>
        <el-button type="primary" plain :loading="seating" @click="handleAutoSeating">自动排座</el-button>
      </div>
      <el-table
        v-loading="studentsLoading"
        :data="studentRows"
        stripe
        class="data-table"
        empty-text="暂无考生，请先同步选课名单"
      >
        <el-table-column prop="studentNo" label="学号" min-width="130" />
        <el-table-column prop="studentName" label="姓名" min-width="110" />
        <el-table-column prop="roomNo" label="考场" min-width="110">
          <template #default="{ row }">{{ row.roomNo || '-' }}</template>
        </el-table-column>
        <el-table-column prop="seatNo" label="座位号" min-width="110">
          <template #default="{ row }">{{ row.seatNo || '-' }}</template>
        </el-table-column>
        <el-table-column prop="admissionNo" label="准考证号" min-width="150">
          <template #default="{ row }">{{ row.admissionNo || '-' }}</template>
        </el-table-column>
        <el-table-column label="考试状态" width="110">
          <template #default="{ row }">{{ examStudentStatusLabel(row.examStatus) }}</template>
        </el-table-column>
        <el-table-column label="成绩" width="90">
          <template #default="{ row }">{{ row.score || '-' }}</template>
        </el-table-column>
      </el-table>
      <div class="pager">
        <el-pagination
          v-model:current-page="studentPage.pageNum"
          v-model:page-size="studentPage.pageSize"
          :total="studentPage.total"
          :page-sizes="[10, 20, 50]"
          layout="total, sizes, prev, pager, next"
          background
          @current-change="loadStudents"
          @size-change="handleStudentSizeChange"
        />
      </div>
    </el-drawer>
  </div>
</template>

<script setup lang="ts">
/**
 * 管理端 - 考试安排管理。
 * 覆盖考试分页查询、新建 / 编辑、发布 / 取消 / 删除、考场与监考配置、冲突检测、
 * 考生名单同步与自动排座，以及考试安排 CSV 导出。
 */
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox, type FormInstance, type FormRules } from 'element-plus'
import { Download, Plus, Refresh, RefreshLeft, Search } from '@element-plus/icons-vue'
import { fetchCurrentTerm, fetchOptions, type BaseOption } from '@/api/base'
import {
  autoSeatExam,
  cancelExam,
  createExam,
  deleteExam,
  detectExamConflicts,
  EXAM_STATUS_LABELS,
  EXAM_STUDENT_STATUS_LABELS,
  EXAM_TYPE_LABELS,
  exportExams,
  fetchExamClassOptions,
  fetchExamClassroomOptions,
  fetchExamDetail,
  fetchExamInvigilators,
  fetchExamRooms,
  fetchExams,
  fetchExamStatistics,
  fetchExamStudents,
  fetchExamTeacherOptions,
  fetchMyExams,
  publishExam,
  saveExamInvigilators,
  saveExamRooms,
  syncExamStudents,
  updateExam,
  type ExamClassOption,
  type ExamClassroomOption,
  type ExamConflictItem,
  type ExamConflictResult,
  type ExamDetail,
  type ExamInvigilatorInput,
  type ExamRoom,
  type ExamRoomInput,
  type ExamRow,
  type ExamSaveInput,
  type ExamStatistics,
  type ExamStudentRow,
  type ExamTeacherOption,
  type ExamType,
  type ExamStatus,
  type InvigilatorRole
} from '@/api/exams'
import { exportFilename, saveBlob } from '@/utils/download'

/** 考试类型下拉选项 */
const EXAM_TYPE_OPTIONS: Array<{ value: ExamType; label: string }> = [
  { value: 'FINAL', label: EXAM_TYPE_LABELS.FINAL },
  { value: 'MAKEUP', label: EXAM_TYPE_LABELS.MAKEUP },
  { value: 'DELAYED', label: EXAM_TYPE_LABELS.DELAYED },
  { value: 'UNIFIED', label: EXAM_TYPE_LABELS.UNIFIED }
]

/** 考试状态下拉选项 */
const EXAM_STATUS_OPTIONS: Array<{ value: ExamStatus; label: string }> = [
  { value: 'DRAFT', label: EXAM_STATUS_LABELS.DRAFT },
  { value: 'PUBLISHED', label: EXAM_STATUS_LABELS.PUBLISHED },
  { value: 'FINISHED', label: EXAM_STATUS_LABELS.FINISHED },
  { value: 'CANCELED', label: EXAM_STATUS_LABELS.CANCELED }
]

/** 考场草稿行 */
interface RoomDraft {
  classroomId: string
  seatCount: number
  roomOrder: number
}

/** 监考草稿行 */
interface InvigilatorDraft {
  roomId: string
  teacherId: string
  role: InvigilatorRole
}

/** 冲突表格列定义 */
interface ConflictColumn {
  label: string
  prop: string
  formatter?: (row: ExamConflictItem) => string
}

/** 冲突分组定义 */
interface ConflictSection {
  key: string
  title: string
  items: ExamConflictItem[]
  columns: ConflictColumn[]
}

const terms = ref<BaseOption[]>([])
const loading = ref(false)
const exporting = ref(false)
const rows = ref<ExamRow[]>([])
const statistics = ref<ExamStatistics | null>(null)
const page = reactive({ pageNum: 1, pageSize: 10, total: 0 })
const query = reactive({ termId: '', examType: '', status: '', keyword: '' })

/** 下拉选项：教学班、教室、教师 */
const classOptions = ref<ExamClassOption[]>([])
const classroomOptions = ref<ExamClassroomOption[]>([])
const teacherOptions = ref<ExamTeacherOption[]>([])

/* ------------------------- 新建 / 编辑弹窗 ------------------------- */
const formVisible = ref(false)
const saving = ref(false)
const editingId = ref('')
const formRef = ref<FormInstance>()
const form = reactive<ExamSaveInput>({
  termId: '',
  classId: '',
  examType: 'FINAL',
  examName: '',
  examDate: '',
  startTime: '',
  endTime: '',
  durationMinutes: undefined,
  remark: ''
})
const formRules: FormRules = {
  termId: [{ required: true, message: '请选择学期', trigger: 'change' }],
  classId: [{ required: true, message: '请选择教学班', trigger: 'change' }],
  examType: [{ required: true, message: '请选择考试类型', trigger: 'change' }],
  examName: [{ required: true, message: '请输入考试名称', trigger: 'blur' }],
  examDate: [{ required: true, message: '请选择考试日期', trigger: 'change' }],
  startTime: [{ required: true, message: '请选择开始时间', trigger: 'change' }],
  endTime: [{ required: true, message: '请选择结束时间', trigger: 'change' }]
}

/* ------------------------- 考场与监考弹窗 ------------------------- */
const arrangeVisible = ref(false)
const arrangeLoading = ref(false)
const arrangeExam = ref<ExamRow | null>(null)
const savedRooms = ref<ExamRoom[]>([])
const roomDrafts = ref<RoomDraft[]>([])
const invigilatorDrafts = ref<InvigilatorDraft[]>([])
const savingRooms = ref(false)
const savingInvigilators = ref(false)
const arrangeEditable = computed(() => arrangeExam.value?.status === 'DRAFT')

/* --------------------------- 冲突检测弹窗 -------------------------- */
const conflictVisible = ref(false)
const conflictLoading = ref(false)
const conflictExam = ref<ExamRow | null>(null)
const conflictResult = ref<ExamConflictResult | null>(null)
const conflictClassroomIds = ref<string[]>([])
const conflictInvigilatorIds = ref<string[]>([])
const conflictTeacherCount = computed(() => conflictInvigilatorIds.value.length)

/** 把四类冲突整理成可循环渲染的分组表格 */
const conflictSections = computed<ConflictSection[]>(() => {
  const result = conflictResult.value
  if (!result) return []
  const baseColumns: ConflictColumn[] = [
    { label: '考试编号', prop: 'examNo' },
    { label: '考试名称', prop: 'examName' },
    { label: '考试日期', prop: 'examDate' },
    {
      label: '考试时间',
      prop: 'timeRange',
      formatter: (row) => `${textOf(row.startTime)} - ${textOf(row.endTime)}`
    }
  ]
  return [
    {
      key: 'student',
      title: '学生考试冲突',
      items: result.studentConflicts ?? [],
      columns: baseColumns
    },
    {
      key: 'room',
      title: '教室占用冲突',
      items: result.roomConflicts ?? [],
      columns: [
        { label: '教室', prop: 'roomNo' },
        ...baseColumns
      ]
    },
    {
      key: 'invigilator',
      title: '监考教师冲突',
      items: result.invigilatorConflicts ?? [],
      columns: [
        { label: '监考教师', prop: 'teacherName' },
        ...baseColumns
      ]
    },
    {
      key: 'teaching',
      title: '教师授课冲突',
      items: result.teachingConflicts ?? [],
      columns: [
        { label: '班级', prop: 'classCode' },
        { label: '课程', prop: 'courseName' },
        {
          label: '上课周次',
          prop: 'weeks',
          formatter: (row) => `${textOf(row.weekStart)}-${textOf(row.weekEnd)} 周`
        },
        {
          label: '上课时间',
          prop: 'timeRange',
          formatter: (row) => `${textOf(row.startTime)} - ${textOf(row.endTime)}`
        }
      ]
    }
  ]
})

/* --------------------------- 考生名单抽屉 -------------------------- */
const studentsVisible = ref(false)
const studentsLoading = ref(false)
const studentsExam = ref<ExamRow | null>(null)
const studentRooms = ref<ExamRoom[]>([])
const studentRows = ref<ExamStudentRow[]>([])
const studentQuery = reactive({ roomId: '', keyword: '' })
const studentPage = reactive({ pageNum: 1, pageSize: 10, total: 0 })
const syncing = ref(false)
const seating = ref(false)

/** 学期下拉展示文案 */
function termLabel(term: BaseOption): string {
  return term.code ? `${term.name}（${term.code}）` : term.name
}

/** 教室下拉展示文案 */
function classroomLabel(room: ExamClassroomOption): string {
  return `${room.buildingName || ''} ${room.roomNo}（容量 ${room.capacity}）`.trim()
}

/** 考试类型中文 */
function examTypeLabel(value: string): string {
  return EXAM_TYPE_LABELS[value as ExamType] || value || '-'
}

/** 考试状态中文 */
function examStatusLabel(value: string): string {
  return EXAM_STATUS_LABELS[value as ExamStatus] || value || '-'
}

/** 考试状态标签颜色 */
function examStatusTagType(value: string): '' | 'success' | 'warning' | 'info' | 'danger' {
  if (value === 'PUBLISHED') return 'success'
  if (value === 'DRAFT') return 'warning'
  if (value === 'CANCELED') return 'danger'
  return 'info'
}

/** 考生考试状态中文 */
function examStudentStatusLabel(value: string): string {
  return EXAM_STUDENT_STATUS_LABELS[value] || value || '-'
}

/** 发布时间只展示到分钟 */
function formatDateTime(value: string): string {
  if (!value) return '-'
  return value.length > 16 ? value.slice(0, 16) : value
}

/** 冲突单元格取值 */
function conflictCell(row: ExamConflictItem, column: ConflictColumn): string {
  if (column.formatter) return column.formatter(row)
  return textOf(row[column.prop])
}

/** 把未知值安全转为展示文本 */
function textOf(value: unknown): string {
  if (value === null || value === undefined || value === '') return '-'
  return String(value)
}

/** 加载学期、教学班、教室、教师等下拉选项 */
async function loadOptions(): Promise<void> {
  try {
    const options = await fetchOptions('term')
    terms.value = options
    if (!query.termId) {
      try {
        const current = await fetchCurrentTerm()
        query.termId = current.id
      } catch {
        // 没有当前学期时保持“全部学期”查询
      }
    }
  } catch {
    terms.value = []
  }
  try {
    classOptions.value = await fetchExamClassOptions()
  } catch {
    classOptions.value = []
  }
  try {
    classroomOptions.value = await fetchExamClassroomOptions()
  } catch {
    classroomOptions.value = []
  }
  try {
    teacherOptions.value = await fetchExamTeacherOptions()
  } catch {
    teacherOptions.value = []
  }
}

/** 加载考试分页数据 */
async function loadExams(): Promise<void> {
  loading.value = true
  try {
    const result = await fetchExams({
      termId: query.termId || undefined,
      examType: query.examType || undefined,
      status: query.status || undefined,
      keyword: query.keyword.trim() || undefined,
      pageNum: page.pageNum,
      pageSize: page.pageSize
    })
    rows.value = result.records
    page.total = Number(result.total) || 0
  } catch {
    rows.value = []
    page.total = 0
  } finally {
    loading.value = false
  }
}

/** 加载考试统计卡片 */
async function loadStatistics(): Promise<void> {
  try {
    statistics.value = await fetchExamStatistics(query.termId || undefined)
  } catch {
    statistics.value = null
  }
}

/** 查询：重置到第一页并刷新列表与统计 */
async function handleSearch(): Promise<void> {
  page.pageNum = 1
  await Promise.all([loadExams(), loadStatistics()])
}

/** 重置筛选条件 */
async function handleReset(): Promise<void> {
  query.examType = ''
  query.status = ''
  query.keyword = ''
  page.pageNum = 1
  await Promise.all([loadExams(), loadStatistics()])
}

/** 修改每页条数 */
async function handleSizeChange(): Promise<void> {
  page.pageNum = 1
  await loadExams()
}

/** 导出考试安排 CSV */
async function handleExport(): Promise<void> {
  exporting.value = true
  try {
    const blob = await exportExams(query.termId || undefined)
    saveBlob(blob, exportFilename('考试安排', 'csv'))
    ElMessage.success('考试安排已导出')
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '导出失败')
  } finally {
    exporting.value = false
  }
}

/** 打开新建弹窗 */
function openCreate(): void {
  editingId.value = ''
  form.termId = query.termId || terms.value[0]?.id || ''
  form.classId = ''
  form.examType = 'FINAL'
  form.examName = ''
  form.examDate = ''
  form.startTime = ''
  form.endTime = ''
  form.durationMinutes = undefined
  form.remark = ''
  formVisible.value = true
}

/** 打开编辑弹窗（仅草稿可编辑） */
async function openEdit(row: ExamRow): Promise<void> {
  editingId.value = row.id
  try {
    const detail: ExamDetail = await fetchExamDetail(row.id)
    form.termId = detail.termId
    form.classId = detail.classId || ''
    form.examType = detail.examType
    form.examName = detail.examName
    form.examDate = detail.examDate
    form.startTime = detail.startTime
    form.endTime = detail.endTime
    form.durationMinutes = Number(detail.durationMinutes) || undefined
    form.remark = detail.remark || ''
  } catch {
    // 详情加载失败时回退到列表行数据，保证编辑弹窗仍可操作
    form.termId = row.termId
    form.classId = row.classId || ''
    form.examType = row.examType
    form.examName = row.examName
    form.examDate = row.examDate
    form.startTime = row.startTime
    form.endTime = row.endTime
    form.durationMinutes = Number(row.durationMinutes) || undefined
    form.remark = row.remark || ''
  }
  formVisible.value = true
}

/** 关闭弹窗后清理表单 */
function resetForm(): void {
  editingId.value = ''
  formRef.value?.clearValidate()
}

/** 校验并提交考试表单 */
async function submitForm(): Promise<void> {
  if (!formRef.value) return
  try {
    await formRef.value.validate()
  } catch {
    return
  }
  if (form.startTime && form.endTime && form.startTime >= form.endTime) {
    ElMessage.warning('结束时间必须晚于开始时间')
    return
  }
  const payload: ExamSaveInput = {
    termId: form.termId,
    classId: form.classId || undefined,
    examType: form.examType,
    examName: form.examName.trim(),
    examDate: form.examDate,
    startTime: form.startTime,
    endTime: form.endTime,
    durationMinutes: form.durationMinutes || undefined,
    remark: form.remark || undefined
  }
  saving.value = true
  try {
    if (editingId.value) {
      await updateExam(editingId.value, payload)
      ElMessage.success('考试安排已更新')
    } else {
      await createExam(payload)
      ElMessage.success('考试安排已创建，请继续配置考场与监考')
    }
    formVisible.value = false
    await Promise.all([loadExams(), loadStatistics()])
  } catch {
    // 错误提示由 http 层统一处理
  } finally {
    saving.value = false
  }
}

/** 发布考试 */
async function handlePublish(row: ExamRow): Promise<void> {
  try {
    await ElMessageBox.confirm(
      `发布「${row.examName}」后将自动同步考生名单，并校验考场、监考、容量与四维冲突，确认发布？`,
      '发布考试',
      { type: 'warning', confirmButtonText: '确定发布', cancelButtonText: '取消' }
    )
  } catch {
    return
  }
  try {
    await publishExam(row.id)
    ElMessage.success('考试已发布')
    await Promise.all([loadExams(), loadStatistics()])
  } catch {
    // 错误提示由 http 层统一处理
  }
}

/** 取消考试 */
async function handleCancel(row: ExamRow): Promise<void> {
  try {
    await ElMessageBox.confirm(`取消「${row.examName}」后学生将无法查看该考试，确认取消？`, '取消考试', {
      type: 'warning',
      confirmButtonText: '确定取消',
      cancelButtonText: '返回'
    })
  } catch {
    return
  }
  try {
    await cancelExam(row.id)
    ElMessage.success('考试已取消')
    await Promise.all([loadExams(), loadStatistics()])
  } catch {
    // 错误提示由 http 层统一处理
  }
}

/** 删除考试 */
async function handleDelete(row: ExamRow): Promise<void> {
  try {
    await ElMessageBox.confirm(`删除「${row.examName}」后不可恢复，确认删除该草稿考试？`, '删除考试', {
      type: 'warning',
      confirmButtonText: '确定删除',
      cancelButtonText: '取消'
    })
  } catch {
    return
  }
  try {
    await deleteExam(row.id)
    ElMessage.success('考试已删除')
    await Promise.all([loadExams(), loadStatistics()])
  } catch {
    // 错误提示由 http 层统一处理
  }
}

/* ------------------------- 考场与监考逻辑 ------------------------- */
/** 打开考场与监考配置弹窗并加载明细 */
async function openArrange(row: ExamRow): Promise<void> {
  arrangeExam.value = row
  arrangeVisible.value = true
  arrangeLoading.value = true
  try {
    const [rooms, invigilators] = await Promise.all([fetchExamRooms(row.id), fetchExamInvigilators(row.id)])
    savedRooms.value = rooms
    roomDrafts.value = rooms.map((room) => ({
      classroomId: room.classroomId,
      seatCount: Number(room.seatCount) || 0,
      roomOrder: Number(room.roomOrder) || 1
    }))
    invigilatorDrafts.value = invigilators.map((item) => ({
      roomId: item.roomId,
      teacherId: item.teacherId,
      role: item.role
    }))
  } catch {
    savedRooms.value = []
    roomDrafts.value = []
    invigilatorDrafts.value = []
  } finally {
    arrangeLoading.value = false
  }
}

/** 重置考场与监考弹窗状态 */
function resetArrange(): void {
  arrangeLoading.value = false
  arrangeExam.value = null
  savedRooms.value = []
  roomDrafts.value = []
  invigilatorDrafts.value = []
}

/** 新增一行考场草稿 */
function addRoomRow(): void {
  roomDrafts.value.push({ classroomId: '', seatCount: 0, roomOrder: roomDrafts.value.length + 1 })
}

/** 移除一行考场草稿 */
function removeRoomRow(index: number): void {
  roomDrafts.value.splice(index, 1)
}

/** 选择教室后默认按教室容量填充座位数 */
function handleRoomClassroomChange(row: RoomDraft): void {
  const classroom = classroomOptions.value.find((item) => item.id === row.classroomId)
  if (classroom) {
    row.seatCount = Number(classroom.capacity) || row.seatCount
  }
}

/** 新增一行监考草稿 */
function addInvigilatorRow(): void {
  invigilatorDrafts.value.push({
    roomId: savedRooms.value[0]?.id || '',
    teacherId: '',
    role: 'INVIGILATOR'
  })
}

/** 移除一行监考草稿 */
function removeInvigilatorRow(index: number): void {
  invigilatorDrafts.value.splice(index, 1)
}

/** 保存考场 */
async function submitRooms(): Promise<void> {
  if (!arrangeExam.value) return
  if (roomDrafts.value.length === 0) {
    ElMessage.warning('请至少添加一间考场')
    return
  }
  const rooms: ExamRoomInput[] = []
  for (const row of roomDrafts.value) {
    if (!row.classroomId) {
      ElMessage.warning('请为每一行考场选择教室')
      return
    }
    if (!row.seatCount || row.seatCount <= 0) {
      ElMessage.warning('考场座位数必须大于 0')
      return
    }
    rooms.push({ classroomId: row.classroomId, seatCount: row.seatCount, roomOrder: row.roomOrder })
  }
  savingRooms.value = true
  try {
    await saveExamRooms(arrangeExam.value.id, rooms)
    // 保存后重新读取考场，拿到后端生成的考场 ID，供监考下拉使用
    savedRooms.value = await fetchExamRooms(arrangeExam.value.id)
    roomDrafts.value = savedRooms.value.map((room) => ({
      classroomId: room.classroomId,
      seatCount: Number(room.seatCount) || 0,
      roomOrder: Number(room.roomOrder) || 1
    }))
    // 考场重建后旧监考记录的 roomId 已失效，需重新配置
    invigilatorDrafts.value = []
    ElMessage.success('考场已保存，请重新配置监考')
    await loadExams()
  } catch {
    // 错误提示由 http 层统一处理
  } finally {
    savingRooms.value = false
  }
}

/** 保存监考 */
async function submitInvigilators(): Promise<void> {
  if (!arrangeExam.value) return
  if (invigilatorDrafts.value.length === 0) {
    ElMessage.warning('请至少添加一名监考教师')
    return
  }
  if (savedRooms.value.length === 0) {
    ElMessage.warning('请先保存考场，再配置监考')
    return
  }
  let chiefCount = 0
  const invigilators: ExamInvigilatorInput[] = []
  for (const row of invigilatorDrafts.value) {
    if (!row.roomId) {
      ElMessage.warning('请为每条监考记录选择考场')
      return
    }
    if (!row.teacherId) {
      ElMessage.warning('请为每条监考记录选择教师')
      return
    }
    if (row.role === 'CHIEF') chiefCount += 1
    invigilators.push({ roomId: row.roomId, teacherId: row.teacherId, role: row.role })
  }
  if (chiefCount === 0) {
    ElMessage.warning('请至少设置一名主监考')
    return
  }
  savingInvigilators.value = true
  try {
    await saveExamInvigilators(arrangeExam.value.id, invigilators)
    ElMessage.success('监考安排已保存')
    invigilatorDrafts.value = (await fetchExamInvigilators(arrangeExam.value.id)).map((item) => ({
      roomId: item.roomId,
      teacherId: item.teacherId,
      role: item.role
    }))
    await loadExams()
  } catch {
    // 错误提示由 http 层统一处理
  } finally {
    savingInvigilators.value = false
  }
}

/* --------------------------- 冲突检测逻辑 ------------------------- */
/** 打开冲突检测弹窗，加载考场 / 监考并立即检测一次 */
async function openConflict(row: ExamRow): Promise<void> {
  conflictExam.value = row
  conflictResult.value = null
  conflictVisible.value = true
  conflictLoading.value = true
  try {
    const [rooms, invigilators] = await Promise.all([fetchExamRooms(row.id), fetchExamInvigilators(row.id)])
    conflictClassroomIds.value = rooms.map((room) => room.classroomId)
    conflictInvigilatorIds.value = invigilators.map((item) => item.teacherId)
  } catch {
    conflictClassroomIds.value = []
    conflictInvigilatorIds.value = []
  } finally {
    conflictLoading.value = false
  }
  await runConflictDetect()
}

/** 执行冲突检测 */
async function runConflictDetect(): Promise<void> {
  if (!conflictExam.value) return
  conflictLoading.value = true
  try {
    conflictResult.value = await detectExamConflicts({
      examId: conflictExam.value.id,
      termId: conflictExam.value.termId || undefined,
      classId: conflictExam.value.classId || undefined,
      examDate: conflictExam.value.examDate,
      startTime: conflictExam.value.startTime,
      endTime: conflictExam.value.endTime,
      classroomIds: conflictClassroomIds.value,
      invigilatorIds: conflictInvigilatorIds.value
    })
  } catch {
    conflictResult.value = null
  } finally {
    conflictLoading.value = false
  }
}

/** 重置冲突检测状态 */
function resetConflict(): void {
  conflictExam.value = null
  conflictResult.value = null
  conflictClassroomIds.value = []
  conflictInvigilatorIds.value = []
  conflictLoading.value = false
}

/* --------------------------- 考生名单逻辑 -------------------------- */
/** 打开考生抽屉并加载考场与考生 */
async function openStudents(row: ExamRow): Promise<void> {
  studentsExam.value = row
  studentsVisible.value = true
  studentQuery.roomId = ''
  studentQuery.keyword = ''
  studentPage.pageNum = 1
  studentPage.total = 0
  try {
    studentRooms.value = await fetchExamRooms(row.id)
  } catch {
    studentRooms.value = []
  }
  await loadStudents()
}

/** 加载考生分页 */
async function loadStudents(): Promise<void> {
  if (!studentsExam.value) return
  studentsLoading.value = true
  try {
    const result = await fetchExamStudents(studentsExam.value.id, {
      roomId: studentQuery.roomId || undefined,
      keyword: studentQuery.keyword.trim() || undefined,
      pageNum: studentPage.pageNum,
      pageSize: studentPage.pageSize
    })
    studentRows.value = result.records
    studentPage.total = Number(result.total) || 0
  } catch {
    studentRows.value = []
    studentPage.total = 0
  } finally {
    studentsLoading.value = false
  }
}

/** 考生筛选查询 */
async function handleStudentSearch(): Promise<void> {
  studentPage.pageNum = 1
  await loadStudents()
}

/** 考生分页大小变化 */
async function handleStudentSizeChange(): Promise<void> {
  studentPage.pageNum = 1
  await loadStudents()
}

/** 同步选课名单到考生表 */
async function handleSyncStudents(): Promise<void> {
  if (!studentsExam.value) return
  syncing.value = true
  try {
    const inserted = await syncExamStudents(studentsExam.value.id)
    ElMessage.success(`同步完成，新增 ${inserted} 名考生`)
    await loadStudents()
  } catch {
    // 错误提示由 http 层统一处理
  } finally {
    syncing.value = false
  }
}

/** 按学号自动排座 */
async function handleAutoSeating(): Promise<void> {
  if (!studentsExam.value) return
  try {
    await ElMessageBox.confirm(
      '将按学号升序、考场顺序依次分配考场与座位号，重复执行会覆盖原座位，确认继续？',
      '自动排座',
      { type: 'warning', confirmButtonText: '开始排座', cancelButtonText: '取消' }
    )
  } catch {
    return
  }
  seating.value = true
  try {
    const result = await autoSeatExam(studentsExam.value.id)
    ElMessage.success(`自动排座完成，共安排 ${result.seated} 名考生、${result.rooms} 间考场`)
    await loadStudents()
  } catch {
    // 错误提示由 http 层统一处理
  } finally {
    seating.value = false
  }
}

/** 重置考生抽屉状态 */
function resetStudents(): void {
  studentsExam.value = null
  studentRooms.value = []
  studentRows.value = []
  studentPage.total = 0
}

onMounted(async () => {
  await loadOptions()
  await Promise.all([loadExams(), loadStatistics()])
})
</script>

<style scoped>
.panel {
  margin-bottom: 16px;
  border-radius: var(--jwc-radius);
  border: 1px solid var(--jwc-border);
  box-shadow: var(--jwc-shadow);
}

.heading-actions {
  display: flex;
  align-items: center;
  gap: 10px;
}

.filters {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
}

.filter {
  width: 150px;
}

.filter-wide {
  width: 230px;
}

.form-control {
  width: 100%;
}

.time-range {
  display: flex;
  align-items: center;
  gap: 10px;
  width: 100%;
}

.time-picker {
  width: 180px;
}

.duration-row {
  display: flex;
  align-items: center;
  gap: 10px;
}

.arrange-meta {
  margin-bottom: 12px;
  padding: 12px 16px;
  border-radius: 12px;
  background: linear-gradient(120deg, rgba(47, 107, 255, 0.08), rgba(20, 184, 212, 0.08));
}

.meta-title {
  margin-bottom: 6px;
  font-size: 16px;
  font-weight: 600;
  color: var(--jwc-ink);
}

.section-title {
  margin: 20px 0 10px;
  padding-left: 10px;
  font-size: 15px;
  font-weight: 600;
  color: var(--jwc-ink);
  border-left: 3px solid var(--jwc-brand);
}

.section-actions {
  display: flex;
  gap: 10px;
  margin-top: 12px;
}

.conflict-actions {
  margin: 12px 0;
}

.conflict-section {
  margin-top: 12px;
}

.data-table {
  width: 100%;
}

.pager {
  display: flex;
  justify-content: flex-end;
  margin-top: 16px;
}

@media (max-width: 900px) {
  .filter,
  .filter-wide {
    width: 100%;
  }

  .time-range {
    flex-direction: column;
    align-items: stretch;
  }

  .time-picker {
    width: 100%;
  }
}
</style>