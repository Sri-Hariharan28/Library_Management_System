<script setup>
import { onMounted, ref } from 'vue'
import PageHeader from '@/components/common/PageHeader.vue'
import DataTableCard from '@/components/common/DataTableCard.vue'
import StatusBadge from '@/components/common/StatusBadge.vue'
import PaginationBar from '@/components/common/PaginationBar.vue'
import { loanApi } from '@/services/api'
import { extractErrorMessage } from '@/services/apiClient'

const loading = ref(true)
const error = ref('')
const result = ref({ content: [], page: 0, size: 10, totalElements: 0, totalPages: 0 })

const headers = [
  { title: 'Book Title', key: 'bookTitle' },
  { title: 'Accession No.', key: 'accessionNumber' },
  { title: 'Issue Date', key: 'issueDate' },
  { title: 'Due Date', key: 'dueDate' },
  { title: 'Return Date', key: 'returnDate' },
  { title: 'Status', key: 'status' },
]

async function load(page = 0) {
  loading.value = true
  error.value = ''
  try {
    result.value = await loanApi.myHistory({ page, size: 10 })
  } catch (err) {
    error.value = extractErrorMessage(err)
  } finally {
    loading.value = false
  }
}

onMounted(() => load(0))
</script>

<template>
  <section class="libra-main-container">
    <PageHeader title="Reading History" subtitle="Complete history of your borrowed and returned books." />
    <DataTableCard
      title="Borrowing History"
      :headers="headers"
      :items="result.content"
      :loading="loading"
      :error="error"
      empty-title="No borrowing history yet"
      empty-description="Your past loans will appear here once you borrow and return books."
      @retry="load(result.page)"
    >
      <template #item.accessionNumber="{ value }"><span class="tabular-nums">{{ value }}</span></template>
      <template #item.returnDate="{ value }"><span class="tabular-nums">{{ value || '—' }}</span></template>
      <template #item.status="{ value }"><StatusBadge :status="value" /></template>
    </DataTableCard>
    <PaginationBar
      :page="result.page"
      :total-pages="result.totalPages"
      :total-elements="result.totalElements"
      :size="result.size"
      @update:page="load"
    />
  </section>
</template>
