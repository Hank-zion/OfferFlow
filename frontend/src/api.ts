import type {
  ApplicationPayload,
  DashboardSummary,
  InterviewPayload,
  Status,
  UserProfile,
} from './types'

// Same-origin by default: the packaged app is served by Spring Boot on the same port, and the
// Vite dev server proxies /api to the backend. Set VITE_API_BASE to point at another origin.
const API_BASE = (import.meta.env.VITE_API_BASE ?? '/api').replace(/\/+$/, '')
const SESSION_KEY = 'offerflow.session'
const LEGACY_CREDENTIALS_KEY = 'offerflow.credentials'
const PAGE_SIZE = 100
const MAX_PAGES = 200

export type ApiApplication = {
  id: number
  company: string
  position: string
  city?: string | null
  status: Status
  appliedAt?: string | null
  source?: string | null
  note?: string | null
  salaryMin?: number | null
  salaryMax?: number | null
  nextAction?: string | null
  nextActionAt?: string | null
  updatedAt?: string | null
}

export type ApiInterview = {
  id: number
  applicationId: number
  roundNumber: number
  interviewedAt?: string | null
  result: 'PENDING' | 'PASSED' | 'FAILED'
  questions?: string | null
  reflection?: string | null
}

export type ApiInterviewOverview = ApiInterview & {
  company: string
  position: string
  applicationStatus: Status
}

export type ApiPage<T> = {
  content: T[]
  number: number
  size: number
  totalElements: number
  totalPages: number
  first: boolean
  last: boolean
}

export type AiQuestion = { question: string; intent: string }

export type AiInterviewQuestions = {
  company: string
  position: string
  mode: 'ai' | 'local'
  summary: string
  questions: AiQuestion[]
  tips: string[]
}

export type AiReviewSummary = {
  company: string
  position: string
  mode: 'ai' | 'local'
  summary: string
  strengths: string[]
  gaps: string[]
  nextActions: string[]
}

export type AiFollowUpSuggestion = {
  mode: 'ai' | 'local'
  action: string
  dueInDays: number
  reason: string
}

export type Session = { username: string; authorization: string }

export class ApiError extends Error {
  readonly status: number

  constructor(message: string, status: number) {
    super(message)
    this.name = 'ApiError'
    this.status = status
  }
}

/** UTF-8 safe Basic header (btoa alone fails for non-Latin1 usernames). */
export function basicAuthorization(username: string, password: string): string {
  const bytes = new TextEncoder().encode(`${username}:${password}`)
  let binary = ''
  bytes.forEach((byte) => {
    binary += String.fromCharCode(byte)
  })
  return `Basic ${btoa(binary)}`
}

function buildSession(username: string, password: string): Session {
  return { username, authorization: basicAuthorization(username, password) }
}

function writeSession(session: Session): void {
  sessionStorage.setItem(SESSION_KEY, JSON.stringify(session))
}

export function savedSession(): Session | null {
  const raw = sessionStorage.getItem(SESSION_KEY)
  if (raw) {
    try {
      const parsed = JSON.parse(raw) as Partial<Session>
      if (typeof parsed.username === 'string' && typeof parsed.authorization === 'string') {
        return { username: parsed.username, authorization: parsed.authorization }
      }
    } catch {
      // Invalid data is discarded below.
    }
    sessionStorage.removeItem(SESSION_KEY)
  }
  return migrateLegacyCredentials()
}

/** Older builds stored the plain password; migrate it once and drop the old key. */
function migrateLegacyCredentials(): Session | null {
  const raw = sessionStorage.getItem(LEGACY_CREDENTIALS_KEY)
  if (!raw) return null
  try {
    const parsed = JSON.parse(raw) as { username?: unknown; password?: unknown }
    if (typeof parsed.username === 'string' && typeof parsed.password === 'string') {
      const session = buildSession(parsed.username, parsed.password)
      writeSession(session)
      sessionStorage.removeItem(LEGACY_CREDENTIALS_KEY)
      return session
    }
  } catch {
    // Invalid data is discarded below.
  }
  sessionStorage.removeItem(LEGACY_CREDENTIALS_KEY)
  return null
}

export function saveSession(username: string, password: string): Session {
  const session = buildSession(username, password)
  writeSession(session)
  return session
}

export function clearSession(): void {
  sessionStorage.removeItem(SESSION_KEY)
  sessionStorage.removeItem(LEGACY_CREDENTIALS_KEY)
}

function headers(session: Session | null): Record<string, string> {
  const result: Record<string, string> = { 'Content-Type': 'application/json' }
  if (session) result.Authorization = session.authorization
  return result
}

async function errorMessage(response: Response): Promise<string> {
  const fallback = `请求失败（${response.status}）`
  const text = await response.text().catch(() => '')
  if (!text) return fallback
  try {
    const body = JSON.parse(text) as { message?: unknown; details?: Record<string, unknown> }
    if (typeof body.message !== 'string' || !body.message) return fallback
    if (body.details && typeof body.details === 'object') {
      const detail = Object.values(body.details).find((value) => typeof value === 'string')
      if (typeof detail === 'string') return `${body.message}: ${detail}`
    }
    return body.message
  } catch {
    return text.length > 200 ? `${text.slice(0, 200)}…` : text
  }
}

async function request<T>(
  path: string,
  options: RequestInit = {},
  session: Session | null = savedSession(),
): Promise<T> {
  let response: Response
  try {
    response = await fetch(`${API_BASE}${path}`, {
      ...options,
      headers: { ...headers(session), ...(options.headers ?? {}) },
    })
  } catch {
    throw new ApiError('无法连接后端服务', 0)
  }
  if (!response.ok) {
    throw new ApiError(await errorMessage(response), response.status)
  }
  if (response.status === 204) {
    return undefined as T
  }
  return (await response.json()) as T
}

export async function me(): Promise<UserProfile> {
  return request<UserProfile>('/auth/me')
}

export async function register(payload: {
  username: string
  email: string
  password: string
}): Promise<{ id: number; username: string }> {
  return request<{ id: number; username: string }>(
    '/auth/register',
    { method: 'POST', body: JSON.stringify(payload) },
    null,
  )
}

export type ApplicationQuery = {
  page?: number
  size?: number
  keyword?: string
  status?: Status
}

export async function listApplicationsPage(query: ApplicationQuery = {}): Promise<ApiPage<ApiApplication>> {
  const params = new URLSearchParams()
  params.set('page', String(query.page ?? 0))
  params.set('size', String(query.size ?? PAGE_SIZE))
  if (query.keyword?.trim()) params.set('keyword', query.keyword.trim())
  if (query.status) params.set('status', query.status)
  return request<ApiPage<ApiApplication>>(`/applications?${params.toString()}`)
}

/**
 * Loads every page with the maximum page size the backend allows. The board and analytics views
 * need the complete picture, and the request count stays low because 100 records per page are
 * fetched.
 */
export async function listAllApplications(): Promise<ApiApplication[]> {
  const first = await listApplicationsPage({ page: 0, size: PAGE_SIZE })
  if (first.last || first.totalPages <= 1) return first.content

  const pageCount = Math.min(first.totalPages, MAX_PAGES)
  if (first.totalPages > pageCount) {
    console.warn(`[offerflow] 仅加载前 ${pageCount} 页记录，共 ${first.totalPages} 页`)
  }
  const remaining = await Promise.all(
    Array.from({ length: pageCount - 1 }, (_, index) =>
      listApplicationsPage({ page: index + 1, size: PAGE_SIZE }),
    ),
  )
  return [first, ...remaining].flatMap((page) => page.content)
}

export async function createApplication(payload: ApplicationPayload): Promise<ApiApplication> {
  return request<ApiApplication>('/applications', { method: 'POST', body: JSON.stringify(payload) })
}

export async function updateApplication(id: number, payload: ApplicationPayload): Promise<ApiApplication> {
  return request<ApiApplication>(`/applications/${id}`, { method: 'PUT', body: JSON.stringify(payload) })
}

export async function deleteApplication(id: number): Promise<void> {
  return request<void>(`/applications/${id}`, { method: 'DELETE' })
}

export async function dashboard(): Promise<DashboardSummary> {
  return request<DashboardSummary>('/dashboard')
}

/** Downloads the current user's follow-ups and interviews as an iCalendar file. */
export async function downloadCalendar(): Promise<Blob> {
  const session = savedSession()
  let response: Response
  try {
    response = await fetch(`${API_BASE}/calendar`, { headers: headers(session) })
  } catch {
    throw new ApiError('无法连接后端服务', 0)
  }
  if (!response.ok) {
    throw new ApiError(await errorMessage(response), response.status)
  }
  return response.blob()
}

export async function listInterviews(applicationId: number): Promise<ApiInterview[]> {
  return request<ApiInterview[]>(`/applications/${applicationId}/interviews`)
}

/** All interview rounds for the current user, with company/position for the workbench. */
export async function listAllInterviews(): Promise<ApiInterviewOverview[]> {
  return request<ApiInterviewOverview[]>('/interviews')
}

export async function aiInterviewQuestions(applicationId: number): Promise<AiInterviewQuestions> {
  return request<AiInterviewQuestions>(`/ai/applications/${applicationId}/interview-questions`, {
    method: 'POST',
  })
}

export async function aiReviewSummary(applicationId: number): Promise<AiReviewSummary> {
  return request<AiReviewSummary>(`/ai/applications/${applicationId}/review-summary`, {
    method: 'POST',
  })
}

export async function aiFollowUpSuggestion(applicationId: number): Promise<AiFollowUpSuggestion> {
  return request<AiFollowUpSuggestion>(`/ai/applications/${applicationId}/follow-up`, {
    method: 'POST',
  })
}

export async function createInterview(
  applicationId: number,
  payload: InterviewPayload,
): Promise<ApiInterview> {
  return request<ApiInterview>(`/applications/${applicationId}/interviews`, {
    method: 'POST',
    body: JSON.stringify(payload),
  })
}

export async function updateInterview(
  applicationId: number,
  interviewId: number,
  payload: InterviewPayload,
): Promise<ApiInterview> {
  return request<ApiInterview>(`/applications/${applicationId}/interviews/${interviewId}`, {
    method: 'PUT',
    body: JSON.stringify(payload),
  })
}

export async function deleteInterview(applicationId: number, interviewId: number): Promise<void> {
  return request<void>(`/applications/${applicationId}/interviews/${interviewId}`, { method: 'DELETE' })
}
