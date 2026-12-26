<script setup>
import { computed } from 'vue'

const props = defineProps({
  page: { type: Number, required: true },
  totalPages: { type: Number, required: true },
  totalElements: { type: Number, required: true },
  size: { type: Number, default: 10 },
})

const emit = defineEmits(['update:page'])

const start = computed(() => (props.totalElements === 0 ? 0 : props.page * props.size + 1))
const end = computed(() => Math.min((props.page + 1) * props.size, props.totalElements))
</script>

<template>
  <div v-if="totalElements > 0" class="d-flex flex-column flex-sm-row align-center justify-space-between ga-3 pt-4">
    <div class="text-body-2 libra-muted tabular-nums">
      Showing <strong>{{ start }}–{{ end }}</strong> of <strong>{{ totalElements }}</strong> items
    </div>
    <v-pagination
      :model-value="page + 1"
      :length="Math.max(totalPages, 1)"
      :total-visible="5"
      density="comfortable"
      color="primary"
      rounded="md"
      @update:model-value="(val) => emit('update:page', val - 1)"
    />
  </div>
</template>
