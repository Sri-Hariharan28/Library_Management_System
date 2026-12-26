import { defineStore } from 'pinia'
import { ref } from 'vue'

let nextId = 1

export const useNotificationStore = defineStore('notifications', () => {
  const current = ref(null)
  const queue = ref([])
  const visible = ref(false)

  function showNext() {
    if (queue.value.length === 0) {
      current.value = null
      visible.value = false
      return
    }
    current.value = queue.value.shift()
    visible.value = true
  }

  function notify({ message, color = 'info', timeout = 4000 }) {
    queue.value.push({ id: nextId++, message, color, timeout })
    if (!visible.value) {
      showNext()
    }
  }

  function dismiss() {
    visible.value = false
    window.setTimeout(showNext, 150)
  }

  return {
    current,
    visible,
    notify,
    dismiss,
    success: (message) => notify({ message, color: 'success' }),
    error: (message) => notify({ message, color: 'error', timeout: 6000 }),
    warning: (message) => notify({ message, color: 'warning', timeout: 5000 }),
    info: (message) => notify({ message, color: 'info' }),
  }
})
