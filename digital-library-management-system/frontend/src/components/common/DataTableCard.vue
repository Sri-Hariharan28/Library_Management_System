<script setup>
import { useDisplay } from 'vuetify'
import StateEmpty from './StateEmpty.vue'
import StateError from './StateError.vue'
import StateLoading from './StateLoading.vue'

defineProps({
  title: {
    type: String,
    default: '',
  },
  headers: {
    type: Array,
    default: () => [],
  },
  items: {
    type: Array,
    default: () => [],
  },
  loading: {
    type: Boolean,
    default: false,
  },
  error: {
    type: String,
    default: '',
  },
  emptyTitle: {
    type: String,
    default: 'No records available',
  },
  emptyDescription: {
    type: String,
    default: 'Data will appear here once backend integration is connected.',
  },
  itemKey: {
    type: String,
    default: 'id',
  },
})

const emit = defineEmits(['retry'])
const { xs } = useDisplay()
</script>

<template>
  <v-card class="libra-card overflow-hidden">
    <div
      v-if="title || $slots.toolbar"
      class="d-flex flex-column flex-sm-row align-start align-sm-center justify-space-between ga-3 px-5 py-4"
      style="border-bottom: 1px solid rgb(var(--v-theme-outline));"
    >
      <h2 v-if="title" class="text-subtitle-1 font-weight-semibold mb-0">
        {{ title }}
      </h2>
      <div v-if="$slots.toolbar" class="d-flex flex-wrap align-center ga-2">
        <slot name="toolbar" />
      </div>
    </div>

    <div v-if="loading" class="pa-4">
      <StateLoading type="table" />
    </div>

    <div v-else-if="error" class="pa-4">
      <StateError :message="error" @retry="emit('retry')" />
    </div>

    <div v-else-if="!items.length">
      <StateEmpty :title="emptyTitle" :description="emptyDescription">
        <template v-if="$slots['empty-action']" #action>
          <slot name="empty-action" />
        </template>
      </StateEmpty>
    </div>

    <template v-else-if="xs && $slots['mobile-item']">
      <div class="d-flex flex-column divide-y">
        <div
          v-for="item in items"
          :key="item[itemKey]"
          class="pa-4"
          style="border-bottom: 1px solid rgb(var(--v-theme-outline));"
        >
          <slot name="mobile-item" :item="item" />
        </div>
      </div>
    </template>

    <v-data-table
      v-else
      :headers="headers"
      :items="items"
      :item-value="itemKey"
      class="bg-transparent"
      density="comfortable"
    >
      <template v-for="(_, slotName) in $slots" #[slotName]="slotProps">
        <slot v-if="slotName.startsWith('item.')" :name="slotName" v-bind="slotProps" />
      </template>
    </v-data-table>
  </v-card>
</template>
