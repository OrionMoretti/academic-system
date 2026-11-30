<template>
  <div class="page-container">
    <div class="page-heading">
      <div>
        <h2 class="page-title">我的课程成绩录入</h2>
        <p class="page-subtitle">
          仅显示本人主讲或参与授课的教学班；录入分项成绩、计算总评后提交整班，提交后进入系部初审与教务复审。
        </p>
      </div>
    </div>
    <el-alert
      class="entry-tip"
      type="info"
      show-icon
      :closable="false"
      title="成绩录入说明"
      description="百分制课程需先配置考核方案并录入各分项成绩；五级制/两级制课程在提交前直接录入等级成绩。提交后成绩锁定，如需修改请通过成绩修改申请流程。"
    />
    <GradeEntryPanel mode="teacher" />
  </div>
</template>

<script setup lang="ts">
import GradeEntryPanel from '@/components/grade/GradeEntryPanel.vue'
</script>

<style scoped>
.entry-tip {
  margin-bottom: 16px;
  border-radius: 12px;
}
</style>