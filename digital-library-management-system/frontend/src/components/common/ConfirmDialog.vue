<script setup>
defineProps({
  modelValue: {
    type: Boolean,
    default: false,
  },
  title: {
    type: String,
    required: true,
  },
  message: {
    type: String,
    default: '',
  },
  confirmText: {
    type: String,
    default: 'Confirm',
  },
  cancelText: {
    type: String,
    default: 'Cancel',
  },
  confirmColor: {
    type: String,
    default: 'primary',
  },
  icon: {
    type: String,
    default: 'mdi-help-circle-outline',
  },
  loading: {
    type: Boolean,
    default: false,
  },
})

const emit = defineEmits(['update:modelValue', 'confirm', 'cancel'])

function close() {
  emit('update:modelValue', false)
  emit('cancel')
}
</script>

<template>
  <v-dialog
    :model-value="modelValue"
    max-width="460"
    :persistent="loading"
    @update:model-value="(val) => { if (!val) close() }"
  >
    <v-card class="libra-card pa-6">
      <div class="d-flex align-start ga-3">
        <v-avatar :color="confirmColor" variant="tonal" size="40" rounded="lg" aria-hidden="true">
          <v-icon :icon="icon" size="22" />
        </v-avatar>
        <div class="flex-grow-1">
          <h2 class="text-h6 font-weight-semibold">
            {{ title }}
          </h2>
          <p v-if="message" class="text-body-2 libra-muted mt-2 mb-0">
            {{ message }}
          </p>
          <div v-if="$slots.default" class="mt-3">
            <slot />
          </div>
        </div>
      </div>

      <div class="d-flex justify-end ga-2 mt-6">
        <v-btn variant="text" :disabled="loading" @click="close">
          {{ cancelText }}
        </v-btn>
        <v-btn
          :color="confirmColor"
          variant="flat"
          :loading="loading"
          @click="emit('confirm')"
        >
          {{ confirmText }}
        </v-btn>
      </div>
    </v-card>
  </v-dialog>
</template>
