export type Status = 'SAVED' | 'APPLIED' | 'WRITTEN_TEST' | 'INTERVIEWING' | 'OFFER' | 'REJECTED'

export type ViewKey = 'today' | 'board' | 'applications' | 'interviews' | 'analytics'

export type FilterKey = Status | 'ALL'

export type Application = {
  id: number
  company: string
  position: string
  city: string
  status: Status
  appliedAt: string
  source: string
  note: string
  salaryMin: number | null
  salaryMax: number | null
  nextAction: string
  nextActionAt: string
  updatedAt: string
}

export type InterviewResult = 'PENDING' | 'PASSED' | 'FAILED'

export type Interview = {
  id: number
  applicationId: number
  roundNumber: number
  interviewedAt: string
  result: InterviewResult
  questions: string
  reflection: string
}

export type InterviewOverview = Interview & {
  company: string
  position: string
  applicationStatus: Status
}

export type ApplicationPayload = {
  company: string
  position: string
  city: string
  source: string
  status: Status
  appliedAt: string | null
  salaryMin: number | null
  salaryMax: number | null
  note: string
  nextAction: string
  nextActionAt: string | null
}

export type InterviewPayload = {
  roundNumber: number
  interviewedAt: string | null
  result: InterviewResult
  questions: string
  reflection: string
}

export type DashboardSummary = {
  total: number
  byStatus: Record<string, number>
  offerConversionRate: number
}

export type UserProfile = {
  id?: number
  username: string
  email: string
}
