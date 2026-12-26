<script setup>
import { onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import PageHeader from '@/components/common/PageHeader.vue'
import StatCard from '@/components/common/StatCard.vue'
import StatusBadge from '@/components/common/StatusBadge.vue'
import StateLoading from '@/components/common/StateLoading.vue'
import StateError from '@/components/common/StateError.vue'
import StateEmpty from '@/components/common/StateEmpty.vue'
import { reportApi, reservationApi } from '@/services/api'
import { extractErrorMessage } from '@/services/apiClient'

const router = useRouter()
const loading = ref(true)
const error = ref('')
const data = ref(null)
const queue = ref([])

const fmt = (iso) => (iso ? new Date(iso).toLocaleString('en-IN', { dateStyle: 'short', timeStyle: 'short' }) : '—')

async function load() {
  loading.value = true
  error.value = ''
  try {
    const [d, q] = await Promise.all([
      reportApi.librarianDashboard(),
      reservationApi.queue({ status: 'WAITING', size: 5 }),
    ])
    data.value = d
    queue.value = q.content || []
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
    <PageHeader
      title="Librarian Operations Dashboard"
      subtitle="Live circulation, inventory, reservations, and member activation monitor."
    >
      <template #actions>
        <v-btn color="primary" variant="flat" to="/librarian/circulation" prepend-icon="mdi-swap-horizontal">
          Issue / Return Desk
        </v-btn>
        <v-btn color="primary" variant="outlined" to="/librarian/books" prepend-icon="mdi-plus">
          Manage Books
        </v-btn>
      </template>
    </PageHeader>

    <StateLoading v-if="loading" type="cards" />
    <StateError v-else-if="error" :message="error" @retry="load" />

    <template v-else-if="data">
      <div class="libra-kpi-grid-5 mb-6">
        <StatCard label="Available Copies" :value="data.availableCopies" icon="mdi-check-circle-outline" color="success" :helper="`of ${data.totalCopies} total copies (${data.totalTitles} titles)`" />
        <StatCard label="Active Loans" :value="data.onLoanCopies" icon="mdi-book-arrow-right-outline" color="info" helper="Currently issued" />
        <StatCard label="Overdue Returns" :value="data.overdueLoans" icon="mdi-alert-circle-outline" color="error" :helper="`Unpaid fines: ₹${Number(data.outstandingFines || 0).toFixed(2)}`" />
        <StatCard label="Reservations" :value="data.pendingReservations" icon="mdi-bookmark-outline" color="warning" helper="FIFO waiting queue" />
        <StatCard label="Activations" :value="data.pendingActivations" icon="mdi-account-clock-outline" color="primary" helper="Awaiting approval" />
      </div>

      <v-row class="mb-4">
        <v-col cols="12" lg="7">
          <v-card class="libra-card pa-5 h-100">
            <div class="d-flex align-center justify-space-between mb-3">
              <h2 class="text-subtitle-1 font-weight-semibold mb-0">Operational Shortcuts</h2>
            </div>
            <v-row dense>
              <v-col cols="12" sm="6">
                <v-btn block size="large" color="primary" variant="flat" to="/librarian/circulation" prepend-icon="mdi-barcode-scan" class="justify-start">
                  Issue / Return Counter
                </v-btn>
              </v-col>
              <v-col cols="12" sm="6">
                <v-btn block size="large" color="warning" variant="tonal" to="/librarian/activations" prepend-icon="mdi-account-check-outline" class="justify-start">
                  Pending Activations ({{ data.pendingActivations }})
                </v-btn>
              </v-col>
              <v-col cols="12" sm="6">
                <v-btn block size="large" color="error" variant="tonal" to="/librarian/lost-damaged" prepend-icon="mdi-book-alert-outline" class="justify-start">
                  Lost &amp; Damaged Workflow
                </v-btn>
              </v-col>
              <v-col cols="12" sm="6">
                <v-btn block size="large" color="primary" variant="outlined" to="/librarian/reports" prepend-icon="mdi-clipboard-check-outline" class="justify-start">
                  No-Dues &amp; Reports
                </v-btn>
              </v-col>
            </v-row>
          </v-card>
        </v-col>

        <v-col cols="12" lg="5">
          <v-card class="libra-card h-100">
            <div class="px-5 py-4" style="border-bottom: 1px solid rgb(var(--v-theme-outline));">
              <h2 class="text-subtitle-1 font-weight-semibold mb-0">Low-Stock &amp; Out-of-Stock Alerts</h2>
            </div>
            <StateEmpty v-if="!data.lowStockAlerts.length" icon="mdi-check-circle-outline" title="Stock levels healthy" description="No titles currently have 1 or fewer available copies." />
            <v-list v-else density="compact" class="py-1">
              <v-list-item v-for="alert in data.lowStockAlerts" :key="alert.bookId" class="px-5" @click="router.push('/librarian/copies')">
                <v-list-item-title class="text-body-2 font-weight-medium">{{ alert.title }}</v-list-item-title>
                <v-list-item-subtitle class="tabular-nums">{{ alert.availableCopies }} / {{ alert.totalCopies }} copies available</v-list-item-subtitle>
                <template #append>
                  <StatusBadge :status="alert.availableCopies === 0 ? 'out_of_stock' : 'low_stock'" size="x-small" />
                </template>
              </v-list-item>
            </v-list>
          </v-card>
        </v-col>
      </v-row>

      <v-row>
        <v-col cols="12" lg="7">
          <v-card class="libra-card h-100">
            <div class="d-flex justify-space-between align-center px-5 py-4" style="border-bottom: 1px solid rgb(var(--v-theme-outline));">
              <h2 class="text-subtitle-1 font-weight-semibold mb-0">FIFO Waiting Reservations</h2>
              <v-btn variant="text" size="small" color="primary" to="/librarian/reservations">View Queue</v-btn>
            </div>
            <StateEmpty v-if="!queue.length" icon="mdi-bookmark-outline" title="Queue is empty" description="No waiting reservations right now." />
            <v-list v-else density="compact" class="py-1">
              <v-list-item v-for="r in queue" :key="r.id" class="px-5">
                <v-list-item-title class="text-body-2 font-weight-medium">{{ r.bookTitle }}</v-list-item-title>
                <v-list-item-subtitle>{{ r.memberName }} ({{ r.memberCollegeId }}) · {{ fmt(r.requestedAt) }}</v-list-item-subtitle>
                <template #append>
                  <StatusBadge status="waiting" :label="`#${r.queuePosition}`" size="x-small" />
                </template>
              </v-list-item>
            </v-list>
          </v-card>
        </v-col>

        <v-col cols="12" lg="5">
          <v-card class="libra-card h-100">
            <div class="px-5 py-4" style="border-bottom: 1px solid rgb(var(--v-theme-outline));">
              <h2 class="text-subtitle-1 font-weight-semibold mb-0">Recent Activity Log</h2>
            </div>
            <StateEmpty v-if="!data.recentActivity.length" icon="mdi-history" title="No activity yet" description="Library actions will appear here." />
            <v-list v-else density="compact" class="py-1">
              <v-list-item v-for="(ev, idx) in data.recentActivity" :key="idx" class="px-5">
                <v-list-item-title class="text-body-2 font-weight-medium">{{ ev.action.replaceAll('_', ' ') }}</v-list-item-title>
                <v-list-item-subtitle>{{ ev.details }}</v-list-item-subtitle>
                <template #append><span class="text-caption libra-muted tabular-nums">{{ fmt(ev.createdAt) }}</span></template>
              </v-list-item>
            </v-list>
          </v-card>
        </v-col>
      </v-row>
    </template>
  </section>
</template>
