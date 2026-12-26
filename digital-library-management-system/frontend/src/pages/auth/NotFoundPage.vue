<script setup>
import ThemeToggle from '@/components/common/ThemeToggle.vue'
</script>

<template>
  <v-main class="bg-background min-h-screen d-flex align-center justify-center pa-4 position-relative">
    <div class="position-absolute" style="top: 16px; right: 16px;">
      <ThemeToggle />
    </div>

    <v-card class="libra-card pa-8 text-center" max-width="460" width="100%">
      <v-avatar color="primary" variant="tonal" size="64" rounded="lg" class="mb-4" aria-hidden="true">
        <v-icon icon="mdi-compass-off-outline" size="32" />
      </v-avatar>
      <div class="text-overline font-weight-bold libra-muted">Error 404</div>
      <h1 class="text-h5 font-weight-semibold mt-1">Page Not Found</h1>
      <p class="text-body-2 libra-muted mt-2 mb-6">
        The page you requested does not exist or may have moved.
      </p>
      <v-btn color="primary" variant="flat" to="/login" prepend-icon="mdi-home-outline">
        Go to Sign In
      </v-btn>
    </v-card>
  </v-main>
</template>
