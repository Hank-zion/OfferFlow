<script setup lang="ts">
import { ref } from 'vue'
import * as api from '../api'
import { addDaysIso, STATUS_COLUMNS, todayIso } from '../domain'
import type { Application, ApplicationPayload, Status } from '../types'
import BaseModal from './BaseModal.vue'

const props = defineProps<{
  application: Application | null
  defaultStatus: Status
  busy: boolean
  error: string
  canUseAi: boolean
}>()

const emit = defineEmits<{
  save: [payload: ApplicationPayload]
  close: []
}>()

type FormState = {
  company: string
  position: string
  city: string
  status: Status
  appliedAt: string
  source: string
  // v-model on <input type="number"> yields a number at runtime; empty input stays a string.
  salaryMin: string | number
  salaryMax: string | number
  note: string
  nextAction: string
  nextActionAt: string
}

function emptyForm(status: Status): FormState {
  return {
    company: '',
    position: '',
    city: '广州',
    status,
    appliedAt: todayIso(),
    source: 'BOSS直聘',
    salaryMin: '',
    salaryMax: '',
    note: '',
    nextAction: '',
    nextActionAt: '',
  }
}

function fromApplication(application: Application): FormState {
  return {
    company: application.company,
    position: application.position,
    city: application.city,
    status: application.status,
    appliedAt: application.appliedAt,
    source: application.source,
    salaryMin: application.salaryMin === null ? '' : String(application.salaryMin),
    salaryMax: application.salaryMax === null ? '' : String(application.salaryMax),
    note: application.note,
    nextAction: application.nextAction,
    nextActionAt: application.nextActionAt,
  }
}

const form = ref<FormState>(
  props.application ? fromApplication(props.application) : emptyForm(props.defaultStatus),
)
const localError = ref('')
const aiBusy = ref(false)
const aiError = ref('')
const aiReason = ref('')

async function suggestNextAction() {
  if (!props.application || !props.canUseAi || aiBusy.value) return
  aiBusy.value = true
  aiError.value = ''
  try {
    const suggestion = await api.aiFollowUpSuggestion(props.application.id)
    form.value.nextAction = suggestion.action.trim().slice(0, 200)
    form.value.nextActionAt = addDaysIso(todayIso(), suggestion.dueInDays)
    aiReason.value = suggestion.reason
  } catch (error) {
    aiError.value = error instanceof api.ApiError && error.status === 401
      ? '登录状态已失效，请重新登录后再试。'
      : error instanceof api.ApiError && error.status === 429
        ? 'AI 使用太频繁，请稍后再试。'
        : 'AI 建议暂时不可用，请检查后端连接。'
  } finally {
    aiBusy.value = false
  }
}

function parseSalary(value: string | number): number | null | undefined {
  const trimmed = String(value).trim()
  if (!trimmed) return null
  const number = Number(trimmed)
  if (!Number.isFinite(number) || number < 0) return undefined
  return Math.round(number)
}

function submit() {
  const company = form.value.company.trim()
  const position = form.value.position.trim()
  if (!company || !position) {
    localError.value = '请填写公司名称和岗位名称。'
    return
  }

  const salaryMin = parseSalary(form.value.salaryMin)
  const salaryMax = parseSalary(form.value.salaryMax)
  if (salaryMin === undefined || salaryMax === undefined) {
    localError.value = '薪资必须是非负数字，也可以留空。'
    return
  }
  if (salaryMin !== null && salaryMax !== null && salaryMin > salaryMax) {
    localError.value = '薪资下限不能大于上限。'
    return
  }

  localError.value = ''
  emit('save', {
    company,
    position,
    city: form.value.city.trim(),
    source: form.value.source.trim(),
    status: form.value.status,
    appliedAt: form.value.appliedAt || null,
    salaryMin,
    salaryMax,
    note: form.value.note.trim(),
    nextAction: form.value.nextAction.trim(),
    nextActionAt: form.value.nextActionAt || null,
  })
}
</script>

<template>
  <BaseModal labelled-by="application-form-title" @close="emit('close')">
    <form @submit.prevent="submit">
      <header>
        <div>
          <p class="eyebrow">{{ application ? '更新记录' : '创建记录' }}</p>
          <h2 id="application-form-title">{{ application ? '编辑投递' : '新增一条投递' }}</h2>
        </div>
        <button type="button" class="close" aria-label="关闭" @click="emit('close')">×</button>
      </header>

      <p v-if="localError || error" class="form-error" role="alert">{{ localError || error }}</p>

      <div class="form-row">
        <label>公司名称<input v-model="form.company" required maxlength="120" placeholder="例如：美的集团" /></label>
        <label>岗位名称<input v-model="form.position" required maxlength="120" placeholder="例如：前端开发实习生" /></label>
      </div>
      <div class="form-row">
        <label>城市<input v-model="form.city" maxlength="60" /></label>
        <label>
          当前阶段
          <select v-model="form.status">
            <option v-for="column in STATUS_COLUMNS" :key="column.key" :value="column.key">
              {{ column.label }}
            </option>
          </select>
        </label>
      </div>
      <div class="form-row">
        <label>投递日期<input v-model="form.appliedAt" type="date" /></label>
        <label>投递来源<input v-model="form.source" maxlength="80" /></label>
      </div>
      <div class="form-row">
        <label>薪资下限<input v-model="form.salaryMin" type="number" min="0" step="1" placeholder="可选" /></label>
        <label>薪资上限<input v-model="form.salaryMax" type="number" min="0" step="1" placeholder="可选" /></label>
      </div>
      <div class="follow-up-fields">
        <div v-if="application && canUseAi" class="ai-inline">
          <button type="button" class="ai-inline-button" :disabled="aiBusy" @click="suggestNextAction">
            <span class="ai-badge">AI</span>
            {{ aiBusy ? '生成中…' : '建议下一步' }}
          </button>
          <span v-if="aiReason" class="ai-inline-reason">{{ aiReason }}</span>
        </div>
        <p v-if="aiError" class="form-error" role="alert">{{ aiError }}</p>
        <div class="form-row">
          <label>
            下一步行动
            <input v-model="form.nextAction" maxlength="200" placeholder="例如：周三前跟进 HR 回复" />
          </label>
          <label>提醒日期<input v-model="form.nextActionAt" type="date" /></label>
        </div>
        <div class="quick-dates">
          <span>快捷设置</span>
          <button type="button" @click="form.nextActionAt = todayIso()">今天</button>
          <button type="button" @click="form.nextActionAt = addDaysIso(todayIso(), 3)">3 天后</button>
          <button type="button" @click="form.nextActionAt = addDaysIso(todayIso(), 7)">一周后</button>
          <button v-if="form.nextActionAt" type="button" class="clear-date" @click="form.nextActionAt = ''">
            清除
          </button>
        </div>
      </div>
      <label>
        备注
        <textarea v-model="form.note" maxlength="2000" placeholder="补充公司信息、面试重点等"></textarea>
      </label>
      <footer>
        <button type="button" class="secondary" @click="emit('close')">取消</button>
        <button class="primary" type="submit" :disabled="busy">{{ busy ? '保存中…' : '保存记录' }}</button>
      </footer>
    </form>
  </BaseModal>
</template>
