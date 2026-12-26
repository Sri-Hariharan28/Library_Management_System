<script setup>
defineProps({
  title: {
    type: String,
    required: true,
  },
  subtitle: {
    type: String,
    default: '',
  },
  breadcrumbs: {
    type: Array,
    default: () => [],
  },
})
</script>

<template>
  <header class="mb-6">
    <v-breadcrumbs
      v-if="breadcrumbs.length"
      :items="breadcrumbs"
      density="compact"
      class="pa-0 mb-2 text-body-2 libra-muted"
    >
      <template #divider>
        <v-icon icon="mdi-chevron-right" size="16" aria-hidden="true" />
      </template>
    </v-breadcrumbs>

    <div class="d-flex flex-column flex-sm-row align-start align-sm-center justify-space-between ga-3">
      <div>
        <h1 class="text-h5 text-sm-h4 font-weight-semibold" style="letter-spacing: -0.02em;">
          {{ title }}
        </h1>
        <p v-if="subtitle" class="text-body-2 libra-muted mt-1 mb-0">
          {{ subtitle }}
        </p>
      </div>
      <div v-if="$slots.actions" class="d-flex flex-wrap align-center ga-2">
        <slot name="actions" />
      </div>
    </div>
  </header>
</template>
