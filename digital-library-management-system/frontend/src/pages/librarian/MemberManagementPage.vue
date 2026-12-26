<script setup>
import { onMounted, ref, watch } from 'vue'
import PageHeader from '@/components/common/PageHeader.vue'
import SearchFilterBar from '@/components/common/SearchFilterBar.vue'
import DataTableCard from '@/components/common/DataTableCard.vue'
import PaginationBar from '@/components/common/PaginationBar.vue'
import StatusBadge from '@/components/common/StatusBadge.vue'
import { accountApi, loanApi } from '@/services/api'
import { extractErrorMessage } from '@/services/apiClient'

const loading = ref(true)
const error = ref('')
const q = ref('')
const status = ref(null)
const page = ref(0)
const result = ref({ content: [], page: 0, size: 10, totalElements: 0, totalPages: 0 })
const dialog = ref(false)
const eligibility = ref(null)

const headers = [
  { title: 'College ID', key: 'collegeId' },
  { title: 'Full Name', key: 'fullName' },
  { title: 'Email', key: 'email' },
  { title: 'Department', key: 'department' },
  { title: 'Type', key: 'memberType' },
  { title: 'Status', key: 'accountStatus' },
  { title: 'Action', key: 'actions', sortable: false },
]

async function load() {
  loading.value = true
  error.value = ''
  try {
    result.value = await accountApi.listMembers({ q: q.value || undefined, status: status.value || undefined, page: page.value, size: 10 })
  } catch (err) {
    error.value = extractErrorMessage(err)
  } finally {
    loading.value = false
  }
}

async function inspect(member) {
  if (!member.collegeId) return
  try {
    eligibility.value = await loanApi.checkEligibility(member.collegeId)
    dialog.value = true
  } catch { /* ignore */ }
}

watch([q, status], () => { page.value = 0; load() })
watch(page, load)
onMounted(load)
</script>

<template>
  <section class="libra-main-container">
    <PageHeader title="Member Management" subtitle="Search members, inspect status, and check borrowing eligibility." />
    <v-card class="libra-card pa-4 mb-4">
      <SearchFilterBar v-model="q" placeholder="Search by College ID, name, email, or department...">
        <template #filters>
          <v-select v-model="status" :items="['ACTIVE', 'PENDING_ACTIVATION', 'DEACTIVATED', 'REJECTED']" label="Status" clearable density="compact" style="min-width: 190px;" />
        </template>
      </SearchFilterBar>
    </v-card>
    <DataTableCard title="Members Directory" :headers="headers" :items="result.content" :loading="loading" :error="error" @retry="load">
      <template #item.collegeId="{ value }"><span class="tabular-nums font-weight-semibold">{{ value }}</span></template>
      <template #item.accountStatus="{ value }"><StatusBadge :status="value" size="x-small" /></template>
      <template #item.actions="{ item }">
        <v-btn size="small" variant="tonal" color="primary" @click="inspect(item)">Eligibility</v-btn>
      </template>
    </DataTableCard>
    <PaginationBar :page="result.page" :total-pages="result.totalPages" :total-elements="result.totalElements" :size="result.size" @update:page="(p) => (page = p)" />

    <v-dialog v-model="dialog" max-width="460">
      <v-card v-if="eligibility" class="libra-card pa-6">
        <div class="d-flex justify-space-between align-start mb-4">
          <div>
            <h2 class="text-h6 font-weight-semibold">{{ eligibility.fullName }}</h2>
            <div class="text-caption libra-muted tabular-nums">{{ eligibility.collegeId }} · {{ eligibility.memberType }}</div>
          </div>
          <StatusBadge :status="eligibility.eligibleToBorrow ? 'eligible' : 'restricted'" />
        </div>
        <dl class="d-flex flex-column ga-2 text-body-2">
          <div class="d-flex justify-space-between"><dt class="libra-muted">Active Loans</dt><dd class="tabular-nums font-weight-semibold">{{ eligibility.activeLoans }} / {{ eligibility.maxLoans }}</dd></div>
          <div class="d-flex justify-space-between"><dt class="libra-muted">Loan Duration</dt><dd class="tabular-nums">{{ eligibility.loanDays }} days</dd></div>
          <div class="d-flex justify-space-between"><dt class="libra-muted">Unpaid Fines</dt><dd class="tabular-nums font-weight-semibold">₹{{ Number(eligibility.unpaidFines).toFixed(2) }}</dd></div>
        </dl>
        <v-alert v-if="eligibility.blockingReason" type="error" variant="tonal" density="compact" class="mt-4">{{ eligibility.blockingReason }}</v-alert>
        <div class="d-flex justify-end mt-5"><v-btn color="primary" variant="flat" @click="dialog = false">Close</v-btn></div>
      </v-card>
    </v-dialog>
  </section>
</template>
