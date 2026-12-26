<script setup>
import { useTheme } from 'vuetify'
import { useThemeStore } from '@/stores/theme'

const vuetifyTheme = useTheme()
const themeStore = useThemeStore()

function onToggle() {
  themeStore.toggleTheme(vuetifyTheme)
}
</script>

<template>
  <v-btn
    icon
    variant="text"
    size="small"
    class="libra-touch-target"
    :aria-label="themeStore.isDark ? 'Switch to light theme' : 'Switch to dark theme'"
    :title="themeStore.isDark ? 'Switch to light theme' : 'Switch to dark theme'"
    @click="onToggle"
  >
    <v-icon :icon="themeStore.isDark ? 'mdi-weather-sunny' : 'mdi-weather-night'" />
  </v-btn>
</template>
