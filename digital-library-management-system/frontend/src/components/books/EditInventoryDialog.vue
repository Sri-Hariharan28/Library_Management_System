<script setup>
import { computed, ref, watch } from 'vue'
import StatusBadge from '@/components/common/StatusBadge.vue'
import StateLoading from '@/components/common/StateLoading.vue'
import StateError from '@/components/common/StateError.vue'
import { catalogueApi } from '@/services/api'
import { useNotificationStore } from '@/stores/notifications'
import { extractErrorMessage } from '@/services/apiClient'

const props = defineProps({
  modelValue: { type: Boolean, default: false },
  bookId: { type: [Number, String], default: null },
})

const emit = defineEmits(['update:modelValue', 'saved'])
const notify = useNotificationStore()

const loading = ref(false)
const saving = ref(false)
const loadError = ref('')
const detail = ref(null)

const targetQuantity = ref(0)
const accessionPrefix = ref('')
const shelfLocation = ref('')
const notes = ref('')
const selectedRetireIds = ref([])

const book = computed(() => detail.value?.book || null)
const allCopies = computed(() => detail.value?.copies || [])
const currentActiveCount = computed(() =>
  book.value ? Number(book.value.totalCopies) - Number(book.value.retiredCopies || 0) : 0,
)

const eligibleAvailableCopies = computed(() =>
  allCopies.value
    .filter((c) => c.circulationStatus === 'AVAILABLE')
    .sort((a, b) => b.accessionNumber.localeCompare(a.accessionNumber)),
)

const numericTarget = computed(() => {
  const n = Number(targetQuantity.value)
  return Number.isInteger(n) && n >= 0 ? n : -1
})

const delta = computed(() => (numericTarget.value >= 0 ? numericTarget.value - currentActiveCount.value : 0))
const needToRetire = computed(() => (delta.value < 0 ? Math.abs(delta.value) : 0))
const insufficientAvailable = computed(() => needToRetire.value > eligibleAvailableCopies.value.length)
const invalidRetireSelection = computed(
  () => needToRetire.value > 0 && !insufficientAvailable.value && selectedRetireIds.value.length !== needToRetire.value,
)

const canSubmit = computed(() => {
  if (loading.value || saving.value || !book.value || numericTarget.value < 0) return false
  if (delta.value > 100) return false
  if (insufficientAvailable.value) return false
  if (invalidRetireSelection.value) return false
  return true
})

function autoSelectCopiesToRetire() {
  if (needToRetire.value > 0 && !insufficientAvailable.value) {
    selectedRetireIds.value = eligibleAvailableCopies.value.slice(0, needToRetire.value).map((c) => c.id)
  } else {
    selectedRetireIds.value = []
  }
}

async function fetchDetail() {
  if (!props.bookId) return
  loading.value = true
  loadError.value = ''
  try {
    const d = await catalogueApi.getBook(props.bookId)
    detail.value = d
    targetQuantity.value = Number(d.book.totalCopies) - Number(d.book.retiredCopies || 0)
    shelfLocation.value = d.book.shelfLocation || ''
    accessionPrefix.value = ''
    notes.value = ''
    selectedRetireIds.value = []
  } catch (err) {
    loadError.value = extractErrorMessage(err)
  } finally {
    loading.value = false
  }
}

function toggleRetireCopy(copyId) {
  const idx = selectedRetireIds.value.indexOf(copyId)
  if (idx >= 0) {
    selectedRetireIds.value = selectedRetireIds.value.filter((id) => id !== copyId)
  } else {
    selectedRetireIds.value = [...selectedRetireIds.value, copyId]
  }
}

async function submit() {
  if (!canSubmit.value || !book.value) return
  saving.value = true
  try {
    const res = await catalogueApi.adjustInventory(book.value.id, {
      targetQuantity: numericTarget.value,
      accessionPrefix: accessionPrefix.value?.trim() || null,
      shelfLocation: shelfLocation.value?.trim() || null,
      notes: notes.value?.trim() || null,
      copyIdsToRetire: needToRetire.value > 0 ? selectedRetireIds.value : [],
    })
    if (res.addedCount > 0) {
      notify.success(`Added ${res.addedCount} new AVAILABLE copy/copies (${res.addedAccessionNumbers.join(', ')}).`)
    } else if (res.retiredCount > 0) {
      notify.success(`Safely retired ${res.retiredCount} copy/copies (${res.retiredAccessionNumbers.join(', ')}).`)
    } else {
      notify.info('Target quantity matches current active stock. No changes made.')
    }
    emit('saved', res)
    emit('update:modelValue', false)
  } catch (err) {
    notify.error(extractErrorMessage(err))
  } finally {
    saving.value = false
  }
}

watch(
  () => [props.modelValue, props.bookId],
  ([open]) => {
    if (open && props.bookId) fetchDetail()
  },
)

watch(targetQuantity, () => {
  autoSelectCopiesToRetire()
})
</script>

<template>
  <v-dialog :model-value="modelValue" max-width="640" @update:model-value="$emit('update:modelValue', $event)">
    <v-card class="libra-card pa-6">
      <div class="d-flex align-start justify-space-between ga-3 mb-3">
        <div>
          <h2 class="text-h6 font-weight-semibold mb-0">Edit Inventory</h2>
          <p class="text-caption libra-muted mb-0">
            {{ book ? book.title : 'Adjust physical copy quantity by creating or safely retiring real copy records.' }}
          </p>
        </div>
        <v-btn icon size="small" variant="text" aria-label="Close" @click="$emit('update:modelValue', false)">
          <v-icon icon="mdi-close" />
        </v-btn>
      </div>

      <StateLoading v-if="loading" type="cards" :count="2" />
      <StateError v-else-if="loadError" :message="loadError" @retry="fetchDetail" />

      <template v-else-if="book">
        <!-- Derived Inventory Counts from Real BOOK_COPY Records -->
        <div class="d-flex flex-wrap ga-2 mb-4 tabular-nums">
          <v-chip color="primary-soft" variant="flat" size="small">
            <span class="font-weight-semibold" style="color: rgb(var(--v-theme-on-primary-soft));">
              Active Stock: {{ currentActiveCount }}
            </span>
          </v-chip>
          <v-chip color="success" variant="tonal" size="small">Available: {{ book.availableCopies }}</v-chip>
          <v-chip color="info" variant="tonal" size="small">On Loan: {{ book.onLoanCopies }}</v-chip>
          <v-chip color="warning" variant="tonal" size="small">Reserved: {{ book.reservedCopies }}</v-chip>
          <v-chip color="error" variant="tonal" size="small">Lost: {{ book.lostCopies }}</v-chip>
          <v-chip color="error" variant="tonal" size="small">Damaged: {{ book.damagedCopies }}</v-chip>
          <v-chip color="secondary" variant="tonal" size="small">Retired: {{ book.retiredCopies }}</v-chip>
          <v-chip variant="outlined" size="small">All Records: {{ book.totalCopies }}</v-chip>
        </div>

        <v-divider class="mb-4" />

        <v-row dense>
          <v-col cols="12" sm="5">
            <v-text-field
              v-model.number="targetQuantity"
              type="number"
              min="0"
              max="500"
              label="Target Active Quantity *"
              hint="Non-retired physical copies"
              persistent-hint
            />
          </v-col>
          <v-col v-if="delta > 0" cols="12" sm="4">
            <v-text-field
              v-model="accessionPrefix"
              label="Accession Prefix"
              placeholder="Defaults to LIB-"
            />
          </v-col>
          <v-col v-if="delta > 0" cols="12" sm="3">
            <v-text-field
              v-model="shelfLocation"
              label="Shelf"
            />
          </v-col>
        </v-row>

        <!-- Dynamic Preview Banner -->
        <v-alert v-if="delta > 100" type="error" variant="tonal" density="compact" rounded="lg" class="mt-3">
          You can add at most 100 physical copies in a single adjustment.
        </v-alert>
        <v-alert v-else-if="delta > 0" type="success" variant="tonal" density="compact" rounded="lg" class="mt-3">
          Will automatically create <strong>{{ delta }}</strong> new <strong>AVAILABLE</strong> physical copy
          record{{ delta === 1 ? '' : 's' }} with unique accession numbers ({{ currentActiveCount }} → {{ numericTarget }}).
        </v-alert>
        <v-alert v-else-if="delta === 0 && numericTarget >= 0" type="info" variant="tonal" density="compact" rounded="lg" class="mt-3">
          Target matches current active quantity (<strong>{{ currentActiveCount }}</strong>). No changes will be made.
        </v-alert>
        <v-alert v-else-if="insufficientAvailable" type="error" variant="tonal" density="compact" rounded="lg" class="mt-3">
          Cannot reduce active copies from <strong>{{ currentActiveCount }}</strong> to <strong>{{ numericTarget }}</strong>.
          Need to retire <strong>{{ needToRetire }}</strong> copy/copies, but only
          <strong>{{ eligibleAvailableCopies.length }}</strong> AVAILABLE copy/copies can be retired.
          On-loan ({{ book.onLoanCopies }}), reserved ({{ book.reservedCopies }}), lost ({{ book.lostCopies }}),
          and damaged ({{ book.damagedCopies }}) copies cannot be retired.
        </v-alert>
        <template v-else-if="needToRetire > 0">
          <v-alert type="warning" variant="tonal" density="compact" rounded="lg" class="mt-3 mb-3">
            Will safely retire <strong>{{ needToRetire }}</strong> eligible AVAILABLE copy/copies
            ({{ currentActiveCount }} → {{ numericTarget }}). History and accession numbers are preserved permanently.
            Selected: <strong>{{ selectedRetireIds.length }} / {{ needToRetire }}</strong>.
          </v-alert>

          <v-card variant="outlined" class="rounded-lg mb-3" style="max-height: 210px; overflow-y: auto;">
            <v-list density="compact" class="py-0">
              <v-list-item
                v-for="copy in eligibleAvailableCopies"
                :key="copy.id"
                @click="toggleRetireCopy(copy.id)"
              >
                <template #prepend>
                  <v-checkbox-btn
                    :model-value="selectedRetireIds.includes(copy.id)"
                    color="warning"
                    @click.stop="toggleRetireCopy(copy.id)"
                  />
                </template>
                <v-list-item-title class="font-weight-semibold tabular-nums">
                  {{ copy.accessionNumber }}
                </v-list-item-title>
                <v-list-item-subtitle class="text-caption">
                  Shelf: {{ copy.shelfLocation || '—' }} · Condition: {{ copy.conditionStatus }}
                </v-list-item-subtitle>
                <template #append>
                  <StatusBadge :status="copy.circulationStatus" size="x-small" />
                </template>
              </v-list-item>
            </v-list>
          </v-card>
        </template>

        <v-text-field
          v-if="delta !== 0"
          v-model="notes"
          label="Adjustment Notes (optional)"
          placeholder="e.g. New semester procurement or damaged stock retirement"
          density="compact"
          class="mt-3"
        />

        <div class="d-flex justify-end ga-2 mt-5">
          <v-btn variant="text" @click="$emit('update:modelValue', false)">Cancel</v-btn>
          <v-btn
            color="primary"
            variant="flat"
            :disabled="!canSubmit"
            :loading="saving"
            @click="submit"
          >
            {{
              delta > 0
                ? `Add ${delta} Copies`
                : delta < 0
                  ? `Confirm Retire (${needToRetire})`
                  : 'Save (No Changes)'
            }}
          </v-btn>
        </div>
      </template>
    </v-card>
  </v-dialog>
</template>
