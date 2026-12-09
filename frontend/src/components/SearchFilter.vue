<script setup lang="ts">
import { STATUS_COLUMNS } from '../domain'
import type { FilterKey } from '../types'

withDefaults(defineProps<{ placeholder?: string }>(), {
  placeholder: '搜索公司、岗位或城市',
})

const keyword = defineModel<string>('keyword', { required: true })
const filter = defineModel<FilterKey>('filter', { required: true })
</script>

<template>
  <section class="toolbar" aria-label="搜索与筛选">
    <label class="search">
      <span aria-hidden="true">⌕</span>
      <input v-model="keyword" type="search" :placeholder="placeholder" aria-label="搜索投递记录" />
    </label>
    <div class="filters" role="group" aria-label="按招聘阶段筛选">
      <button
        type="button"
        :class="{ selected: filter === 'ALL' }"
        :aria-pressed="filter === 'ALL'"
        @click="filter = 'ALL'"
      >
        全部
      </button>
      <button
        v-for="column in STATUS_COLUMNS"
        :key="column.key"
        type="button"
        :class="{ selected: filter === column.key }"
        :aria-pressed="filter === column.key"
        @click="filter = column.key"
      >
        {{ column.label }}
      </button>
    </div>
  </section>
</template>
