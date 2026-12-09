import type {
  Application,
  ApplicationPayload,
  FilterKey,
  Interview,
  InterviewOverview,
  InterviewResult,
  Status,
} from './types'

export type StatusColumn = { key: Status; label: string; color: string; hex: string }

export const STATUS_COLUMNS: readonly StatusColumn[] = [
  { key: 'SAVED', label: '待投递', color: 'slate', hex: '#64748b' },
  { key: 'APPLIED', label: '已投递', color: 'blue', hex: '#3b82f6' },
  { key: 'WRITTEN_TEST', label: '笔试', color: 'violet', hex: '#8b5cf6' },
  { key: 'INTERVIEWING', label: '面试中', color: 'amber', hex: '#f59e0b' },
  { key: 'OFFER', label: 'Offer', color: 'green', hex: '#22c55e' },
  { key: 'REJECTED', label: '已拒绝', color: 'red', hex: '#ef4444' },
]

export const STATUS_LABELS: Record<Status, string> = {
  SAVED: '待投递',
  APPLIED: '已投递',
  WRITTEN_TEST: '笔试',
  INTERVIEWING: '面试中',
  OFFER: 'Offer',
  REJECTED: '已拒绝',
}

export const INTERVIEW_RESULT_LABELS: Record<InterviewResult, string> = {
  PENDING: '待定',
  PASSED: '通过',
  FAILED: '未通过',
}

const PROGRESSION: readonly Status[] = ['SAVED', 'APPLIED', 'WRITTEN_TEST', 'INTERVIEWING', 'OFFER']

export function statusLabel(status: Status): string {
  return STATUS_LABELS[status] ?? status
}

/** Returns the next stage in the hiring flow, or null for terminal stages. */
export function nextStatus(status: Status): Status | null {
  const index = PROGRESSION.indexOf(status)
  if (index < 0 || index >= PROGRESSION.length - 1) return null
  return PROGRESSION[index + 1] ?? null
}

export function canAdvance(status: Status): boolean {
  return nextStatus(status) !== null
}

export function matchesKeyword(application: Application, keyword: string): boolean {
  const needle = keyword.trim().toLowerCase()
  if (!needle) return true
  return `${application.company} ${application.position} ${application.city} ${application.source}`
    .toLowerCase()
    .includes(needle)
}

export function filterApplications(
  applications: readonly Application[],
  keyword: string,
  filter: FilterKey,
): Application[] {
  return applications.filter(
    (application) =>
      matchesKeyword(application, keyword) && (filter === 'ALL' || application.status === filter),
  )
}

export function countByStatus(applications: readonly Application[]): Record<Status, number> {
  const counts = Object.fromEntries(STATUS_COLUMNS.map((column) => [column.key, 0])) as Record<Status, number>
  for (const application of applications) {
    counts[application.status] += 1
  }
  return counts
}

export type PageSlice<T> = {
  items: T[]
  page: number
  pageSize: number
  pageCount: number
  total: number
  from: number
  to: number
}

/** Slices a list for client-side pagination and clamps the requested page. */
export function paginate<T>(items: readonly T[], page: number, pageSize: number): PageSlice<T> {
  const total = items.length
  const pageCount = Math.max(1, Math.ceil(total / pageSize))
  const current = Math.min(Math.max(1, Math.trunc(page)), pageCount)
  const start = (current - 1) * pageSize
  const slice = items.slice(start, start + pageSize)
  return {
    items: slice,
    page: current,
    pageSize,
    pageCount,
    total,
    from: total === 0 ? 0 : start + 1,
    to: start + slice.length,
  }
}

export function pageNumbers(current: number, pageCount: number, max = 5): number[] {
  if (pageCount <= max) {
    return Array.from({ length: pageCount }, (_, index) => index + 1)
  }
  let start = Math.max(1, current - Math.floor(max / 2))
  const end = Math.min(pageCount, start + max - 1)
  start = Math.max(1, end - max + 1)
  return Array.from({ length: end - start + 1 }, (_, index) => start + index)
}

export function groupCount(
  applications: readonly Application[],
  selector: (application: Application) => string,
): Array<[string, number]> {
  const counts = new Map<string, number>()
  for (const application of applications) {
    const key = selector(application).trim() || '未填写'
    counts.set(key, (counts.get(key) ?? 0) + 1)
  }
  return [...counts.entries()].sort(
    (left, right) => right[1] - left[1] || left[0].localeCompare(right[0], 'zh-Hans-CN'),
  )
}

export function cityStats(applications: readonly Application[]): Array<[string, number]> {
  return groupCount(applications, (application) => application.city)
}

export function sourceStats(applications: readonly Application[]): Array<[string, number]> {
  return groupCount(applications, (application) => application.source)
}

export function conversionRate(offers: number, activeApplications: number): number {
  if (activeApplications <= 0) return 0
  return Math.round((offers / activeApplications) * 100)
}

const ISO_DATE = /^\d{4}-\d{2}-\d{2}/

export function formatDate(value: string): string {
  return ISO_DATE.test(value) ? value.slice(0, 10) : '—'
}

export function formatMonthDay(value: string): string {
  return ISO_DATE.test(value) ? `${value.slice(5, 7)}/${value.slice(8, 10)}` : '—'
}

export function formatDateTime(value: string): string {
  if (!ISO_DATE.test(value)) return '—'
  return `${value.slice(0, 10)} ${value.slice(11, 16)}`.trim()
}

export function formatTime(value: string): string {
  return ISO_DATE.test(value) ? value.slice(11, 16) : ''
}

/** Local calendar date, avoiding the UTC shift of toISOString() in UTC+8. */
export function todayIso(now = new Date()): string {
  const local = new Date(now.getTime() - now.getTimezoneOffset() * 60_000)
  return local.toISOString().slice(0, 10)
}

export function addDaysIso(date: string, days: number): string {
  const [year, month, day] = date.split('-').map(Number)
  const shifted = new Date(Date.UTC(year, month - 1, day + days))
  return shifted.toISOString().slice(0, 10)
}

function utcDay(date: string): number {
  const [year, month, day] = date.split('-').map(Number)
  return Date.UTC(year, month - 1, day)
}

export function daysFromToday(date: string, today = todayIso()): number {
  return Math.round((utcDay(date) - utcDay(today)) / 86_400_000)
}

export type FollowUpTone = 'overdue' | 'today' | 'soon' | 'later'

export function followUpTone(application: Application, today = todayIso()): FollowUpTone | null {
  if (!application.nextActionAt) return null
  const days = daysFromToday(application.nextActionAt, today)
  if (days < 0) return 'overdue'
  if (days === 0) return 'today'
  if (days <= 7) return 'soon'
  return 'later'
}

export function followUpLabel(application: Application, today = todayIso()): string {
  if (!application.nextActionAt) return ''
  const days = daysFromToday(application.nextActionAt, today)
  if (days < 0) return `逾期 ${Math.abs(days)} 天`
  if (days === 0) return '今天'
  if (days === 1) return '明天'
  if (days <= 7) return `${days} 天后`
  return formatMonthDay(application.nextActionAt)
}

export function followUpAction(application: Application): string {
  return application.nextAction || '待跟进'
}

/** Applications with a reminder, ordered by the nearest due date. */
export function followUpTasks(applications: readonly Application[]): Application[] {
  return applications
    .filter((application) => Boolean(application.nextActionAt))
    .sort(
      (left, right) =>
        left.nextActionAt.localeCompare(right.nextActionAt) || left.id - right.id,
    )
}

export type FollowUpCounts = { overdue: number; today: number; week: number }

export function followUpCounts(applications: readonly Application[], today = todayIso()): FollowUpCounts {
  const counts: FollowUpCounts = { overdue: 0, today: 0, week: 0 }
  for (const application of applications) {
    if (!application.nextActionAt) continue
    const days = daysFromToday(application.nextActionAt, today)
    if (days < 0) counts.overdue += 1
    else if (days === 0) counts.today += 1
    else if (days <= 7) counts.week += 1
  }
  return counts
}

const ACTIVE_STATUSES: readonly Status[] = ['APPLIED', 'WRITTEN_TEST', 'INTERVIEWING']

/** Days since the record was last changed, for active applications only. */
export function staleDays(application: Application, today = todayIso()): number {
  if (!ACTIVE_STATUSES.includes(application.status) || !application.updatedAt) return 0
  const updatedDate = application.updatedAt.slice(0, 10)
  if (!ISO_DATE.test(updatedDate)) return 0
  const days = -daysFromToday(updatedDate, today)
  return days > 0 ? days : 0
}

export function staleApplications(
  applications: readonly Application[],
  today = todayIso(),
  threshold = 14,
): Application[] {
  return applications
    .filter((application) => staleDays(application, today) >= threshold)
    .sort((left, right) => staleDays(right, today) - staleDays(left, today))
}

/** Interview rounds happening now or later, nearest first. */
export function upcomingInterviews(
  interviews: readonly InterviewOverview[],
  now = new Date(),
): InterviewOverview[] {
  return interviews
    .filter((interview) => {
      if (!interview.interviewedAt) return false
      const timestamp = new Date(interview.interviewedAt).getTime()
      return Number.isFinite(timestamp) && timestamp >= now.getTime()
    })
    .sort((left, right) => left.interviewedAt.localeCompare(right.interviewedAt))
}

function csvCell(value: string | number | null | undefined): string {
  const text = value === null || value === undefined ? '' : String(value)
  return `"${text.replace(/"/g, '""')}"`
}

/** UTF-8 BOM + CRLF so Excel opens the Chinese headers correctly. */
export function applicationsToCsv(applications: readonly Application[]): string {
  const header = ['公司', '岗位', '城市', '来源', '阶段', '投递日期', '薪资下限', '薪资上限', '下一步行动', '提醒日期', '备注']
  const rows = applications.map((application) => [
    application.company,
    application.position,
    application.city,
    application.source,
    statusLabel(application.status),
    application.appliedAt,
    application.salaryMin,
    application.salaryMax,
    application.nextAction,
    application.nextActionAt,
    application.note,
  ])
  return `\uFEFF${[header, ...rows].map((row) => row.map(csvCell).join(',')).join('\r\n')}`
}

export function salaryLabel(min: number | null, max: number | null): string {
  if (min === null && max === null) return ''
  if (min !== null && max !== null) return `${min}–${max}`
  if (min !== null) return `${min} 起`
  return `最高 ${max}`
}

export function toApplicationPayload(application: Application): ApplicationPayload {
  return {
    company: application.company,
    position: application.position,
    city: application.city,
    source: application.source,
    status: application.status,
    appliedAt: application.appliedAt || null,
    salaryMin: application.salaryMin,
    salaryMax: application.salaryMax,
    note: application.note,
    nextAction: application.nextAction,
    nextActionAt: application.nextActionAt || null,
  }
}

export function toInterviewPayload(interview: Interview): {
  roundNumber: number
  interviewedAt: string | null
  result: InterviewResult
  questions: string
  reflection: string
} {
  return {
    roundNumber: interview.roundNumber,
    interviewedAt: interview.interviewedAt || null,
    result: interview.result,
    questions: interview.questions,
    reflection: interview.reflection,
  }
}
