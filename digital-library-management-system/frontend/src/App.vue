<script setup>
import AppSnackbar from '@/components/common/AppSnackbar.vue'
</script>

<template>
  <v-app>
    <router-view />
    <AppSnackbar />
  </v-app>
</template>
