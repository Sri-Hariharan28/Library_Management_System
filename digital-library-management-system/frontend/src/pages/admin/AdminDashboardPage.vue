<script setup>
import { onMounted, ref } from 'vue'
import PageHeader from '@/components/common/PageHeader.vue'
import StatCard from '@/components/common/StatCard.vue'
import StateLoading from '@/components/common/StateLoading.vue'
import StateError from '@/components/common/StateError.vue'
import StateEmpty from '@/components/common/StateEmpty.vue'
import { reportApi } from '@/services/api'
import { extractErrorMessage } from '@/services/apiClient'

const loading = ref(true)
const error = ref('')
const data = ref(null)

const fmt = (iso) => (iso ? new Date(iso).toLocaleString('en-IN', { dateStyle: 'short', timeStyle: 'short' }) : '—')

async function load() {
  loading.value = true
  error.value = ''
  try {
    data.value = await reportApi.adminDashboard()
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
    <PageHeader title="Admin Dashboard" subtitle="System-wide overview, account governance, policy control, and override approvals.">
      <template #actions>
        <v-btn color="primary" variant="flat" to="/admin/overrides" prepend-icon="mdi-shield-check-outline">Override Approvals</v-btn>
        <v-btn color="primary" variant="outlined" to="/admin/librarians" prepend-icon="mdi-account-plus-outline">Create Librarian</v-btn>
      </template>
    </PageHeader>

    <StateLoading v-if="loading" type="cards" />
    <StateError v-else-if="error" :message="error" @retry="load" />

    <template v-else-if="data">
      <div class="libra-kpi-grid-4 mb-4">
        <StatCard label="Total Members" :value="data.totalMembers" icon="mdi-account-group-outline" color="primary" :helper="`${data.activeMembers} active · ${data.pendingActivations} pending`" />
        <StatCard label="Active Librarians" :value="data.activeLibrarians" icon="mdi-account-tie-outline" color="secondary" :helper="`${data.deactivatedAccounts} deactivated accounts`" />
        <StatCard label="Catalogue Scale" :value="data.totalTitles" icon="mdi-bookshelf" color="info" :helper="`${data.totalCopies} physical copies`" />
        <StatCard label="Pending Overrides" :value="data.pendingOverrides" icon="mdi-shield-alert-outline" color="warning" helper="Requires Admin decision" />
      </div>

      <div class="libra-kpi-grid-4 mb-6">
        <StatCard label="Active Loans" :value="data.activeLoans" icon="mdi-book-open-page-variant-outline" color="info" :helper="`${data.overdueLoans} overdue`" />
        <StatCard label="Outstanding Fines" :value="`₹${Number(data.outstandingFines || 0).toFixed(2)}`" icon="mdi-currency-inr" color="error" helper="Across all members" />
        <StatCard label="Verified Collections" :value="`₹${Number(data.verifiedCollections || 0).toFixed(2)}`" icon="mdi-check-decagram-outline" color="success" helper="Verified successful only" />
        <StatCard label="Pending Activations" :value="data.pendingActivations" icon="mdi-account-clock-outline" color="warning" helper="Awaiting librarian" />
      </div>

      <v-card class="libra-card">
        <div class="px-5 py-4" style="border-bottom: 1px solid rgb(var(--v-theme-outline));">
          <h2 class="text-subtitle-1 font-weight-semibold mb-0">System Audit Activity</h2>
        </div>
        <StateEmpty v-if="!data.recentActivity.length" icon="mdi-history" title="No activity recorded" description="Audit entries will populate as users perform actions." />
        <v-list v-else density="compact" class="py-1">
          <v-list-item v-for="(ev, idx) in data.recentActivity" :key="idx" class="px-5">
            <v-list-item-title class="text-body-2 font-weight-medium">{{ ev.action.replaceAll('_', ' ') }} · <span class="libra-muted">{{ ev.actorName }}</span></v-list-item-title>
            <v-list-item-subtitle>{{ ev.details }}</v-list-item-subtitle>
            <template #append><span class="text-caption libra-muted tabular-nums">{{ fmt(ev.createdAt) }}</span></template>
          </v-list-item>
        </v-list>
      </v-card>
    </template>
  </section>
</template>
