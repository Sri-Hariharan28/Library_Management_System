<script setup>
import { onMounted, ref } from 'vue'
import PageHeader from '@/components/common/PageHeader.vue'
import StatCard from '@/components/common/StatCard.vue'
import DataTableCard from '@/components/common/DataTableCard.vue'
import { reportApi } from '@/services/api'
import { extractErrorMessage } from '@/services/apiClient'

const loading = ref(true)
const error = ref('')
const summary = ref(null)
const mostBorrowed = ref([])

async function load() {
  loading.value = true
  error.value = ''
  try {
    const [s, m] = await Promise.all([reportApi.adminDashboard(), reportApi.adminMostBorrowed({ limit: 15 })])
    summary.value = s
    mostBorrowed.value = m || []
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
    <PageHeader title="System Reports & Analytics" subtitle="Institution-wide accounts, circulation, fines, and most-borrowed titles." />
    <div v-if="summary" class="libra-kpi-grid-4 mb-5">
      <StatCard label="Total Members" :value="summary.totalMembers" icon="mdi-account-group-outline" color="primary" />
      <StatCard label="Active Loans" :value="summary.activeLoans" icon="mdi-book-open-page-variant-outline" color="info" :helper="`${summary.overdueLoans} overdue`" />
      <StatCard label="Outstanding Fines" :value="`₹${Number(summary.outstandingFines || 0).toFixed(2)}`" icon="mdi-currency-inr" color="error" />
      <StatCard label="Verified Collections" :value="`₹${Number(summary.verifiedCollections || 0).toFixed(2)}`" icon="mdi-check-decagram-outline" color="success" />
    </div>
    <DataTableCard
      title="Most-Borrowed Titles (Last 6 Months)"
      :headers="[{ title: 'Title', key: 'title' }, { title: 'ISBN-13', key: 'isbn13' }, { title: 'Borrows', key: 'borrowCount' }]"
      :items="mostBorrowed"
      :loading="loading"
      :error="error"
      empty-title="No circulation data yet"
      empty-description="Borrow statistics will populate from real transactions."
      @retry="load"
    />
  </section>
</template>
