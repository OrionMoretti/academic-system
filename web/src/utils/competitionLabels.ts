/**
 * 模块 7「竞赛与竞赛学分」枚举中文标签。
 *
 * 与后端实体 comp_competition / comp_registration / comp_award / comp_credit_rule 的
 * 状态码一一对应，页面统一通过这里取 el-tag 的文案与颜色，不散落硬编码。
 */
export type TagType = 'primary' | 'success' | 'info' | 'warning' | 'danger'

export interface StatusMeta {
  label: string
  type: TagType
}

interface Option {
  value: string
  label: string
}

function meta(label: string, type: TagType): StatusMeta {
  return { label, type }
}

function lookup(map: Record<string, StatusMeta>, value?: string | null, fallback = '未知'): StatusMeta {
  if (!value) return meta(fallback, 'info')
  return map[value] ?? meta(fallback, 'info')
}

// ---------------------------------------------------------------------------
// 竞赛类型 / 级别 / 状态
// ---------------------------------------------------------------------------

const competitionTypeMap: Record<string, StatusMeta> = {
  COLLEGE: meta('学院竞赛', 'info'),
  MATH_MODEL: meta('数学建模', 'primary'),
  DISCIPLINE: meta('学科竞赛', 'success'),
  OTHER: meta('其他', 'warning')
}

export const COMPETITION_TYPE_OPTIONS = [
  { value: 'COLLEGE', label: '学院竞赛' },
  { value: 'MATH_MODEL', label: '数学建模' },
  { value: 'DISCIPLINE', label: '学科竞赛' },
  { value: 'OTHER', label: '其他' }
] as const

export const competitionTypeStatus = (value?: string | null): StatusMeta =>
  lookup(competitionTypeMap, value)

const levelMap: Record<string, StatusMeta> = {
  SCHOOL: meta('校级', 'info'),
  PROVINCIAL: meta('省级', 'primary'),
  NATIONAL: meta('国家级', 'danger')
}

export const COMPETITION_LEVEL_OPTIONS = [
  { value: 'SCHOOL', label: '校级' },
  { value: 'PROVINCIAL', label: '省级' },
  { value: 'NATIONAL', label: '国家级' }
] as const

export const competitionLevelStatus = (value?: string | null): StatusMeta =>
  lookup(levelMap, value)

const competitionStatusMap: Record<string, StatusMeta> = {
  DRAFT: meta('草稿', 'info'),
  PUBLISHED: meta('已发布', 'primary'),
  SIGNING: meta('报名中', 'success'),
  CLOSED: meta('已截止', 'warning'),
  FINISHED: meta('已结束', 'info')
}

export const COMPETITION_STATUS_OPTIONS = [
  { value: 'DRAFT', label: '草稿' },
  { value: 'PUBLISHED', label: '已发布' },
  { value: 'SIGNING', label: '报名中' },
  { value: 'CLOSED', label: '已截止' },
  { value: 'FINISHED', label: '已结束' }
] as const

export const competitionStatusStatus = (value?: string | null): StatusMeta =>
  lookup(competitionStatusMap, value)

// ---------------------------------------------------------------------------
// 报名
// ---------------------------------------------------------------------------

const registrationStatusMap: Record<string, StatusMeta> = {
  PENDING: meta('待审核', 'warning'),
  APPROVED: meta('已通过', 'success'),
  REJECTED: meta('已驳回', 'danger'),
  CANCELED: meta('已取消', 'info')
}

export const REGISTRATION_STATUS_OPTIONS = [
  { value: 'PENDING', label: '待审核' },
  { value: 'APPROVED', label: '已通过' },
  { value: 'REJECTED', label: '已驳回' },
  { value: 'CANCELED', label: '已取消' }
] as const

export const registrationStatusStatus = (value?: string | null): StatusMeta =>
  lookup(registrationStatusMap, value)

const teamRoleMap: Record<string, StatusMeta> = {
  LEADER: meta('队长', 'primary'),
  MEMBER: meta('队员', 'info'),
  INDIVIDUAL: meta('个人', 'success')
}

export const TEAM_ROLE_OPTIONS = [
  { value: 'LEADER', label: '队长' },
  { value: 'MEMBER', label: '队员' },
  { value: 'INDIVIDUAL', label: '个人' }
] as const

export const teamRoleStatus = (value?: string | null): StatusMeta => lookup(teamRoleMap, value)

// ---------------------------------------------------------------------------
// 获奖
// ---------------------------------------------------------------------------

const awardStatusMap: Record<string, StatusMeta> = {
  PENDING: meta('待审核', 'warning'),
  APPROVED: meta('已通过', 'success'),
  REJECTED: meta('已驳回', 'danger')
}

export const AWARD_STATUS_OPTIONS = [
  { value: 'PENDING', label: '待审核' },
  { value: 'APPROVED', label: '已通过' },
  { value: 'REJECTED', label: '已驳回' }
] as const

export const awardStatusStatus = (value?: string | null): StatusMeta =>
  lookup(awardStatusMap, value)

const awardLevelMap: Record<string, StatusMeta> = {
  FIRST: meta('一等奖', 'danger'),
  SECOND: meta('二等奖', 'warning'),
  THIRD: meta('三等奖', 'primary'),
  EXCELLENT: meta('优秀奖', 'success')
}

export const AWARD_LEVEL_OPTIONS = [
  { value: 'FIRST', label: '一等奖' },
  { value: 'SECOND', label: '二等奖' },
  { value: 'THIRD', label: '三等奖' },
  { value: 'EXCELLENT', label: '优秀奖' }
] as const

export const awardLevelStatus = (value?: string | null): StatusMeta =>
  lookup(awardLevelMap, value)

// ---------------------------------------------------------------------------
// 学分折算规则
// ---------------------------------------------------------------------------

const creditRuleStatusMap: Record<string, StatusMeta> = {
  '1': meta('启用', 'success'),
  '0': meta('停用', 'info')
}

export const CREDIT_RULE_STATUS_OPTIONS = [
  { value: '1', label: '启用' },
  { value: '0', label: '停用' }
] as const

export const creditRuleStatus = (value?: string | null): StatusMeta =>
  lookup(creditRuleStatusMap, value)

/** 竞赛证书 / 学分是否已折算的展示文案。 */
export const creditGeneratedLabel = (generated: boolean, credit?: string): string => {
  if (!generated) return '未折算'
  return credit ? `已折算 ${credit} 学分` : '已折算'
}

/** 学年选项：当前年及前后各若干年，供规则生效年份与试算使用。 */
export const effectiveYearOptions = (): Option[] => {
  const current = new Date().getFullYear()
  return [current + 1, current, current - 1, current - 2, current - 3].map((year) => ({
    value: String(year),
    label: `${year} 年`
  }))
}