<script setup>
import { onMounted, ref } from 'vue'
import PageHeader from '@/components/common/PageHeader.vue'
import DataTableCard from '@/components/common/DataTableCard.vue'
import StatusBadge from '@/components/common/StatusBadge.vue'
import { overrideApi } from '@/services/api'
import { extractErrorMessage } from '@/services/apiClient'

const loading = ref(true)
const error = ref('')
const items = ref([])

const headers = [
  { title: 'Member', key: 'memberName' },
  { title: 'College ID', key: 'memberCollegeId' },
  { title: 'Restriction', key: 'restrictionType' },
  { title: 'Reason', key: 'reason' },
  { title: 'Status', key: 'status' },
  { title: 'Admin Remarks', key: 'adminRemarks' },
]

async function load() {
  loading.value = true
  error.value = ''
  try {
    const res = await overrideApi.listForLibrarian({ size: 50 })
    items.value = res.content || []
  } catch (err) {
    error.value = extractErrorMessage(err)
  } finally {
    loading.value = false
  }
}

onMounted(load)
</script>

<template>
  <section class="libra-main-container">
    <PageHeader title="Override Requests" subtitle="Read-only status of restriction override requests. Only Admin can approve or reject." />
    <DataTableCard title="Submitted Requests" :headers="headers" :items="items" :loading="loading" :error="error" @retry="load">
      <template #item.status="{ value }"><StatusBadge :status="value" size="x-small" /></template>
      <template #item.adminRemarks="{ value }">{{ value || '—' }}</template>
    </DataTableCard>
  </section>
</template>
