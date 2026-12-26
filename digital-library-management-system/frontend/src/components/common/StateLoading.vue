<script setup>
defineProps({
  type: {
    type: String,
    default: 'table',
  },
  count: {
    type: Number,
    default: 4,
  },
})
</script>

<template>
  <div role="status" aria-busy="true" aria-label="Loading content">
    <v-row v-if="type === 'cards'" dense>
      <v-col v-for="n in count" :key="n" cols="12" sm="6" lg="3">
        <v-card class="libra-card pa-4">
          <v-skeleton-loader type="heading, text" />
        </v-card>
      </v-col>
    </v-row>

    <v-card v-else-if="type === 'detail'" class="libra-card pa-6">
      <v-skeleton-loader type="heading, paragraph, paragraph" />
    </v-card>

    <v-card v-else class="libra-card pa-4">
      <v-skeleton-loader :type="`table-heading, table-tbody`" />
    </v-card>
  </div>
</template>
