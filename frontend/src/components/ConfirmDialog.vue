<script setup lang="ts">
import BaseModal from './BaseModal.vue'

withDefaults(
  defineProps<{
    title: string
    message: string
    confirmLabel?: string
    busy?: boolean
  }>(),
  { confirmLabel: '确认删除', busy: false },
)

const emit = defineEmits<{
  confirm: []
  cancel: []
}>()
</script>

<template>
  <BaseModal labelled-by="confirm-dialog-title" @close="emit('cancel')">
    <section role="alertdialog" aria-modal="true" aria-labelledby="confirm-dialog-title">
      <header>
        <div>
          <p class="eyebrow">请确认操作</p>
          <h2 id="confirm-dialog-title">{{ title }}</h2>
        </div>
        <button type="button" class="close" :disabled="busy" aria-label="取消" @click="emit('cancel')">×</button>
      </header>
      <p class="confirm-message">{{ message }}</p>
      <footer>
        <button type="button" class="secondary" :disabled="busy" @click="emit('cancel')">取消</button>
        <button type="button" class="danger-button danger-solid" :disabled="busy" @click="emit('confirm')">
          {{ busy ? '处理中…' : confirmLabel }}
        </button>
      </footer>
    </section>
  </BaseModal>
</template>
