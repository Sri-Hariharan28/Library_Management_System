<script setup>
import { useDisplay } from 'vuetify'
import { useRouter } from 'vue-router'
import { useAuthStore } from '@/stores/auth'
import libraMark from '@/assets/libra-mark.svg'

const props = defineProps({
  modelValue: {
    type: Boolean,
    default: true,
  },
  rail: {
    type: Boolean,
    default: false,
  },
  portalLabel: {
    type: String,
    required: true,
  },
  roleBadge: {
    type: String,
    default: 'PORTAL',
  },
  groups: {
    type: Array,
    required: true,
  },
})

const emit = defineEmits(['update:modelValue', 'update:rail'])
const { lgAndUp } = useDisplay()
const router = useRouter()
const authStore = useAuthStore()

function initials(name) {
  if (!name) return 'LB'
  return name
    .trim()
    .split(/\s+/)
    .slice(0, 2)
    .map((p) => p[0]?.toUpperCase() || '')
    .join('')
}

function logout() {
  authStore.clearSession()
  router.push('/login')
}
</script>

<template>
  <v-navigation-drawer
    :model-value="modelValue"
    :permanent="lgAndUp"
    :temporary="!lgAndUp"
    :rail="lgAndUp && rail"
    :width="260"
    :rail-width="76"
    class="libra-sidebar-chrome no-print"
    aria-label="Primary navigation"
    @update:model-value="(val) => emit('update:modelValue', val)"
  >
    <div class="px-4 py-4" style="border-bottom: 1px solid rgba(255, 255, 255, 0.1);">
      <div class="d-flex align-center ga-3">
        <img :src="libraMark" alt="LIBRA" width="38" height="38" class="flex-shrink-0" />
        <div v-if="!(lgAndUp && rail)" class="overflow-hidden">
          <div class="text-subtitle-1 font-weight-bold text-white" style="line-height: 1.1; letter-spacing: 0.05em;">
            LIBRA
          </div>
          <div class="text-caption text-truncate" style="color: rgba(255, 255, 255, 0.72);">
            {{ portalLabel }}
          </div>
        </div>
      </div>

      <div v-if="!(lgAndUp && rail)" class="mt-3">
        <span
          class="d-inline-block px-2 py-1 rounded text-caption font-weight-semibold text-uppercase"
          style="background: rgba(221, 244, 238, 0.16); color: #DDF4EE; letter-spacing: 0.06em; font-size: 10px !important;"
        >
          {{ roleBadge }}
        </span>
      </div>
    </div>

    <div class="py-3">
      <template v-for="(group, gi) in groups" :key="group.title || gi">
        <div
          v-if="group.title && !(lgAndUp && rail)"
          class="px-4 pt-3 pb-1 text-caption text-uppercase font-weight-semibold"
          style="color: rgba(255, 255, 255, 0.55); letter-spacing: 0.06em; font-size: 11px !important;"
        >
          {{ group.title }}
        </div>

        <v-list density="compact" nav class="px-3 py-0 bg-transparent">
          <v-list-item
            v-for="item in group.items"
            :key="item.to"
            :to="item.to"
            :prepend-icon="item.icon"
            :title="item.label"
            rounded="lg"
            active-class="libra-nav-active"
            class="libra-nav-item mb-1"
            @click="!lgAndUp && emit('update:modelValue', false)"
          >
            <template v-if="item.badge && !(lgAndUp && rail)" #append>
              <v-chip size="x-small" color="accent" variant="flat" class="tabular-nums">
                {{ item.badge }}
              </v-chip>
            </template>
          </v-list-item>
        </v-list>
      </template>
    </div>

    <template #append>
      <div class="pa-3" style="border-top: 1px solid rgba(255, 255, 255, 0.1);">
        <div v-if="!(lgAndUp && rail)" class="d-flex align-center ga-3 px-2 py-2 rounded-lg mb-2" style="background: rgba(255,255,255,0.06);">
          <v-avatar color="accent" size="34">
            <span class="text-caption font-weight-bold" style="color: #064E46;">
              {{ initials(authStore.user?.fullName) }}
            </span>
          </v-avatar>
          <div class="overflow-hidden flex-grow-1">
            <div class="text-body-2 font-weight-semibold text-white text-truncate">
              {{ authStore.user?.fullName || 'Guest Preview' }}
            </div>
            <div class="text-caption text-truncate" style="color: rgba(255,255,255,0.7);">
              {{ authStore.user?.memberType || authStore.user?.role || roleBadge }}
            </div>
          </div>
        </div>

        <v-btn
          variant="text"
          block
          :icon="lgAndUp && rail"
          class="justify-start text-white"
          style="background: rgba(255, 255, 255, 0.06);"
          aria-label="Log out"
          @click="logout"
        >
          <v-icon icon="mdi-logout" :start="!(lgAndUp && rail)" />
          <span v-if="!(lgAndUp && rail)">Logout</span>
        </v-btn>
      </div>
    </template>
  </v-navigation-drawer>
</template>
