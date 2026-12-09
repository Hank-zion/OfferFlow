<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import {
  followUpAction,
  followUpLabel,
  followUpTone,
  formatDate,
  pageNumbers,
  paginate,
  statusLabel,
} from '../domain'
import type { Application } from '../types'

const props = defineProps<{
  applications: Application[]
  /** Changes whenever the search keyword or status filter changes. */
  filterKey: string
}>()

const emit = defineEmits<{
  edit: [application: Application]
  remove: [application: Application]
}>()

const page = ref(1)
const pageSize = ref(10)

const slice = computed(() => paginate(props.applications, page.value, pageSize.value))
const pages = computed(() => pageNumbers(slice.value.page, slice.value.pageCount))

watch(
  () => props.filterKey,
  () => {
    page.value = 1
  },
)

watch(pageSize, () => {
  page.value = 1
})

watch(
  () => slice.value.pageCount,
  (pageCount) => {
    if (page.value > pageCount) page.value = pageCount
  },
)
</script>

<template>
  <section class="page-panel" aria-label="投递记录">
    <div class="record-table" role="table" aria-label="全部投递记录">
      <div class="record-row record-head" role="row">
        <span role="columnheader">公司 / 岗位</span>
        <span role="columnheader">城市</span>
        <span role="columnheader">来源</span>
        <span role="columnheader">阶段</span>
        <span role="columnheader">投递日期</span>
        <span role="columnheader">下一步</span>
        <span role="columnheader">操作</span>
      </div>
      <div v-for="application in slice.items" :key="application.id" class="record-row" role="row">
        <div role="cell"><b>{{ application.company }}</b><small>{{ application.position }}</small></div>
        <span role="cell">{{ application.city || '—' }}</span>
        <span role="cell">{{ application.source || '—' }}</span>
        <span role="cell"><span class="tag">{{ statusLabel(application.status) }}</span></span>
        <span role="cell">{{ formatDate(application.appliedAt) }}</span>
        <span role="cell" class="follow-up-cell" :class="followUpTone(application)">
          <template v-if="application.nextActionAt">
            <b>{{ followUpLabel(application) }}</b>
            <small>{{ followUpAction(application) }}</small>
          </template>
          <span v-else>—</span>
        </span>
        <div class="row-actions" role="cell">
          <button type="button" class="text-button" @click="emit('edit', application)">编辑</button>
          <button
            type="button"
            class="danger-button"
            :aria-label="`删除 ${application.company} 的 ${application.position}`"
            @click="emit('remove', application)"
          >
            删除
          </button>
        </div>
      </div>
      <div v-if="!slice.total" class="review-empty">没有符合条件的投递记录。</div>
    </div>

    <footer class="table-footer">
      <span>
        共 {{ slice.total }} 条记录
        <template v-if="slice.total"> · 显示 {{ slice.from }}–{{ slice.to }}</template>
      </span>
      <div v-if="slice.total" class="pagination">
        <template v-if="slice.pageCount > 1">
          <button type="button" :disabled="slice.page <= 1" @click="page = slice.page - 1">上一页</button>
          <button
            v-for="number in pages"
            :key="number"
            type="button"
            :class="{ active: number === slice.page }"
            :aria-current="number === slice.page ? 'page' : undefined"
            @click="page = number"
          >
            {{ number }}
          </button>
          <button type="button" :disabled="slice.page >= slice.pageCount" @click="page = slice.page + 1">
            下一页
          </button>
        </template>
        <label class="page-size">
          每页
          <select v-model.number="pageSize" aria-label="每页显示条数">
            <option :value="10">10</option>
            <option :value="20">20</option>
            <option :value="50">50</option>
          </select>
          条
        </label>
      </div>
    </footer>
  </section>
</template>
