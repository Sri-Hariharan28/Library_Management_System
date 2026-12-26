<script setup>
import { onMounted, ref } from 'vue'
import PageHeader from '@/components/common/PageHeader.vue'
import DataTableCard from '@/components/common/DataTableCard.vue'
import StatusBadge from '@/components/common/StatusBadge.vue'
import { loanApi } from '@/services/api'
import { extractErrorMessage } from '@/services/apiClient'

const loading = ref(true)
const error = ref('')
const items = ref([])

const headers = [
  { title: 'Member', key: 'memberName' },
  { title: 'College ID', key: 'memberCollegeId' },
  { title: 'Book Title', key: 'bookTitle' },
  { title: 'Accession No.', key: 'accessionNumber' },
  { title: 'Due Date', key: 'dueDate' },
  { title: 'Days Overdue', key: 'overdueDays' },
  { title: 'Est. Fine (₹)', key: 'estimatedFine' },
  { title: 'Status', key: 'status' },
]

async function load() {
  loading.value = true
  error.value = ''
  try {
    const res = await loanApi.overdue({ size: 50 })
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
    <PageHeader title="Overdue Returns" subtitle="Active loans past their due date accruing ₹2 per overdue day.">
      <template #actions>
        <v-btn color="primary" variant="flat" to="/librarian/circulation" prepend-icon="mdi-swap-horizontal">Go to Return Desk</v-btn>
      </template>
    </PageHeader>
    <DataTableCard title="Overdue Loans" :headers="headers" :items="items" :loading="loading" :error="error" empty-title="No overdue books" empty-description="All active loans are currently within their due dates." @retry="load">
      <template #item.accessionNumber="{ value }"><span class="tabular-nums font-weight-semibold">{{ value }}</span></template>
      <template #item.overdueDays="{ value }"><span class="text-error font-weight-bold tabular-nums">{{ value }}</span></template>
      <template #item.estimatedFine="{ value }"><span class="tabular-nums font-weight-semibold">₹{{ Number(value).toFixed(2) }}</span></template>
      <template #item.status><StatusBadge status="overdue" size="x-small" /></template>
    </DataTableCard>
  </section>
</template>
