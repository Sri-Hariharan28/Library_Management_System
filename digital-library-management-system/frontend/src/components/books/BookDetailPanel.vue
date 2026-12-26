<script setup>
import BookCover from './BookCover.vue'
import StatusBadge from '@/components/common/StatusBadge.vue'

defineProps({
  book: { type: Object, required: true },
  showReserve: { type: Boolean, default: false },
  showBorrow: { type: Boolean, default: false },
  eligibility: { type: Object, default: null },
  alreadyBorrowed: { type: Boolean, default: false },
  alreadyReserved: { type: Boolean, default: false },
  borrowing: { type: Boolean, default: false },
  reserving: { type: Boolean, default: false },
  detailRoute: { type: String, default: '' },
})

defineEmits(['borrow', 'reserve'])
</script>

<template>
  <v-card class="libra-card pa-5">
    <div style="max-width: 170px;" class="mx-auto mb-4">
      <BookCover
        :title="book.title"
        :author="book.authors?.[0]?.name || ''"
        :src="book.coverImageUrl || ''"
      />
    </div>

    <div class="d-flex flex-wrap align-center justify-space-between ga-2 mb-1">
      <h2 class="text-h6 font-weight-semibold">{{ book.title }}</h2>
    </div>
    <p class="text-body-2 libra-muted mb-3">
      {{ book.authors?.map((a) => a.name).join(', ') || 'Unknown Author' }}
    </p>

    <div class="d-flex flex-wrap ga-1 mb-4">
      <v-chip
        v-for="cat in book.categories || []"
        :key="cat.id"
        color="primary-soft"
        variant="flat"
        size="small"
      >
        <span style="color: rgb(var(--v-theme-on-primary-soft));">{{ cat.name }}</span>
      </v-chip>
    </div>

    <v-divider class="mb-3" />

    <dl class="d-flex flex-column ga-2 text-body-2">
      <div class="d-flex justify-space-between ga-2">
        <dt class="libra-muted">ISBN-13</dt>
        <dd class="font-weight-medium tabular-nums">{{ book.isbn13 || '—' }}</dd>
      </div>
      <div class="d-flex justify-space-between ga-2">
        <dt class="libra-muted">Edition</dt>
        <dd class="font-weight-medium">{{ book.edition || '—' }}</dd>
      </div>
      <div class="d-flex justify-space-between ga-2">
        <dt class="libra-muted">Publisher</dt>
        <dd class="font-weight-medium text-right">{{ book.publisher || '—' }}</dd>
      </div>
      <div class="d-flex justify-space-between ga-2">
        <dt class="libra-muted">Year</dt>
        <dd class="font-weight-medium tabular-nums">{{ book.publicationYear || '—' }}</dd>
      </div>
      <div class="d-flex justify-space-between ga-2">
        <dt class="libra-muted">Language</dt>
        <dd class="font-weight-medium">{{ book.language || '—' }}</dd>
      </div>
      <div class="d-flex justify-space-between ga-2">
        <dt class="libra-muted">Shelf</dt>
        <dd class="font-weight-medium tabular-nums">{{ book.shelfLocation || '—' }}</dd>
      </div>
      <div class="d-flex justify-space-between align-center ga-2">
        <dt class="libra-muted">Availability</dt>
        <dd>
          <StatusBadge
            :status="book.availableCopies > 0 ? 'available' : 'out_of_stock'"
            :label="`${book.availableCopies} / ${book.totalCopies} Copies`"
            size="x-small"
          />
        </dd>
      </div>
    </dl>

    <div class="d-flex flex-column ga-2 mt-5">
      <v-alert
        v-if="alreadyBorrowed"
        type="info"
        variant="tonal"
        density="compact"
        rounded="lg"
      >
        You already have an active loan for this book. Manage or renew it in My Borrowed Books.
      </v-alert>

      <template v-else-if="book.availableCopies > 0 && (showBorrow || showReserve)">
        <v-alert
          v-if="eligibility && !eligibility.eligibleToBorrow"
          type="warning"
          variant="tonal"
          density="compact"
          rounded="lg"
        >
          {{ eligibility.blockingReason }}
          <div v-if="eligibility.fineBlocked" class="mt-1">
            <router-link to="/member/fines" class="font-weight-semibold text-decoration-underline">
              Pay outstanding fines
            </router-link>
            to unlock borrowing (balance must be ₹{{ Number(eligibility.fineBlockThreshold).toFixed(0) }} or less).
          </div>
        </v-alert>

        <v-btn
          v-if="showBorrow"
          color="primary"
          variant="flat"
          block
          :disabled="Boolean(eligibility && !eligibility.eligibleToBorrow)"
          :loading="borrowing"
          prepend-icon="mdi-book-plus-outline"
          @click="$emit('borrow', book)"
        >
          Borrow Now
        </v-btn>
        <div
          v-if="showBorrow && (!eligibility || eligibility.eligibleToBorrow)"
          class="text-caption libra-muted text-center"
        >
          Instant allocation · Due in {{ eligibility?.loanDays || 14 }} days
        </div>
      </template>

      <template v-else-if="showReserve && book.availableCopies === 0">
        <v-alert
          v-if="alreadyReserved"
          type="warning"
          variant="tonal"
          density="compact"
          rounded="lg"
        >
          You already have an active reservation for this title. Check My Reservations for queue status.
        </v-alert>
        <v-btn
          v-else
          color="primary"
          variant="flat"
          block
          :loading="reserving"
          prepend-icon="mdi-bookmark-plus-outline"
          @click="$emit('reserve', book)"
        >
          Reserve
        </v-btn>
      </template>

      <v-btn
        v-if="detailRoute"
        color="primary"
        variant="outlined"
        block
        :to="detailRoute"
        prepend-icon="mdi-open-in-new"
      >
        View Full Details &amp; Copies
      </v-btn>
    </div>
  </v-card>
</template>
