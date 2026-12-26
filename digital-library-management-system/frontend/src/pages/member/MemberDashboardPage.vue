<script setup>
import { computed, onMounted, ref } from 'vue'
import PageHeader from '@/components/common/PageHeader.vue'
import StatCard from '@/components/common/StatCard.vue'
import StatusBadge from '@/components/common/StatusBadge.vue'
import StateLoading from '@/components/common/StateLoading.vue'
import StateError from '@/components/common/StateError.vue'
import StateEmpty from '@/components/common/StateEmpty.vue'
import BookCard from '@/components/books/BookCard.vue'
import { useRouter } from 'vue-router'
import { useAuthStore } from '@/stores/auth'
import { useNotificationStore } from '@/stores/notifications'
import { catalogueApi, loanApi, reportApi } from '@/services/api'
import { extractErrorMessage } from '@/services/apiClient'

const router = useRouter()
const authStore = useAuthStore()
const notify = useNotificationStore()
const loading = ref(true)
const error = ref('')
const dashboard = ref(null)
const newArrivals = ref([])
const borrowingBookId = ref(null)

const borrowedBookIds = computed(() => new Set((dashboard.value?.activeLoans || []).map((l) => l.bookId)))

async function handleBorrow(book) {
  if (!book || borrowingBookId.value) return
  borrowingBookId.value = book.id
  try {
    const loan = await loanApi.borrow(book.id)
    notify.success(`Borrowed "${loan.bookTitle}" (${loan.accessionNumber}) — Due ${loan.dueDate}.`)
    await load()
  } catch (err) {
    notify.error(extractErrorMessage(err))
  } finally {
    borrowingBookId.value = null
  }
}

const todayLabel = computed(() =>
  new Date().toLocaleDateString('en-IN', { weekday: 'long', month: 'short', day: 'numeric', year: 'numeric' }),
)

async function load() {
  loading.value = true
  error.value = ''
  try {
    const [d, arrivals] = await Promise.all([reportApi.memberDashboard(), catalogueApi.newArrivals()])
    dashboard.value = d
    newArrivals.value = arrivals || []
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
      :title="`Welcome back${authStore.user?.fullName ? ', ' + authStore.user.fullName.split(' ')[0] : ''}!`"
      :subtitle="`${todayLabel} · Student & Faculty Library Portal`"
    >
      <template #actions>
        <v-btn color="primary" variant="flat" to="/member/catalogue" prepend-icon="mdi-bookshelf">
          Explore Books
        </v-btn>
      </template>
    </PageHeader>

    <StateLoading v-if="loading" type="cards" />
    <StateError v-else-if="error" :message="error" @retry="load" />

    <template v-else-if="dashboard">
      <!-- Status Chips Strip -->
      <div class="d-flex flex-wrap ga-2 mb-5">
        <v-chip color="primary-soft" variant="flat" size="default">
          <v-icon icon="mdi-book-open-variant-outline" start size="16" color="on-primary-soft" />
          <span class="font-weight-semibold tabular-nums" style="color: rgb(var(--v-theme-on-primary-soft));">
            Active Loans: {{ dashboard.eligibility.activeLoans }} / {{ dashboard.eligibility.maxLoans }} Max
          </span>
        </v-chip>
        <v-chip :color="dashboard.eligibility.fineBlocked ? 'error' : 'surface-variant'" :variant="dashboard.eligibility.fineBlocked ? 'tonal' : 'flat'" size="default">
          <v-icon icon="mdi-currency-inr" start size="16" />
          <span class="font-weight-semibold tabular-nums">
            Unpaid Fines: ₹{{ Number(dashboard.eligibility.unpaidFines).toFixed(2) }} / ₹{{ Number(dashboard.eligibility.fineBlockThreshold).toFixed(0) }} Threshold
          </span>
        </v-chip>
        <StatusBadge :status="dashboard.eligibility.eligibleToBorrow ? 'eligible' : 'restricted'" size="default" />
      </div>

      <v-alert v-if="!dashboard.eligibility.eligibleToBorrow" type="error" variant="tonal" border="start" rounded="lg" class="mb-5">
        {{ dashboard.eligibility.blockingReason }}
      </v-alert>

      <div class="libra-kpi-grid-4 mb-6">
        <StatCard
          label="Currently Borrowed"
          :value="`${dashboard.eligibility.activeLoans}`"
          icon="mdi-book-open-page-variant-outline"
          color="primary"
          :helper="`${dashboard.eligibility.loanDays}-day loan period`"
        />
        <StatCard
          label="Active Reservations"
          :value="`${dashboard.activeReservations}`"
          icon="mdi-bookmark-outline"
          color="info"
          :helper="dashboard.heldReservations > 0 ? `${dashboard.heldReservations} ready for pickup` : 'FIFO queue'"
        />
        <StatCard
          label="Outstanding Fines"
          :value="`₹${Number(dashboard.eligibility.unpaidFines).toFixed(2)}`"
          icon="mdi-currency-inr"
          :color="dashboard.eligibility.fineBlocked ? 'error' : 'warning'"
          :helper="dashboard.eligibility.fineBlocked ? 'Exceeds threshold — blocked' : 'No threshold block'"
        />
        <StatCard
          label="Completed Loans"
          :value="`${dashboard.completedLoans}`"
          icon="mdi-history"
          color="success"
          helper="Returned books"
        />
      </div>

      <v-row>
        <v-col cols="12" lg="8">
          <v-card class="libra-card mb-6">
            <div class="d-flex align-center justify-space-between px-5 py-4" style="border-bottom: 1px solid rgb(var(--v-theme-outline));">
              <h2 class="text-subtitle-1 font-weight-semibold mb-0">Currently Borrowed Books</h2>
              <v-btn variant="text" size="small" color="primary" to="/member/loans">View All</v-btn>
            </div>
            <StateEmpty
              v-if="!dashboard.activeLoans.length"
              icon="mdi-book-open-outline"
              title="No active loans"
              description="Browse Explore Books to borrow an available book online, or visit the Circulation Desk."
            />
            <v-list v-else lines="two" class="py-1">
              <v-list-item v-for="loan in dashboard.activeLoans" :key="loan.id" class="px-5 py-3">
                <v-list-item-title class="font-weight-semibold">{{ loan.bookTitle }}</v-list-item-title>
                <v-list-item-subtitle class="tabular-nums mt-1">
                  Accession: {{ loan.accessionNumber }} · Due: {{ loan.dueDate }}
                  <span v-if="loan.overdueDays > 0" class="text-error font-weight-medium ml-2">
                    ({{ loan.overdueDays }}d overdue · ₹{{ Number(loan.estimatedFine).toFixed(2) }})
                  </span>
                </v-list-item-subtitle>
                <template #append>
                  <StatusBadge :status="loan.overdueDays > 0 ? 'overdue' : 'active'" />
                </template>
              </v-list-item>
            </v-list>
          </v-card>

          <v-card class="libra-card pa-5">
            <div class="d-flex align-center justify-space-between mb-4">
              <div>
                <h2 class="text-subtitle-1 font-weight-semibold mb-0">New Arrivals (Last 30 Days)</h2>
                <p class="text-caption libra-muted mb-0">Recently added titles in the college catalogue.</p>
              </div>
              <v-btn variant="text" size="small" color="primary" to="/member/catalogue?newArrivals=true">See All</v-btn>
            </div>
            <StateEmpty
              v-if="!newArrivals.length"
              icon="mdi-bookshelf"
              title="No recent arrivals"
              description="Books added within the past 30 days will appear here."
            />
            <div v-else class="libra-book-grid">
              <BookCard
                v-for="book in newArrivals.slice(0, 4)"
                :key="book.id"
                :book="book"
                show-actions
                :already-borrowed="borrowedBookIds.has(book.id)"
                :can-borrow="Boolean(dashboard.eligibility.eligibleToBorrow)"
                :borrow-disabled-reason="dashboard.eligibility.blockingReason || ''"
                :borrowing="borrowingBookId === book.id"
                @select="router.push(`/member/books/${book.id}`)"
                @borrow="handleBorrow"
              />
            </div>
          </v-card>
        </v-col>

        <v-col cols="12" lg="4">
          <v-card class="libra-card pa-5 mb-6">
            <h2 class="text-subtitle-1 font-weight-semibold mb-3">Quick Actions</h2>
            <div class="d-flex flex-column ga-2">
              <v-btn color="primary" variant="flat" block to="/member/catalogue" prepend-icon="mdi-magnify">Search Catalogue (OPAC)</v-btn>
              <v-btn color="primary" variant="outlined" block to="/member/loans" prepend-icon="mdi-autorenew">Renew / Manage Loans</v-btn>
              <v-btn color="primary" variant="outlined" block to="/member/reservations" prepend-icon="mdi-bookmark-outline">My Reservations</v-btn>
              <v-btn color="primary" variant="outlined" block to="/member/fines" prepend-icon="mdi-currency-inr">Fines &amp; Cashfree Payment</v-btn>
            </div>
          </v-card>

          <v-card class="libra-card pa-5">
            <h2 class="text-subtitle-1 font-weight-semibold mb-3">Policy Reminders</h2>
            <ul class="text-body-2 libra-muted pl-4 d-flex flex-column ga-2 mb-0">
              <li>Renew once only when no reservation exists for the title.</li>
              <li>Ready-for-pickup reservations are held for exactly <strong>2 days</strong>.</li>
              <li>You may cancel your own reservation at any time.</li>
              <li>Fines accrue at <strong>₹2/overdue day</strong>; unpaid fines strictly above <strong>₹100</strong> block new issues.</li>
            </ul>
          </v-card>
        </v-col>
      </v-row>
    </template>
  </section>
</template>
