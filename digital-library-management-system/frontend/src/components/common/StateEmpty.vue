<script setup>
defineProps({
  icon: {
    type: String,
    default: 'mdi-inbox-outline',
  },
  title: {
    type: String,
    default: 'Nothing here yet',
  },
  description: {
    type: String,
    default: 'Records will appear here once connected to the library backend.',
  },
})
</script>

<template>
  <div class="d-flex flex-column align-center justify-center text-center pa-8 pa-sm-10">
    <v-avatar color="surface-variant" size="56" rounded="lg" class="mb-4" aria-hidden="true">
      <v-icon :icon="icon" size="28" class="libra-muted" />
    </v-avatar>
    <h3 class="text-subtitle-1 font-weight-semibold">
      {{ title }}
    </h3>
    <p class="text-body-2 libra-muted mt-1 mb-0" style="max-width: 420px;">
      {{ description }}
    </p>
    <div v-if="$slots.action" class="mt-4">
      <slot name="action" />
    </div>
  </div>
</template>
