import { defineStore } from 'pinia'
import { computed, ref } from 'vue'
import { LIBRA_DARK, LIBRA_LIGHT } from '@/plugins/vuetify'

const STORAGE_KEY = 'libra-theme'

function readPersistedTheme() {
  try {
    const stored = window.localStorage.getItem(STORAGE_KEY)
    return stored === LIBRA_DARK || stored === LIBRA_LIGHT ? stored : LIBRA_LIGHT
  } catch {
    return LIBRA_LIGHT
  }
}

export const useThemeStore = defineStore('theme', () => {
  const themeName = ref(readPersistedTheme())
  const isDark = computed(() => themeName.value === LIBRA_DARK)

  function setTheme(name, vuetifyTheme) {
    const next = name === LIBRA_DARK ? LIBRA_DARK : LIBRA_LIGHT
    themeName.value = next
    if (vuetifyTheme?.global?.name) {
      vuetifyTheme.global.name.value = next
    }
    try {
      window.localStorage.setItem(STORAGE_KEY, next)
    } catch {
      // Storage unavailable (private mode or restricted context)
    }
  }

  function toggleTheme(vuetifyTheme) {
    setTheme(isDark.value ? LIBRA_LIGHT : LIBRA_DARK, vuetifyTheme)
  }

  return {
    themeName,
    isDark,
    setTheme,
    toggleTheme,
  }
})
