import assert from 'node:assert/strict'
import { test } from 'node:test'
import {
  addDaysIso,
  applicationsToCsv,
  conversionRate,
  countByStatus,
  daysFromToday,
  filterApplications,
  followUpCounts,
  followUpLabel,
  followUpTasks,
  followUpTone,
  nextStatus,
  pageNumbers,
  paginate,
  salaryLabel,
  staleApplications,
  staleDays,
  todayIso,
  upcomingInterviews,
} from '../src/domain.ts'
import type { Application, InterviewOverview } from '../src/types.ts'

function application(overrides: Partial<Application> = {}): Application {
  return {
    id: 1,
    company: '示例公司',
    position: '前端开发',
    city: '广州',
    status: 'APPLIED',
    appliedAt: '2026-01-02',
    source: '招聘平台',
    note: '',
    salaryMin: null,
    salaryMax: null,
    nextAction: '',
    nextActionAt: '',
    updatedAt: '2026-11-18T09:00:00',
    ...overrides,
  }
}

test('nextStatus follows the hiring flow and stops at terminal stages', () => {
  assert.equal(nextStatus('SAVED'), 'APPLIED')
  assert.equal(nextStatus('APPLIED'), 'WRITTEN_TEST')
  assert.equal(nextStatus('WRITTEN_TEST'), 'INTERVIEWING')
  assert.equal(nextStatus('INTERVIEWING'), 'OFFER')
  assert.equal(nextStatus('OFFER'), null)
  assert.equal(nextStatus('REJECTED'), null)
})

test('filterApplications matches company, position, city and source', () => {
  const applications = [
    application({ id: 1, company: 'Acme', status: 'APPLIED' }),
    application({ id: 2, position: '数据工程师', city: '深圳', status: 'OFFER' }),
    application({ id: 3, source: '校园招聘', status: 'REJECTED' }),
  ]

  assert.deepEqual(filterApplications(applications, 'acme', 'ALL').map((item) => item.id), [1])
  assert.deepEqual(filterApplications(applications, '深圳', 'ALL').map((item) => item.id), [2])
  assert.deepEqual(filterApplications(applications, '校园', 'ALL').map((item) => item.id), [3])
  assert.deepEqual(filterApplications(applications, '', 'OFFER').map((item) => item.id), [2])
  assert.deepEqual(filterApplications(applications, 'ACME', 'OFFER'), [])
})

test('paginate clamps the page and reports a stable slice', () => {
  const items = Array.from({ length: 25 }, (_, index) => index)

  const second = paginate(items, 2, 10)
  assert.deepEqual(second.items, [10, 11, 12, 13, 14, 15, 16, 17, 18, 19])
  assert.equal(second.page, 2)
  assert.equal(second.pageCount, 3)
  assert.equal(second.from, 11)
  assert.equal(second.to, 20)

  const clamped = paginate(items, 99, 10)
  assert.equal(clamped.page, 3)
  assert.deepEqual(clamped.items, [20, 21, 22, 23, 24])

  const empty = paginate([], 1, 10)
  assert.equal(empty.pageCount, 1)
  assert.equal(empty.from, 0)
  assert.equal(empty.to, 0)
})

test('pageNumbers keeps a five-page window around the current page', () => {
  assert.deepEqual(pageNumbers(1, 3), [1, 2, 3])
  assert.deepEqual(pageNumbers(1, 10), [1, 2, 3, 4, 5])
  assert.deepEqual(pageNumbers(6, 10), [4, 5, 6, 7, 8])
  assert.deepEqual(pageNumbers(10, 10), [6, 7, 8, 9, 10])
})

test('countByStatus includes zero for untouched stages', () => {
  const counts = countByStatus([application(), application({ status: 'OFFER' })])
  assert.equal(counts.APPLIED, 1)
  assert.equal(counts.OFFER, 1)
  assert.equal(counts.SAVED, 0)
  assert.equal(counts.REJECTED, 0)
})

test('conversionRate avoids division by zero', () => {
  assert.equal(conversionRate(1, 4), 25)
  assert.equal(conversionRate(2, 3), 67)
  assert.equal(conversionRate(0, 0), 0)
})

test('todayIso uses the local calendar date', () => {
  assert.equal(todayIso(new Date(2026, 10, 18, 23, 30)), '2026-11-18')
  assert.equal(todayIso(new Date(2026, 0, 1, 0, 5)), '2026-01-01')
})

test('salaryLabel renders open-ended ranges', () => {
  assert.equal(salaryLabel(6000, 9000), '6000–9000')
  assert.equal(salaryLabel(6000, null), '6000 起')
  assert.equal(salaryLabel(null, 9000), '最高 9000')
  assert.equal(salaryLabel(null, null), '')
})

test('follow-up helpers classify and order reminders', () => {
  const today = '2026-11-18'
  const overdue = application({ id: 1, nextActionAt: '2026-11-16', nextAction: '联系 HR' })
  const todayTask = application({ id: 2, nextActionAt: '2026-11-18' })
  const weekTask = application({ id: 3, nextActionAt: '2026-11-22' })
  const later = application({ id: 4, nextActionAt: '2026-12-10' })
  const none = application({ id: 5 })

  assert.equal(followUpTone(overdue, today), 'overdue')
  assert.equal(followUpTone(todayTask, today), 'today')
  assert.equal(followUpTone(weekTask, today), 'soon')
  assert.equal(followUpTone(later, today), 'later')
  assert.equal(followUpTone(none, today), null)

  assert.equal(followUpLabel(overdue, today), '逾期 2 天')
  assert.equal(followUpLabel(todayTask, today), '今天')
  assert.equal(followUpLabel(weekTask, today), '4 天后')

  assert.deepEqual(followUpTasks([later, weekTask, overdue, todayTask, none]).map((item) => item.id), [1, 2, 3, 4])
  assert.deepEqual(followUpCounts([overdue, todayTask, weekTask, later, none], today), {
    overdue: 1,
    today: 1,
    week: 1,
  })
})

test('date helpers add days without crossing time zones', () => {
  assert.equal(addDaysIso('2026-11-18', 3), '2026-11-21')
  assert.equal(addDaysIso('2026-12-31', 1), '2027-01-01')
  assert.equal(daysFromToday('2026-11-21', '2026-11-18'), 3)
})

test('applicationsToCsv includes follow-up columns and escapes quotes', () => {
  const csv = applicationsToCsv([
    application({ company: 'A, "B"', nextAction: '联系, HR', nextActionAt: '2026-11-20' }),
  ])

  assert.ok(csv.startsWith('\uFEFF'))
  assert.ok(csv.includes('"A, ""B"""'))
  assert.ok(csv.includes('"联系, HR"'))
  assert.ok(csv.includes('下一步行动'))
  assert.ok(csv.includes('2026-11-20'))
})

test('staleApplications finds active records that have not changed recently', () => {
  const today = '2026-11-18'
  const stale = application({ id: 1, status: 'APPLIED', updatedAt: '2026-11-01T09:00:00' })
  const fresh = application({ id: 2, status: 'INTERVIEWING', updatedAt: '2026-11-17T09:00:00' })
  const terminal = application({ id: 3, status: 'OFFER', updatedAt: '2026-10-01T09:00:00' })

  assert.equal(staleDays(stale, today), 17)
  assert.equal(staleDays(fresh, today), 1)
  assert.equal(staleDays(terminal, today), 0)
  assert.deepEqual(staleApplications([fresh, terminal, stale], today).map((item) => item.id), [1])
})

test('upcomingInterviews drops past rounds and sorts the rest', () => {
  const now = new Date('2026-11-18T12:00:00')
  const interview = (overrides: Partial<InterviewOverview>): InterviewOverview => ({
    id: 1,
    applicationId: 1,
    company: '示例公司',
    position: '前端开发',
    applicationStatus: 'INTERVIEWING',
    roundNumber: 1,
    interviewedAt: '',
    result: 'PENDING',
    questions: '',
    reflection: '',
    ...overrides,
  })

  const result = upcomingInterviews([
    interview({ id: 1, interviewedAt: '2026-11-16T10:00:00' }),
    interview({ id: 2, interviewedAt: '2026-11-20T10:00:00' }),
    interview({ id: 3, interviewedAt: '2026-11-19T09:00:00' }),
  ], now)

  assert.deepEqual(result.map((item) => item.id), [3, 2])
})
