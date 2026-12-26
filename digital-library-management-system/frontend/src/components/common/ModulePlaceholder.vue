<script setup>
import { computed } from 'vue'
import { useRoute } from 'vue-router'
import PageHeader from './PageHeader.vue'
import StateEmpty from './StateEmpty.vue'

const route = useRoute()

const pageTitle = computed(() => route.meta.title || 'Module Placeholder')
const pageSubtitle = computed(() => route.meta.subtitle || 'Scheduled for a subsequent implementation phase.')
const dashboardPath = computed(() => route.meta.dashboardPath || '/')
const icon = computed(() => route.meta.icon || 'mdi-layers-outline')
</script>

<template>
  <section class="libra-main-container">
    <PageHeader
      :title="pageTitle"
      :subtitle="pageSubtitle"
      :breadcrumbs="[
        { title: 'Dashboard', to: dashboardPath },
        { title: pageTitle, disabled: true },
      ]"
    />

    <v-card class="libra-card">
      <StateEmpty
        :icon="icon"
        :title="`${pageTitle} — Layout Pending`"
        description="This route is wired into the LIBRA navigation architecture. Its domain screens and backend integrations will be implemented in upcoming phases."
      >
        <template #action>
          <v-btn color="primary" variant="tonal" :to="dashboardPath" prepend-icon="mdi-arrow-left">
            Return to Dashboard
          </v-btn>
        </template>
      </StateEmpty>
    </v-card>
  </section>
</template>
