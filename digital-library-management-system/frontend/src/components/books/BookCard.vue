<script setup>
import BookCover from './BookCover.vue'
import StatusBadge from '@/components/common/StatusBadge.vue'

defineProps({
  book: { type: Object, required: true },
  selected: { type: Boolean, default: false },
  showActions: { type: Boolean, default: false },
  alreadyBorrowed: { type: Boolean, default: false },
  alreadyReserved: { type: Boolean, default: false },
  canBorrow: { type: Boolean, default: true },
  borrowDisabledReason: { type: String, default: '' },
  borrowing: { type: Boolean, default: false },
  reserving: { type: Boolean, default: false },
})

defineEmits(['select', 'borrow', 'reserve'])
</script>

<template>
  <article
    class="libra-book-card pa-3 d-flex flex-column h-100"
    :class="{ 'libra-book-card--selected': selected }"
    tabindex="0"
    role="button"
    :aria-label="`Inspect ${book.title}`"
    @click="$emit('select', book)"
    @keydown.enter="$emit('select', book)"
    @keydown.space.prevent="$emit('select', book)"
  >
    <BookCover
      :title="book.title"
      :author="book.authors?.[0]?.name || ''"
      :src="book.coverImageUrl || ''"
      compact
    />

    <div class="mt-3 flex-grow-1 d-flex flex-column">
      <h3
        class="text-body-2 font-weight-semibold"
        style="line-height: 1.3; display: -webkit-box; -webkit-line-clamp: 2; -webkit-box-orient: vertical; overflow: hidden;"
      >
        {{ book.title }}
      </h3>
      <p class="text-caption libra-muted text-truncate mt-1 mb-2">
        {{ book.authors?.map((a) => a.name).join(', ') || 'Unknown Author' }}
      </p>

      <div class="mt-auto d-flex flex-column ga-2">
        <div class="d-flex align-center justify-space-between ga-1">
          <StatusBadge
            :status="book.availableCopies > 0 ? 'available' : 'out_of_stock'"
            :label="book.availableCopies > 0 ? `${book.availableCopies} Available` : 'Unavailable'"
            size="x-small"
          />
          <span class="text-caption libra-muted tabular-nums text-truncate">
            {{ book.shelfLocation || '—' }}
          </span>
        </div>

        <template v-if="showActions">
          <v-chip
            v-if="alreadyBorrowed"
            color="info"
            variant="tonal"
            size="small"
            class="justify-center font-weight-medium"
            @click.stop
          >
            <v-icon icon="mdi-book-check-outline" start size="14" />
            Already Borrowed
          </v-chip>
          <v-btn
            v-else-if="book.availableCopies > 0"
            color="primary"
            variant="flat"
            size="small"
            block
            :disabled="!canBorrow"
            :loading="borrowing"
            :title="borrowDisabledReason || 'Borrow an available copy immediately'"
            prepend-icon="mdi-book-plus-outline"
            @click.stop="$emit('borrow', book)"
          >
            Borrow Now
          </v-btn>
          <v-chip
            v-else-if="alreadyReserved"
            color="warning"
            variant="tonal"
            size="small"
            class="justify-center font-weight-medium"
            @click.stop
          >
            <v-icon icon="mdi-bookmark-check-outline" start size="14" />
            Reserved
          </v-chip>
          <v-btn
            v-else
            color="primary"
            variant="outlined"
            size="small"
            block
            :loading="reserving"
            prepend-icon="mdi-bookmark-plus-outline"
            @click.stop="$emit('reserve', book)"
          >
            Reserve
          </v-btn>
        </template>
      </div>
    </div>
  </article>
</template>
