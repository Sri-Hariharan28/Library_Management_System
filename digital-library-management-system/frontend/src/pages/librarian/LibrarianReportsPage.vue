<script setup>
import { onMounted, ref } from 'vue'
import PageHeader from '@/components/common/PageHeader.vue'
import DataTableCard from '@/components/common/DataTableCard.vue'
import StatusBadge from '@/components/common/StatusBadge.vue'
import { reportApi } from '@/services/api'
import { useNotificationStore } from '@/stores/notifications'
import { extractErrorMessage } from '@/services/apiClient'

const notify = useNotificationStore()
const fromDate = ref('')
const toDate = ref('')
const mostBorrowed = ref([])
const loading = ref(false)
const error = ref('')

const noDuesCollegeId = ref('')
const noDuesResult = ref(null)
const checking = ref(false)

async function loadMostBorrowed() {
  loading.value = true
  error.value = ''
  try {
    mostBorrowed.value = await reportApi.mostBorrowed({
      fromDate: fromDate.value || undefined,
      toDate: toDate.value || undefined,
      limit: 15,
    })
  } catch (err) {
    error.value = extractErrorMessage(err)
  } finally {
    loading.value = false
  }
}

async function checkNoDues() {
  if (!noDuesCollegeId.value.trim()) return
  checking.value = true
  try {
    noDuesResult.value = await reportApi.noDues(noDuesCollegeId.value.trim())
  } catch (err) {
    noDuesResult.value = null
    notify.error(extractErrorMessage(err))
  } finally {
    checking.value = false
  }
}

onMounted(loadMostBorrowed)
</script>

<template>
  <section class="libra-main-container">
    <PageHeader title="Reports & Analytics" subtitle="Most-borrowed titles and printable member no-dues clearance." />

    <v-card class="libra-card pa-5 mb-5">
      <h2 class="text-subtitle-1 font-weight-semibold mb-3">No-Dues Clearance Checker</h2>
      <div class="d-flex flex-column flex-sm-row ga-2 no-print" style="max-width: 520px;">
        <v-text-field v-model="noDuesCollegeId" placeholder="Enter Member College ID" prepend-inner-icon="mdi-card-account-details-outline" @keydown.enter="checkNoDues" />
        <v-btn color="primary" variant="flat" size="large" :loading="checking" @click="checkNoDues">Check Clearance</v-btn>
      </div>

      <v-card v-if="noDuesResult" variant="outlined" class="pa-5 mt-4" style="border-color: rgb(var(--v-theme-outline));">
        <div class="d-flex flex-wrap justify-space-between align-start ga-2 mb-3">
          <div>
            <h3 class="text-h6 font-weight-semibold">{{ noDuesResult.fullName }}</h3>
            <div class="text-caption libra-muted tabular-nums">{{ noDuesResult.collegeId }} · {{ noDuesResult.department }} · {{ noDuesResult.memberType }}</div>
          </div>
          <StatusBadge :status="noDuesResult.cleared ? 'approved' : 'restricted'" :label="noDuesResult.cleared ? 'NO DUES CLEARED' : 'PENDING OBLIGATIONS'" size="default" />
        </div>

        <div class="d-flex flex-wrap ga-5 text-body-2 mb-3">
          <div>Active Loans: <strong class="tabular-nums">{{ noDuesResult.activeLoans }}</strong></div>
          <div>Unpaid Fines: <strong class="tabular-nums">₹{{ Number(noDuesResult.unpaidFines).toFixed(2) }}</strong></div>
          <div>Active Reservations: <strong class="tabular-nums">{{ noDuesResult.activeReservations }}</strong></div>
        </div>

        <v-alert v-if="!noDuesResult.cleared" type="error" variant="tonal" density="compact" class="mb-3">
          <ul class="pl-4 mb-0">
            <li v-for="b in noDuesResult.blockers" :key="b">{{ b }}</li>
          </ul>
        </v-alert>

        <div class="no-print">
          <v-btn color="primary" variant="outlined" size="small" prepend-icon="mdi-printer" onclick="window.print()">Print No-Dues Report</v-btn>
        </div>
      </v-card>
    </v-card>

    <v-card class="libra-card pa-4 mb-4 no-print">
      <div class="d-flex flex-wrap ga-3 align-end">
        <v-text-field v-model="fromDate" type="date" label="From Date" density="compact" style="max-width: 190px;" />
        <v-text-field v-model="toDate" type="date" label="To Date" density="compact" style="max-width: 190px;" />
        <v-btn color="primary" variant="flat" @click="loadMostBorrowed">Apply Range</v-btn>
      </div>
    </v-card>

    <DataTableCard
      title="Most-Borrowed Titles"
      :headers="[{ title: 'Title', key: 'title' }, { title: 'ISBN-13', key: 'isbn13' }, { title: 'Total Borrows', key: 'borrowCount' }]"
      :items="mostBorrowed"
      :loading="loading"
      :error="error"
      empty-title="No circulation data in range"
      empty-description="Borrow statistics will populate from real loan transactions."
      @retry="loadMostBorrowed"
    >
      <template #item.borrowCount="{ value }"><span class="tabular-nums font-weight-bold text-primary">{{ value }}</span></template>
    </DataTableCard>
  </section>
</template>
