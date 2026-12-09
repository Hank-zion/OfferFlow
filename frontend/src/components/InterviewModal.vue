<script setup lang="ts">
import { ref, watch } from 'vue'
import * as api from '../api'
import { formatDateTime, INTERVIEW_RESULT_LABELS } from '../domain'
import type { Application, Interview, InterviewPayload, InterviewResult } from '../types'
import BaseModal from './BaseModal.vue'

const props = defineProps<{
  application: Application
  interviews: Interview[]
  loading: boolean
  busy: boolean
  error: string
  canEdit: boolean
}>()

const emit = defineEmits<{
  save: [payload: InterviewPayload, interviewId: number | null]
  remove: [interview: Interview]
  close: []
}>()

type FormState = {
  roundNumber: number
  interviewedAt: string
  result: InterviewResult
  questions: string
  reflection: string
}

const showForm = ref(false)
const editingId = ref<number | null>(null)
const localError = ref('')
const form = ref<FormState>({ roundNumber: 1, interviewedAt: '', result: 'PENDING', questions: '', reflection: '' })

const aiBusy = ref<'questions' | 'summary' | null>(null)
const aiError = ref('')
const aiQuestions = ref<api.AiInterviewQuestions | null>(null)
const aiSummary = ref<api.AiReviewSummary | null>(null)

function modeLabel(mode: 'ai' | 'local'): string {
  return mode === 'ai' ? '在线 AI' : '本地规则'
}

function aiErrorMessage(error: unknown): string {
  if (error instanceof api.ApiError && error.status === 401) return '登录状态已失效，请重新登录后使用 AI 助手。'
  if (error instanceof api.ApiError && error.status === 404) return '没有找到这条投递记录。'
  if (error instanceof api.ApiError && error.status === 429) return 'AI 使用太频繁，请稍后再试。'
  return 'AI 助手暂时不可用，请检查后端连接后重试。'
}

async function generateQuestions() {
  if (!props.canEdit || aiBusy.value) return
  aiBusy.value = 'questions'
  aiError.value = ''
  aiSummary.value = null
  try {
    aiQuestions.value = await api.aiInterviewQuestions(props.application.id)
  } catch (error) {
    aiError.value = aiErrorMessage(error)
  } finally {
    aiBusy.value = null
  }
}

async function generateSummary() {
  if (!props.canEdit || aiBusy.value || !props.interviews.length) return
  aiBusy.value = 'summary'
  aiError.value = ''
  aiQuestions.value = null
  try {
    aiSummary.value = await api.aiReviewSummary(props.application.id)
  } catch (error) {
    aiError.value = aiErrorMessage(error)
  } finally {
    aiBusy.value = null
  }
}

function useQuestions() {
  if (!aiQuestions.value) return
  if (!showForm.value) beginCreate()
  const generated = aiQuestions.value.questions.map((item, index) => `${index + 1}. ${item.question}`).join('\n')
  const merged = form.value.questions ? `${form.value.questions}\n${generated}` : generated
  form.value.questions = merged.slice(0, 10000)
}

function toInputValue(value: string): string {
  return value ? value.slice(0, 16) : ''
}

function beginCreate() {
  editingId.value = null
  const nextRound = props.interviews.reduce((max, interview) => Math.max(max, interview.roundNumber), 0) + 1
  form.value = {
    roundNumber: Math.min(nextRound, 20),
    interviewedAt: '',
    result: 'PENDING',
    questions: '',
    reflection: '',
  }
  localError.value = ''
  showForm.value = true
}

function beginEdit(interview: Interview) {
  editingId.value = interview.id
  form.value = {
    roundNumber: interview.roundNumber,
    interviewedAt: toInputValue(interview.interviewedAt),
    result: interview.result,
    questions: interview.questions,
    reflection: interview.reflection,
  }
  localError.value = ''
  showForm.value = true
}

function cancelForm() {
  showForm.value = false
  localError.value = ''
}

function submit() {
  const roundNumber = Math.trunc(form.value.roundNumber)
  if (!Number.isFinite(roundNumber) || roundNumber < 1 || roundNumber > 20) {
    localError.value = '面试轮次需要在 1 到 20 之间。'
    return
  }
  localError.value = ''
  emit(
    'save',
    {
      roundNumber,
      interviewedAt: form.value.interviewedAt || null,
      result: form.value.result,
      questions: form.value.questions.trim(),
      reflection: form.value.reflection.trim(),
    },
    editingId.value,
  )
}

// A successful save toggles busy and replaces the list; close the form only when no error is set.
watch(
  () => props.busy,
  (busy, wasBusy) => {
    if (wasBusy && !busy && !props.error) {
      showForm.value = false
    }
  },
)
</script>

<template>
  <BaseModal labelled-by="interview-modal-title" wide @close="emit('close')">
    <section>
      <header>
        <div>
          <p class="eyebrow">面试复盘 · {{ application.company }}</p>
          <h2 id="interview-modal-title">{{ application.position }}</h2>
        </div>
        <button type="button" class="close" aria-label="关闭" @click="emit('close')">×</button>
      </header>

      <p v-if="error" class="form-error" role="alert">{{ error }}</p>
      <p v-if="!canEdit" class="demo-notice review-notice">登录并连接后端后可保存真实复盘，当前仅能浏览示例内容。</p>

      <section v-if="canEdit" class="ai-toolbar" aria-label="AI 面试助手">
        <div class="ai-toolbar-copy">
          <span class="ai-badge">AI</span>
          <div>
            <b>面试助手</b>
            <small>根据岗位、备注和面试记录生成准备建议</small>
          </div>
        </div>
        <div class="ai-actions">
          <button type="button" class="secondary ai-button" :disabled="aiBusy !== null" @click="generateQuestions">
            {{ aiBusy === 'questions' ? '生成中…' : '生成面试问题' }}
          </button>
          <button
            type="button"
            class="secondary ai-button"
            :disabled="aiBusy !== null || !interviews.length"
            :title="interviews.length ? '总结已有面试记录' : '先添加一轮面试复盘'"
            @click="generateSummary"
          >
            {{ aiBusy === 'summary' ? '总结中…' : '总结复盘' }}
          </button>
        </div>
      </section>
      <p v-if="aiError" class="form-error" role="alert">{{ aiError }}</p>

      <section v-if="aiQuestions" class="ai-result">
        <header>
          <div><span class="ai-badge">AI</span><b>面试准备</b></div>
          <button type="button" class="close" aria-label="关闭 AI 结果" @click="aiQuestions = null">×</button>
        </header>
        <p class="ai-summary">{{ aiQuestions.summary }}</p>
        <ol class="ai-questions">
          <li v-for="(question, index) in aiQuestions.questions" :key="index">
            <b>{{ question.question }}</b>
            <small>{{ question.intent }}</small>
          </li>
        </ol>
        <div class="ai-tips">
          <span v-for="tip in aiQuestions.tips" :key="tip">{{ tip }}</span>
        </div>
        <footer>
          <span class="ai-mode">{{ modeLabel(aiQuestions.mode) }}</span>
          <button type="button" class="text-button" @click="useQuestions">填入面试问题</button>
        </footer>
      </section>

      <section v-if="aiSummary" class="ai-result">
        <header>
          <div><span class="ai-badge">AI</span><b>复盘总结</b></div>
          <button type="button" class="close" aria-label="关闭 AI 结果" @click="aiSummary = null">×</button>
        </header>
        <p class="ai-summary">{{ aiSummary.summary }}</p>
        <div class="ai-columns">
          <div v-if="aiSummary.strengths.length">
            <b>做得好的</b>
            <ul><li v-for="item in aiSummary.strengths" :key="item">{{ item }}</li></ul>
          </div>
          <div v-if="aiSummary.gaps.length">
            <b>需要改进</b>
            <ul><li v-for="item in aiSummary.gaps" :key="item">{{ item }}</li></ul>
          </div>
          <div v-if="aiSummary.nextActions.length">
            <b>下一步</b>
            <ul><li v-for="item in aiSummary.nextActions" :key="item">{{ item }}</li></ul>
          </div>
        </div>
        <footer>
          <span class="ai-mode">{{ modeLabel(aiSummary.mode) }}</span>
        </footer>
      </section>

      <div v-if="loading && !showForm" class="review-loading">正在加载复盘…</div>

      <div v-else-if="!showForm" class="review-list">
        <div v-if="!interviews.length" class="review-empty">
          {{ canEdit ? '还没有复盘记录，记下每轮面试的问题和改进点。' : '暂无复盘记录。' }}
        </div>
        <article v-for="interview in interviews" :key="interview.id" class="review-item">
          <div>
            <b>第 {{ interview.roundNumber }} 轮</b>
            <span>{{ INTERVIEW_RESULT_LABELS[interview.result] }}</span>
          </div>
          <p><strong>面试时间</strong>{{ interview.interviewedAt ? formatDateTime(interview.interviewedAt) : '未填写' }}</p>
          <p><strong>面试问题</strong>{{ interview.questions || '暂无记录' }}</p>
          <p><strong>复盘与改进</strong>{{ interview.reflection || '暂无记录' }}</p>
          <footer>
            <button type="button" class="text-button" :disabled="busy" @click="beginEdit(interview)">编辑</button>
            <button type="button" class="danger-button" :disabled="busy" @click="emit('remove', interview)">删除</button>
          </footer>
        </article>
        <button v-if="canEdit" type="button" class="primary review-add" :disabled="busy" @click="beginCreate">
          ＋ 新增复盘
        </button>
      </div>

      <form v-else class="review-form" @submit.prevent="submit">
        <p v-if="localError" class="form-error" role="alert">{{ localError }}</p>
        <div class="form-row">
          <label>轮次<input v-model.number="form.roundNumber" type="number" min="1" max="20" required /></label>
          <label>
            结果
            <select v-model="form.result">
              <option value="PENDING">待定</option>
              <option value="PASSED">通过</option>
              <option value="FAILED">未通过</option>
            </select>
          </label>
        </div>
        <label>面试时间<input v-model="form.interviewedAt" type="datetime-local" /></label>
        <label>面试问题<textarea v-model="form.questions" maxlength="10000" placeholder="记录被问到的问题"></textarea></label>
        <label>
          复盘与改进
          <textarea v-model="form.reflection" maxlength="10000" placeholder="哪些地方做得好，下次如何改进"></textarea>
        </label>
        <footer>
          <button type="button" class="secondary" :disabled="busy" @click="cancelForm">取消</button>
          <button class="primary" type="submit" :disabled="busy">{{ busy ? '保存中…' : '保存复盘' }}</button>
        </footer>
      </form>
    </section>
  </BaseModal>
</template>
