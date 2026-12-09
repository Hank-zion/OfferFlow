import { addDaysIso, todayIso } from './domain'
import type { Application, InterviewOverview } from './types'

const today = todayIso()
const at = (days: number) => `${addDaysIso(today, days)}T10:00:00`

/** Sample data shown while no real account is connected. */
export const demoApplications: readonly Application[] = [
  {
    id: 1,
    company: '示例科技',
    position: '前端开发实习生',
    city: '广州',
    status: 'INTERVIEWING',
    appliedAt: '2026-10-14',
    source: '招聘平台',
    note: '示例：整理项目介绍与常见问题',
    salaryMin: 3000,
    salaryMax: 5000,
    nextAction: '准备二面项目介绍',
    nextActionAt: today,
    updatedAt: at(-2),
  },
  {
    id: 2,
    company: '示例制造',
    position: '信息化实施助理',
    city: '佛山',
    status: 'APPLIED',
    appliedAt: '2026-10-13',
    source: '校园招聘',
    note: '示例：复习数据库基础',
    salaryMin: 4000,
    salaryMax: 6000,
    nextAction: '投递后 3 天跟进 HR',
    nextActionAt: addDaysIso(today, 2),
    updatedAt: at(-20),
  },
  {
    id: 3,
    company: '示例网络',
    position: '初级前端开发',
    city: '广州',
    status: 'WRITTEN_TEST',
    appliedAt: '2026-10-12',
    source: '招聘平台',
    note: '示例：完成在线笔试',
    salaryMin: null,
    salaryMax: null,
    nextAction: '完成在线笔试并复盘',
    nextActionAt: addDaysIso(today, 4),
    updatedAt: at(-16),
  },
  {
    id: 4,
    company: '示例软件',
    position: '软件测试助理',
    city: '佛山',
    status: 'SAVED',
    appliedAt: '2026-10-16',
    source: '公司官网',
    note: '示例：完善简历后投递',
    salaryMin: null,
    salaryMax: null,
    nextAction: '完善简历并投递',
    nextActionAt: addDaysIso(today, 1),
    updatedAt: at(-3),
  },
  {
    id: 5,
    company: '示例信息',
    position: '产品运营助理',
    city: '广州',
    status: 'OFFER',
    appliedAt: '2026-10-08',
    source: '校园招聘',
    note: '示例：跟进 Offer 回复期限',
    salaryMin: 5000,
    salaryMax: 7000,
    nextAction: '确认 Offer 回复截止时间',
    nextActionAt: addDaysIso(today, -1),
    updatedAt: at(-1),
  },
  {
    id: 6,
    company: '示例咨询',
    position: '数据分析实习生',
    city: '深圳',
    status: 'REJECTED',
    appliedAt: '2026-10-06',
    source: '招聘平台',
    note: '示例：记录未通过原因，补充 SQL 练习',
    salaryMin: null,
    salaryMax: null,
    nextAction: '',
    nextActionAt: '',
    updatedAt: at(-30),
  },
]

export function createDemoApplications(): Application[] {
  return demoApplications.map((application) => ({ ...application }))
}

/** Upcoming and past interview rounds used by the demo workbench. */
export const demoInterviews: readonly InterviewOverview[] = [
  {
    id: 1,
    applicationId: 1,
    company: '示例科技',
    position: '前端开发实习生',
    applicationStatus: 'INTERVIEWING',
    roundNumber: 2,
    interviewedAt: `${addDaysIso(today, 2)}T10:30:00`,
    result: 'PENDING',
    questions: '',
    reflection: '',
  },
  {
    id: 2,
    applicationId: 1,
    company: '示例科技',
    position: '前端开发实习生',
    applicationStatus: 'INTERVIEWING',
    roundNumber: 1,
    interviewedAt: `${addDaysIso(today, -6)}T14:00:00`,
    result: 'PASSED',
    questions: '示例：介绍一个你主导的项目',
    reflection: '示例：讲清楚取舍和量化结果',
  },
]

export function createDemoInterviews(): InterviewOverview[] {
  return demoInterviews.map((interview) => ({ ...interview }))
}
