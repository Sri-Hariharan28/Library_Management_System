<script setup>
import { ref } from 'vue'
import PageHeader from '@/components/common/PageHeader.vue'
import StatusBadge from '@/components/common/StatusBadge.vue'
import StateEmpty from '@/components/common/StateEmpty.vue'
import { catalogueApi, loanApi, overrideApi } from '@/services/api'
import { useNotificationStore } from '@/stores/notifications'
import { extractErrorMessage } from '@/services/apiClient'

const notify = useNotificationStore()
const mode = ref('issue')

// Issue desk state (barcode-scanner keyboard friendly: Enter key triggers lookup)
const collegeId = ref('')
const accessionInput = ref('')
const eligibility = ref(null)
const memberLoans = ref([])
const copyInfo = ref(null)
const processing = ref(false)
const lastResult = ref(null)

// Override request modal
const overrideDialog = ref(false)
const overrideReason = ref('')
const requestingOverride = ref(false)

async function lookupMember() {
  if (!collegeId.value.trim()) return
  try {
    eligibility.value = await loanApi.checkEligibility(collegeId.value.trim())
    const active = await loanApi.memberActive(eligibility.value.memberId, { size: 20 })
    memberLoans.value = active.content || []
  } catch (err) {
    eligibility.value = null
    memberLoans.value = []
    notify.error(extractErrorMessage(err))
  }
}

async function lookupCopy() {
  if (!accessionInput.value.trim()) return
  try {
    copyInfo.value = await catalogueApi.copyByAccession(accessionInput.value.trim())
  } catch (err) {
    copyInfo.value = null
    notify.error(extractErrorMessage(err))
  }
}

async function confirmIssue() {
  if (!eligibility.value || !copyInfo.value) return
  processing.value = true
  try {
    const loan = await loanApi.issue({
      collegeId: eligibility.value.collegeId,
      accessionNumber: copyInfo.value.accessionNumber,
      overrideRequestId: eligibility.value.eligibleToBorrow ? null : eligibility.value.approvedOverrideId,
    })
    lastResult.value = { type: 'ISSUE', loan }
    notify.success(`Issued ${loan.accessionNumber} to ${loan.memberName}. Due: ${loan.dueDate}`)
    accessionInput.value = ''
    copyInfo.value = null
    await lookupMember()
  } catch (err) {
    notify.error(extractErrorMessage(err))
  } finally {
    processing.value = false
  }
}

async function confirmReturn() {
  if (!accessionInput.value.trim()) return
  processing.value = true
  try {
    const res = await loanApi.returnCopy({ accessionNumber: accessionInput.value.trim() })
    lastResult.value = { type: 'RETURN', res }
    notify.success(
      `Returned ${res.loan.accessionNumber}. Fine assessed: ₹${Number(res.fineAssessed).toFixed(2)}.`
      + (res.heldForMemberCollegeId ? ` Held 2 days for ${res.heldForMemberCollegeId}.` : ''),
    )
    accessionInput.value = ''
    copyInfo.value = null
  } catch (err) {
    notify.error(extractErrorMessage(err))
  } finally {
    processing.value = false
  }
}

async function submitOverride() {
  if (!eligibility.value || !overrideReason.value.trim()) return
  requestingOverride.value = true
  try {
    const restrictionType = eligibility.value.fineBlocked ? 'FINE_THRESHOLD' : eligibility.value.limitReached ? 'LOAN_LIMIT' : 'OTHER'
    await overrideApi.create({
      memberId: eligibility.value.memberId,
      restrictionType,
      restrictionSnapshot: eligibility.value.blockingReason,
      reason: overrideReason.value.trim(),
    })
    notify.success('Override request submitted for Admin approval.')
    overrideDialog.value = false
    overrideReason.value = ''
  } catch (err) {
    notify.error(extractErrorMessage(err))
  } finally {
    requestingOverride.value = false
  }
}
</script>

<template>
  <section class="libra-main-container">
    <PageHeader title="Circulation Desk: Issue / Return" subtitle="Barcode-scanner compatible desk (keyboard input + Enter to lookup).">
      <template #actions>
        <v-chip color="primary-soft" variant="flat">
          <v-icon icon="mdi-barcode-scan" start size="16" color="on-primary-soft" />
          <span style="color: rgb(var(--v-theme-on-primary-soft));" class="font-weight-semibold">Scanner Ready</span>
        </v-chip>
      </template>
    </PageHeader>

    <!-- Prominent Issue / Return Switcher -->
    <v-card class="libra-card pa-2 mb-5">
      <v-btn-toggle v-model="mode" mandatory divided color="primary" class="w-100">
        <v-btn value="issue" class="flex-grow-1" size="large" prepend-icon="mdi-book-arrow-right-outline">
          Issue Book (Check-out)
        </v-btn>
        <v-btn value="return" class="flex-grow-1" size="large" prepend-icon="mdi-book-arrow-left-outline">
          Return Book (Check-in)
        </v-btn>
      </v-btn-toggle>
    </v-card>

    <v-row>
      <v-col cols="12" lg="7">
        <v-card v-if="mode === 'issue'" class="libra-card pa-5 mb-5">
          <h2 class="text-subtitle-1 font-weight-semibold mb-3">Step 1: Member Verification</h2>
          <div class="d-flex ga-2 mb-4">
            <v-text-field
              v-model="collegeId"
              placeholder="Scan or type College ID (e.g. CS2026-001)"
              prepend-inner-icon="mdi-card-account-details-outline"
              @keydown.enter="lookupMember"
            />
            <v-btn color="primary" variant="flat" size="large" @click="lookupMember">Find Member</v-btn>
          </div>

          <v-card v-if="eligibility" class="pa-4 mb-5" variant="outlined" style="border-color: rgb(var(--v-theme-outline));">
            <div class="d-flex flex-wrap align-center justify-space-between ga-2 mb-3">
              <div>
                <div class="text-subtitle-1 font-weight-semibold">{{ eligibility.fullName }}</div>
                <div class="text-caption libra-muted tabular-nums">
                  {{ eligibility.collegeId }} · {{ eligibility.department }} · {{ eligibility.memberType }} ({{ eligibility.loanDays }}d policy)
                </div>
              </div>
              <StatusBadge :status="eligibility.eligibleToBorrow ? 'eligible' : 'restricted'" />
            </div>

            <div class="d-flex flex-wrap ga-4 text-body-2">
              <div>Active Loans: <strong class="tabular-nums">{{ eligibility.activeLoans }} / {{ eligibility.maxLoans }}</strong></div>
              <div>Unpaid Fines: <strong class="tabular-nums" :class="{ 'text-error': eligibility.fineBlocked }">₹{{ Number(eligibility.unpaidFines).toFixed(2) }}</strong> (block &gt; ₹{{ Number(eligibility.fineBlockThreshold).toFixed(0) }})</div>
            </div>

            <v-alert v-if="!eligibility.eligibleToBorrow" type="error" variant="tonal" density="compact" class="mt-3">
              <div class="d-flex flex-wrap align-center justify-space-between ga-2">
                <span>{{ eligibility.blockingReason }}</span>
                <v-chip v-if="eligibility.approvedOverrideId" color="success" size="small">Approved Override #{{ eligibility.approvedOverrideId }}</v-chip>
                <v-btn v-else size="x-small" color="warning" variant="flat" @click="overrideDialog = true">Request Override</v-btn>
              </div>
            </v-alert>
          </v-card>

          <h2 class="text-subtitle-1 font-weight-semibold mb-3">Step 2: Book Copy Scan</h2>
          <div class="d-flex ga-2 mb-4">
            <v-text-field
              v-model="accessionInput"
              placeholder="Scan or type Accession No. (e.g. LIB-01001)"
              prepend-inner-icon="mdi-barcode"
              @keydown.enter="lookupCopy"
            />
            <v-btn color="primary" variant="tonal" size="large" @click="lookupCopy">Fetch Copy</v-btn>
          </div>

          <v-card v-if="copyInfo" class="pa-4 mb-5" variant="outlined" style="border-color: rgb(var(--v-theme-outline));">
            <div class="d-flex justify-space-between align-start ga-2">
              <div>
                <div class="text-subtitle-2 font-weight-semibold">{{ copyInfo.bookTitle }}</div>
                <div class="text-caption libra-muted tabular-nums">Accession: {{ copyInfo.accessionNumber }} · Shelf: {{ copyInfo.shelfLocation || '—' }}</div>
              </div>
              <StatusBadge :status="copyInfo.circulationStatus" size="x-small" />
            </div>
          </v-card>

          <v-btn
            color="primary"
            variant="flat"
            size="large"
            block
            :loading="processing"
            :disabled="!eligibility || !copyInfo || (!eligibility.eligibleToBorrow && !eligibility.approvedOverrideId)"
            prepend-icon="mdi-check-circle-outline"
            @click="confirmIssue"
          >
            Confirm Issue to Member
          </v-btn>
        </v-card>

        <v-card v-else class="libra-card pa-5 mb-5">
          <h2 class="text-subtitle-1 font-weight-semibold mb-2">Normal Book Return</h2>
          <p class="text-body-2 libra-muted mb-4">
            For lost or damaged copies, use the separate <router-link to="/librarian/lost-damaged" class="text-primary font-weight-semibold">Lost &amp; Damaged Books</router-link> workflow.
          </p>
          <div class="d-flex ga-2 mb-4">
            <v-text-field
              v-model="accessionInput"
              placeholder="Scan or type Accession No."
              prepend-inner-icon="mdi-barcode-scan"
              @keydown.enter="confirmReturn"
            />
            <v-btn color="primary" variant="flat" size="large" :loading="processing" @click="confirmReturn">
              Process Return
            </v-btn>
          </div>

          <v-alert v-if="lastResult?.type === 'RETURN'" type="success" variant="tonal" rounded="lg">
            <div class="font-weight-semibold">Return Complete — {{ lastResult.res.loan.accessionNumber }}</div>
            <div class="text-body-2 mt-1 tabular-nums">
              Overdue days: {{ lastResult.res.overdueDays }} · Fine assessed: ₹{{ Number(lastResult.res.fineAssessed).toFixed(2) }} · New copy status: {{ lastResult.res.resultingCopyStatus }}
            </div>
            <div v-if="lastResult.res.heldForMemberCollegeId" class="text-body-2 mt-1">
              Assigned to FIFO reservation for <strong>{{ lastResult.res.heldForMemberCollegeId }}</strong> (2-day hold).
            </div>
          </v-alert>
        </v-card>
      </v-col>

      <v-col cols="12" lg="5">
        <v-card class="libra-card h-100">
          <div class="px-5 py-4" style="border-bottom: 1px solid rgb(var(--v-theme-outline));">
            <h2 class="text-subtitle-1 font-weight-semibold mb-0">Member's Current Active Loans</h2>
          </div>
          <StateEmpty v-if="!memberLoans.length" icon="mdi-account-search-outline" title="No member loans loaded" description="Look up a member by College ID to inspect their active loans and due dates." />
          <v-list v-else lines="two" class="py-1">
            <v-list-item v-for="l in memberLoans" :key="l.id" class="px-5">
              <v-list-item-title class="text-body-2 font-weight-semibold">{{ l.bookTitle }}</v-list-item-title>
              <v-list-item-subtitle class="tabular-nums">{{ l.accessionNumber }} · Due: {{ l.dueDate }}</v-list-item-subtitle>
              <template #append>
                <StatusBadge :status="l.overdueDays > 0 ? 'overdue' : 'active'" size="x-small" />
              </template>
            </v-list-item>
          </v-list>
        </v-card>
      </v-col>
    </v-row>

    <v-dialog v-model="overrideDialog" max-width="480">
      <v-card class="libra-card pa-6">
        <h2 class="text-h6 font-weight-semibold mb-2">Request Restriction Override</h2>
        <p class="text-body-2 libra-muted mb-4">Only an Administrator can approve or reject borrowing restriction overrides.</p>
        <v-textarea v-model="overrideReason" label="Justification / Reason *" rows="3" class="mb-4" />
        <div class="d-flex justify-end ga-2">
          <v-btn variant="text" @click="overrideDialog = false">Cancel</v-btn>
          <v-btn color="warning" variant="flat" :loading="requestingOverride" @click="submitOverride">Submit Request</v-btn>
        </div>
      </v-card>
    </v-dialog>
  </section>
</template>
