<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import * as api from './api'
import { createDemoApplications, createDemoInterviews } from './demo'
import {
  conversionRate,
  countByStatus,
  filterApplications,
  followUpCounts,
  followUpTasks,
  nextStatus,
  toApplicationPayload,
} from './domain'
import type {
  Application,
  ApplicationPayload,
  DashboardSummary,
  FilterKey,
  Interview,
  InterviewOverview,
  InterviewPayload,
  Status,
  UserProfile,
  ViewKey,
} from './types'
import ActionStrip from './components/ActionStrip.vue'
import AnalyticsView from './components/AnalyticsView.vue'
import ApplicationFormModal from './components/ApplicationFormModal.vue'
import ApplicationsView from './components/ApplicationsView.vue'
import AppSidebar from './components/AppSidebar.vue'
import AppTopbar from './components/AppTopbar.vue'
import AuthModal from './components/AuthModal.vue'
import BoardView from './components/BoardView.vue'
import ConfirmDialog from './components/ConfirmDialog.vue'
import FollowUpModal from './components/FollowUpModal.vue'
import InterviewModal from './components/InterviewModal.vue'
import InterviewsView from './components/InterviewsView.vue'
import MetricCards from './components/MetricCards.vue'
import SearchFilter from './components/SearchFilter.vue'
import TodayView from './components/TodayView.vue'

const VIEW_TITLES: Record<ViewKey, string> = {
  today: '今日工作台',
  board: '求职看板',
  applications: '投递记录',
  interviews: '面试复盘',
  analytics: '数据分析',
}

const VIEW_SUBTITLES: Record<ViewKey, string> = {
  today: '先处理到期跟进，再看接下来要做什么。',
  board: '把每一次投递，变成可追踪的进度。',
  applications: '集中查看和维护你的全部岗位投递。',
  interviews: '记录每一轮面试，持续沉淀和改进。',
  analytics: '用数据了解当前求职进度和重点。',
}

type ConnectionState = 'online' | 'offline' | 'demo' | 'expired'

const initialSession = api.savedSession()
const hasSavedSession = ref(Boolean(initialSession))
const currentUser = ref<UserProfile | null>(null)
const apiConnected = ref(false)
const demoMode = ref(!initialSession)

const applications = ref<Application[]>(demoMode.value ? createDemoApplications() : [])
const allInterviews = ref<InterviewOverview[]>(demoMode.value ? createDemoInterviews() : [])
const remoteSummary = ref<DashboardSummary | null>(null)
const dataBusy = ref(false)
const connectionError = ref('')
const actionError = ref('')

const activeView = ref<ViewKey>('today')
const keyword = ref('')
const activeFilter = ref<FilterKey>('ALL')

const showForm = ref(false)
const editingApplication = ref<Application | null>(null)
const formDefaultStatus = ref<Status>('SAVED')
const formBusy = ref(false)
const formError = ref('')

const pendingDeleteApplication = ref<Application | null>(null)
const deletingApplication = ref(false)
const statusUpdatingId = ref<number | null>(null)
const showFollowUps = ref(false)
const followUpRange = ref<'overdue' | 'today' | 'week' | 'due'>('overdue')
const followUpBusyId = ref<number | null>(null)

const selectedApplication = ref<Application | null>(null)
const interviews = ref<Interview[]>([])
const interviewsLoading = ref(false)
const interviewsBusy = ref(false)
const interviewsError = ref('')
const pendingInterview = ref<Interview | null>(null)
const deletingInterview = ref(false)

const showAuth = ref(false)
const authBusy = ref(false)
const authError = ref('')

const pageTitle = computed(() => VIEW_TITLES[activeView.value])
const pageSubtitle = computed(() => VIEW_SUBTITLES[activeView.value])
const username = computed(() => currentUser.value?.username ?? '')
const filterKey = computed(() => `${keyword.value}|${activeFilter.value}`)

const connectionState = computed<ConnectionState>(() => {
  if (apiConnected.value) return 'online'
  if (hasSavedSession.value) return 'offline'
  return demoMode.value ? 'demo' : 'expired'
})
const connectionText = computed(
  () => ({ online: '已连接', offline: '连接异常', demo: '演示模式', expired: '登录失效' })[connectionState.value],
)

const season = computed(() => {
  const now = new Date()
  const month = now.getMonth() + 1
  if (month >= 8 && month <= 11) return `${now.getFullYear()} 年秋招`
  if (month >= 2 && month <= 5) return `${now.getFullYear()} 年春招`
  return `${now.getFullYear()} 求职季`
})

const filteredApplications = computed(() =>
  filterApplications(applications.value, keyword.value, activeFilter.value),
)
const interviewApplications = computed(() =>
  applications.value.filter(
    (application) => application.status === 'INTERVIEWING' || application.status === 'OFFER',
  ),
)
const counts = computed(() => countByStatus(applications.value))
const pendingFollowUps = computed(() => followUpTasks(applications.value))
const followUpSummary = computed(() => followUpCounts(applications.value))
const totalApplied = computed(() =>
  remoteSummary.value
    ? remoteSummary.value.total - (remoteSummary.value.byStatus.SAVED ?? 0)
    : applications.value.filter((application) => application.status !== 'SAVED').length,
)
const interviewing = computed(
  () => remoteSummary.value?.byStatus.INTERVIEWING ?? counts.value.INTERVIEWING,
)
const offers = computed(() => remoteSummary.value?.byStatus.OFFER ?? counts.value.OFFER)
const conversion = computed(
  () => remoteSummary.value?.offerConversionRate ?? conversionRate(offers.value, totalApplied.value),
)
const interviewsCanEdit = computed(() => apiConnected.value)

function mapApplication(item: api.ApiApplication): Application {
  return {
    id: item.id,
    company: item.company,
    position: item.position,
    city: item.city ?? '',
    status: item.status,
    appliedAt: item.appliedAt ?? '',
    source: item.source ?? '',
    note: item.note ?? '',
    salaryMin: item.salaryMin ?? null,
    salaryMax: item.salaryMax ?? null,
    nextAction: item.nextAction ?? '',
    nextActionAt: item.nextActionAt ?? '',
    updatedAt: item.updatedAt ?? '',
  }
}

function mapInterview(item: api.ApiInterview): Interview {
  return {
    id: item.id,
    applicationId: item.applicationId,
    roundNumber: item.roundNumber,
    interviewedAt: item.interviewedAt ?? '',
    result: item.result,
    questions: item.questions ?? '',
    reflection: item.reflection ?? '',
  }
}

function mapInterviewOverview(item: api.ApiInterviewOverview): InterviewOverview {
  return {
    ...mapInterview(item),
    company: item.company,
    position: item.position,
    applicationStatus: item.applicationStatus,
  }
}

function applicationFromPayload(payload: ApplicationPayload): Omit<Application, 'id'> {
  return {
    company: payload.company,
    position: payload.position,
    city: payload.city,
    status: payload.status,
    appliedAt: payload.appliedAt ?? '',
    source: payload.source,
    note: payload.note,
    salaryMin: payload.salaryMin,
    salaryMax: payload.salaryMax,
    nextAction: payload.nextAction,
    nextActionAt: payload.nextActionAt ?? '',
    updatedAt: new Date().toISOString(),
  }
}

function requireRemoteConnection(): boolean {
  if (!demoMode.value && !apiConnected.value) {
    connectionError.value = '真实账号当前未连接后端，已禁止本地写入。请检查服务或重新登录后重试。'
    return false
  }
  return true
}

function clearUserData() {
  applications.value = []
  allInterviews.value = []
  remoteSummary.value = null
  selectedApplication.value = null
  interviews.value = []
  pendingInterview.value = null
  statusUpdatingId.value = null
  showFollowUps.value = false
  followUpRange.value = 'overdue'
  followUpBusyId.value = null
  showForm.value = false
  editingApplication.value = null
  keyword.value = ''
  activeFilter.value = 'ALL'
}

function expireSession() {
  api.clearSession()
  hasSavedSession.value = false
  currentUser.value = null
  apiConnected.value = false
  demoMode.value = false
  clearUserData()
  connectionError.value = '登录凭据已失效，请重新登录；当前未加载演示数据。'
}

function reportActionFailure(message: string, error: unknown) {
  actionError.value = message
  if (error instanceof api.ApiError && (error.status === 401 || error.status === 403)) {
    expireSession()
    return
  }
  if (error instanceof api.ApiError && error.status === 0) {
    apiConnected.value = false
    connectionError.value = '后端连接中断，操作未能确认保存。恢复服务后请重新登录并检查数据。'
  } else if (error instanceof TypeError) {
    apiConnected.value = false
    connectionError.value = '后端连接中断，操作未能确认保存。恢复服务后请重新登录并检查数据。'
  }
}

function openCreate(status: Status = 'SAVED') {
  editingApplication.value = null
  formDefaultStatus.value = status
  formError.value = ''
  showForm.value = true
}

function beginEdit(application: Application) {
  editingApplication.value = application
  formError.value = ''
  showForm.value = true
}

function closeForm() {
  if (formBusy.value) return
  showForm.value = false
  editingApplication.value = null
  formError.value = ''
}

async function submitApplication(payload: ApplicationPayload) {
  if (!requireRemoteConnection()) return
  if (formBusy.value) return

  const editing = editingApplication.value
  formBusy.value = true
  formError.value = ''
  try {
    if (apiConnected.value) {
      if (editing) await api.updateApplication(editing.id, payload)
      else await api.createApplication(payload)
      await loadRemoteData()
    } else if (demoMode.value) {
      if (editing) {
        const index = applications.value.findIndex((item) => item.id === editing.id)
        if (index >= 0) applications.value[index] = { id: editing.id, ...applicationFromPayload(payload) }
      } else {
        const nextId = applications.value.reduce((max, item) => Math.max(max, item.id), 0) + 1
        applications.value.unshift({ id: nextId, ...applicationFromPayload(payload) })
      }
    }
    showForm.value = false
    editingApplication.value = null
  } catch (error) {
    reportActionFailure('保存失败，服务器未确认保存，请检查连接或输入后重试。', error)
    formError.value = '保存失败，请检查后端连接或输入后重试。'
  } finally {
    formBusy.value = false
  }
}

async function changeStatus(application: Application, status: Status) {
  if (!requireRemoteConnection() || statusUpdatingId.value !== null) return
  const payload = toApplicationPayload({ ...application, status })
  statusUpdatingId.value = application.id
  try {
    if (apiConnected.value) {
      await api.updateApplication(application.id, payload)
      await loadRemoteData()
    } else {
      const index = applications.value.findIndex((item) => item.id === application.id)
      if (index >= 0) applications.value[index] = { ...application, status }
    }
  } catch (error) {
    reportActionFailure('更新阶段失败，服务器未确认保存，请检查连接或输入后重试。', error)
  } finally {
    statusUpdatingId.value = null
  }
}

async function advanceApplication(application: Application) {
  const next = nextStatus(application.status)
  if (!next) return
  await changeStatus(application, next)
}

async function rejectApplication(application: Application) {
  await changeStatus(application, 'REJECTED')
}

function openFollowUps(range: 'overdue' | 'today' | 'week' | 'due') {
  followUpRange.value = range
  showFollowUps.value = true
}

function closeFollowUps() {
  if (followUpBusyId.value !== null) return
  showFollowUps.value = false
}

async function completeFollowUp(application: Application) {
  if (!requireRemoteConnection() || followUpBusyId.value !== null) return

  followUpBusyId.value = application.id
  const payload = { ...toApplicationPayload(application), nextAction: '', nextActionAt: null }
  try {
    if (apiConnected.value) {
      await api.updateApplication(application.id, payload)
      await loadRemoteData()
    } else {
      const index = applications.value.findIndex((item) => item.id === application.id)
      if (index >= 0) {
        applications.value[index] = { ...application, nextAction: '', nextActionAt: '' }
      }
    }
  } catch (error) {
    reportActionFailure('更新跟进状态失败，服务器未确认保存。', error)
  } finally {
    followUpBusyId.value = null
  }
}

function editFollowUp(application: Application) {
  showFollowUps.value = false
  beginEdit(application)
}

function requestRemoveApplication(application: Application) {
  if (!requireRemoteConnection() || deletingApplication.value) return
  pendingDeleteApplication.value = application
}

async function confirmRemoveApplication() {
  const application = pendingDeleteApplication.value
  if (!application || deletingApplication.value || !requireRemoteConnection()) return

  deletingApplication.value = true
  actionError.value = ''
  try {
    if (apiConnected.value) {
      await api.deleteApplication(application.id)
      pendingDeleteApplication.value = null
      if (!(await loadRemoteData())) {
        actionError.value = '记录已删除，但列表和统计暂未同步；请恢复连接后重试同步。'
      }
    } else {
      applications.value = applications.value.filter((item) => item.id !== application.id)
      pendingDeleteApplication.value = null
    }
  } catch (error) {
    reportActionFailure('删除失败，服务器未确认结果，请检查连接后重试。', error)
  } finally {
    deletingApplication.value = false
  }
}

async function loadRemoteData(): Promise<boolean> {
  dataBusy.value = true
  connectionError.value = ''
  try {
    const [items, summary, interviewItems] = await Promise.all([
      api.listAllApplications(),
      api.dashboard(),
      api.listAllInterviews(),
    ])
    applications.value = items.map(mapApplication)
    allInterviews.value = interviewItems.map(mapInterviewOverview)
    remoteSummary.value = summary
    apiConnected.value = true
    actionError.value = ''
    return true
  } catch (error) {
    if (error instanceof api.ApiError && (error.status === 401 || error.status === 403)) {
      expireSession()
    } else {
      apiConnected.value = false
      connectionError.value = '暂时无法同步真实数据，当前已暂停写操作；恢复服务后请重试同步。'
    }
    return false
  } finally {
    dataBusy.value = false
  }
}

function openAuth() {
  authError.value = ''
  showAuth.value = true
}

function closeAuth() {
  if (authBusy.value) return
  showAuth.value = false
  authError.value = ''
}

function authErrorMessage(error: unknown, mode: 'login' | 'register'): string {
  if (error instanceof api.ApiError) {
    if (error.status === 409) return '用户名或邮箱已被注册，请更换后重试。'
    if (error.status === 400) return '请检查输入格式：用户名至少 3 位，密码至少 8 位，邮箱需有效。'
    if (error.status === 401) return '用户名或密码错误，请重新输入。'
    if (error.status === 0) return '无法连接后端服务，请确认后端已启动。'
    if (error.status >= 500) return '后端服务暂时不可用，请稍后重试。'
  }
  return mode === 'register'
    ? '注册失败，请检查用户名、邮箱或密码。'
    : '登录失败，请检查账号、密码或后端服务。'
}

async function submitAuth(payload: {
  mode: 'login' | 'register'
  username: string
  email: string
  password: string
}) {
  if (authBusy.value) return
  authError.value = ''
  authBusy.value = true
  try {
    if (payload.mode === 'register') {
      await api.register({
        username: payload.username,
        email: payload.email,
        password: payload.password,
      })
    }
    api.saveSession(payload.username, payload.password)
    hasSavedSession.value = true
    currentUser.value = await api.me()
    apiConnected.value = true
    demoMode.value = false
    clearUserData()
    showAuth.value = false
    await loadRemoteData()
  } catch (error) {
    api.clearSession()
    hasSavedSession.value = false
    currentUser.value = null
    apiConnected.value = false
    demoMode.value = true
    authError.value = authErrorMessage(error, payload.mode)
  } finally {
    authBusy.value = false
  }
}

function logout() {
  api.clearSession()
  hasSavedSession.value = false
  currentUser.value = null
  apiConnected.value = false
  demoMode.value = true
  clearUserData()
  applications.value = createDemoApplications()
  allInterviews.value = createDemoInterviews()
  connectionError.value = ''
  actionError.value = ''
}

async function reloadInterviews(applicationId: number) {
  interviewsLoading.value = true
  interviewsError.value = ''
  try {
    interviews.value = (await api.listInterviews(applicationId)).map(mapInterview)
  } catch (error) {
    reportActionFailure('面试复盘加载失败，后端连接或登录状态异常。', error)
    interviewsError.value = '复盘加载失败，请检查后端连接。'
  } finally {
    interviewsLoading.value = false
  }
}

async function refreshInterviewOverview() {
  if (!apiConnected.value) return
  try {
    allInterviews.value = (await api.listAllInterviews()).map(mapInterviewOverview)
  } catch {
    // The per-application list is already updated; the workbench can refresh on the next sync.
  }
}

async function openInterviews(application: Application) {
  selectedApplication.value = application
  interviews.value = []
  interviewsError.value = ''
  if (!apiConnected.value) {
    interviewsError.value = demoMode.value ? '' : '连接后端后可查看和保存面试复盘。'
    return
  }
  await reloadInterviews(application.id)
}

function closeInterviews() {
  if (interviewsBusy.value || deletingInterview.value) return
  selectedApplication.value = null
  interviews.value = []
  interviewsError.value = ''
  pendingInterview.value = null
}

async function saveInterview(payload: InterviewPayload, interviewId: number | null) {
  const application = selectedApplication.value
  if (!application || !apiConnected.value || interviewsBusy.value) {
    interviewsError.value = '当前未连接后端，复盘无法保存。'
    return
  }

  interviewsBusy.value = true
  interviewsError.value = ''
  try {
    if (interviewId !== null) {
      await api.updateInterview(application.id, interviewId, payload)
    } else {
      await api.createInterview(application.id, payload)
    }
    await reloadInterviews(application.id)
    await refreshInterviewOverview()
  } catch (error) {
    reportActionFailure('面试复盘保存失败，服务器未确认保存。', error)
    interviewsError.value =
      error instanceof api.ApiError && error.status === 400
        ? '保存失败：该轮次已存在或内容不符合要求。'
        : '保存失败，请稍后重试。'
  } finally {
    interviewsBusy.value = false
  }
}

function requestRemoveInterview(interview: Interview) {
  if (!interviewsCanEdit.value || interviewsBusy.value) return
  pendingInterview.value = interview
}

async function confirmRemoveInterview() {
  const interview = pendingInterview.value
  const application = selectedApplication.value
  if (!interview || !application || deletingInterview.value) return

  deletingInterview.value = true
  try {
    await api.deleteInterview(application.id, interview.id)
    pendingInterview.value = null
    await reloadInterviews(application.id)
    await refreshInterviewOverview()
  } catch (error) {
    reportActionFailure('面试复盘删除失败，服务器未确认结果。', error)
    interviewsError.value = '删除失败，请稍后重试。'
  } finally {
    deletingInterview.value = false
  }
}

async function restoreSession() {
  connectionError.value = ''
  demoMode.value = false
  try {
    currentUser.value = await api.me()
    await loadRemoteData()
  } catch (error) {
    apiConnected.value = false
    if (error instanceof api.ApiError && (error.status === 401 || error.status === 403)) {
      expireSession()
      return
    }
    connectionError.value = currentUser.value
      ? '后端暂时不可用，已保留当前页面的数据快照和登录状态；恢复服务后可重试同步。'
      : '后端暂时不可用，真实数据尚未加载；登录状态已保留，恢复服务后可重试。'
  }
}

onMounted(async () => {
  if (initialSession) await restoreSession()
})
</script>

<template>
  <main class="shell">
    <AppSidebar
      :active-view="activeView"
      :username="username || '求职中的你'"
      :connection-text="connectionState === 'online' ? '已连接真实数据' : connectionText"
      :connection-state="connectionState"
      @navigate="activeView = $event"
    />

    <section class="content">
      <div class="content-inner">
        <AppTopbar
        :title="pageTitle"
        :subtitle="pageSubtitle"
        :season="season"
        :connection-text="connectionText"
        :connection-state="connectionState"
        :username="username"
        :api-connected="apiConnected"
        :has-saved-session="hasSavedSession"
        @retry="restoreSession"
        @logout="logout"
        @login="openAuth"
        @create="openCreate()"
      />

      <p v-if="demoMode" class="demo-notice">当前展示的是示例记录；登录并连接后端后会显示你的真实数据。</p>
      <p v-if="connectionError" class="connection-error" role="status">{{ connectionError }}</p>
      <p v-if="actionError" class="connection-error" role="alert">{{ actionError }}</p>
      <div v-if="dataBusy" class="sync-indicator" role="status">正在同步你的求职数据…</div>

      <MetricCards
        :total-applied="totalApplied"
        :interviewing="interviewing"
        :offers="offers"
        :conversion="conversion"
        :connected="apiConnected"
        :demo-mode="demoMode"
      />

      <template v-if="activeView === 'board' || activeView === 'applications'">
        <ActionStrip
          v-if="activeView === 'board'"
          :overdue="followUpSummary.overdue"
          :today="followUpSummary.today"
          :week="followUpSummary.week"
          @open="openFollowUps"
        />
        <SearchFilter
          v-model:keyword="keyword"
          v-model:filter="activeFilter"
          :placeholder="
            activeView === 'applications' ? '搜索公司、岗位、城市或来源' : '搜索公司、岗位或城市'
          "
        />
      </template>

      <TodayView
        v-if="activeView === 'today'"
        :applications="applications"
        :follow-ups="pendingFollowUps"
        :interviews="allInterviews"
        :busy-id="followUpBusyId"
        @complete="completeFollowUp"
        @edit="beginEdit"
        @open-interviews="openInterviews"
        @open-follow-ups="openFollowUps"
        @create="openCreate()"
      />
      <BoardView
        v-else-if="activeView === 'board'"
        :applications="filteredApplications"
        :busy-id="statusUpdatingId"
        @edit="beginEdit"
        @advance="advanceApplication"
        @reject="rejectApplication"
        @remove="requestRemoveApplication"
        @reviews="openInterviews"
        @complete-follow-up="completeFollowUp"
        @add="openCreate"
      />
      <ApplicationsView
        v-else-if="activeView === 'applications'"
        :applications="filteredApplications"
        :filter-key="filterKey"
        @edit="beginEdit"
        @remove="requestRemoveApplication"
      />
      <InterviewsView
        v-else-if="activeView === 'interviews'"
        :applications="interviewApplications"
        @open="openInterviews"
      />
      <AnalyticsView v-else :applications="applications" :can-export-calendar="apiConnected" />

        <footer class="app-footer">
          <span>OfferFlow · 把每一次投递变成可追踪的进度</span>
          <span v-if="apiConnected">数据保存在本机</span>
          <span v-else-if="demoMode">演示模式 · 数据不会保存</span>
          <span v-else>等待连接后端</span>
        </footer>
      </div>
    </section>

    <ApplicationFormModal
      v-if="showForm"
      :application="editingApplication"
      :default-status="formDefaultStatus"
      :busy="formBusy"
      :error="formError"
      :can-use-ai="apiConnected"
      @save="submitApplication"
      @close="closeForm"
    />

    <AuthModal
      v-if="showAuth"
      :busy="authBusy"
      :error="authError"
      @submit="submitAuth"
      @reset="authError = ''"
      @close="closeAuth"
    />

    <FollowUpModal
      v-if="showFollowUps"
      :tasks="pendingFollowUps"
      :range="followUpRange"
      :busy-id="followUpBusyId"
      @complete="completeFollowUp"
      @edit="editFollowUp"
      @close="closeFollowUps"
    />

    <ConfirmDialog
      v-if="pendingDeleteApplication"
      title="删除求职记录？"
      :message="`确定删除 ${pendingDeleteApplication.company} 的「${pendingDeleteApplication.position}」记录吗？关联的面试复盘也会一并删除，此操作无法撤销。`"
      :busy="deletingApplication"
      @confirm="confirmRemoveApplication"
      @cancel="pendingDeleteApplication = null"
    />

    <InterviewModal
      v-if="selectedApplication"
      :application="selectedApplication"
      :interviews="interviews"
      :loading="interviewsLoading"
      :busy="interviewsBusy"
      :error="interviewsError"
      :can-edit="interviewsCanEdit"
      @save="saveInterview"
      @remove="requestRemoveInterview"
      @close="closeInterviews"
    />

    <ConfirmDialog
      v-if="pendingInterview"
      title="删除面试复盘？"
      :message="`确定删除第 ${pendingInterview.roundNumber} 轮面试复盘吗？此操作无法撤销。`"
      :busy="deletingInterview"
      @confirm="confirmRemoveInterview"
      @cancel="pendingInterview = null"
    />
  </main>
</template>
