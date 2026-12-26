<script setup>
import { ref, watch } from 'vue'

const props = defineProps({
  modelValue: {
    type: String,
    default: '',
  },
  placeholder: {
    type: String,
    default: 'Search...',
  },
  debounceMs: {
    type: Number,
    default: 250,
  },
  showReset: {
    type: Boolean,
    default: false,
  },
})

const emit = defineEmits(['update:modelValue', 'reset'])

const localValue = ref(props.modelValue)
let timer = null

watch(
  () => props.modelValue,
  (val) => {
    if (val !== localValue.value) localValue.value = val
  },
)

function onInput(val) {
  localValue.value = val ?? ''
  window.clearTimeout(timer)
  timer = window.setTimeout(() => {
    emit('update:modelValue', localValue.value)
  }, props.debounceMs)
}

function onReset() {
  window.clearTimeout(timer)
  localValue.value = ''
  emit('update:modelValue', '')
  emit('reset')
}
</script>

<template>
  <div class="d-flex flex-column flex-md-row align-stretch align-md-center ga-3">
    <v-text-field
      :model-value="localValue"
      :placeholder="placeholder"
      prepend-inner-icon="mdi-magnify"
      clearable
      density="comfortable"
      class="flex-grow-1"
      :aria-label="placeholder"
      @update:model-value="onInput"
      @click:clear="onReset"
    />

    <div v-if="$slots.filters" class="d-flex flex-wrap align-center ga-2">
      <slot name="filters" />
    </div>

    <v-btn
      v-if="showReset"
      variant="text"
      color="primary"
      prepend-icon="mdi-filter-remove-outline"
      @click="onReset"
    >
      Reset
    </v-btn>
  </div>
</template>
