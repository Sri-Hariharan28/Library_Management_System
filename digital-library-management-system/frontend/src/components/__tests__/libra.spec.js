import { describe, expect, it, beforeEach } from 'vitest'
import { mount } from '@vue/test-utils'
import { createPinia, setActivePinia } from 'pinia'
import { createVuetify } from 'vuetify'
import * as components from 'vuetify/components'
import * as directives from 'vuetify/directives'
import StatusBadge from '@/components/common/StatusBadge.vue'
import StatCard from '@/components/common/StatCard.vue'
import PaginationBar from '@/components/common/PaginationBar.vue'
import BookCard from '@/components/books/BookCard.vue'
import { useThemeStore } from '@/stores/theme'
import { dashboardRouteForRole, ROLES, useAuthStore } from '@/stores/auth'

if (!globalThis.ResizeObserver) {
  globalThis.ResizeObserver = class {
    observe() {}
    unobserve() {}
    disconnect() {}
  }
}

const vuetify = createVuetify({ components, directives })

function createMemoryStorage() {
  const store = new Map()
  return {
    getItem: (k) => (store.has(k) ? store.get(k) : null),
    setItem: (k, v) => store.set(k, String(v)),
    removeItem: (k) => store.delete(k),
    clear: () => store.clear(),
  }
}

describe('LIBRA Phase 10 Frontend Unit Tests', () => {
  beforeEach(() => {
    setActivePinia(createPinia())
    const storage = createMemoryStorage()
    Object.defineProperty(window, 'localStorage', { value: storage, configurable: true, writable: true })
  })

  it('StatusBadge renders semantic labels for copy, reservation, and payment states', () => {
    const w1 = mount(StatusBadge, { props: { status: 'available' }, global: { plugins: [vuetify] } })
    expect(w1.text()).toContain('Available')

    const w2 = mount(StatusBadge, { props: { status: 'held' }, global: { plugins: [vuetify] } })
    expect(w2.text()).toContain('Held (2-day)')

    const w3 = mount(StatusBadge, { props: { status: 'pending' }, global: { plugins: [vuetify] } })
    expect(w3.text()).toContain('Pending')

    const w4 = mount(StatusBadge, { props: { status: 'lost' }, global: { plugins: [vuetify] } })
    expect(w4.text()).toContain('Lost')

    const w5 = mount(StatusBadge, { props: { status: 'retired' }, global: { plugins: [vuetify] } })
    expect(w5.text()).toContain('Retired')
  })

  it('StatCard displays label, tabular value, and helper text', () => {
    const w = mount(StatCard, {
      props: { label: 'Outstanding Fines', value: '₹100.00', helper: 'Does not exceed limit' },
      global: { plugins: [vuetify] },
    })
    expect(w.text()).toContain('Outstanding Fines')
    expect(w.text()).toContain('₹100.00')
    expect(w.text()).toContain('Does not exceed limit')
  })

  it('PaginationBar calculates correct 10-per-page ranges', () => {
    const w = mount(PaginationBar, {
      props: { page: 1, totalPages: 10, totalElements: 100, size: 10 },
      global: { plugins: [vuetify] },
    })
    expect(w.text()).toContain('11–20')
    expect(w.text()).toContain('100')
  })

  it('BookCard displays title, author, availability, and emits select', async () => {
    const book = {
      id: 1,
      title: 'Introduction to Algorithms',
      authors: [{ name: 'Thomas H. Cormen' }],
      availableCopies: 3,
      totalCopies: 4,
      shelfLocation: 'CS-A1-01',
    }
    const w = mount(BookCard, { props: { book }, global: { plugins: [vuetify] } })
    expect(w.text()).toContain('Introduction to Algorithms')
    expect(w.text()).toContain('Thomas H. Cormen')
    expect(w.text()).toContain('3 Available')
    await w.find('article').trigger('click')
    expect(w.emitted('select')).toBeTruthy()
  })

  it('BookCard renders Borrow Now, Reserve, and Already Borrowed actions accurately', async () => {
    const availBook = { id: 10, title: 'Clean Code', authors: [{ name: 'Robert C. Martin' }], availableCopies: 2, totalCopies: 2 }
    const wb = mount(BookCard, { props: { book: availBook, showActions: true, canBorrow: true }, global: { plugins: [vuetify] } })
    expect(wb.text()).toContain('Borrow Now')
    await wb.find('button').trigger('click')
    expect(wb.emitted('borrow')).toBeTruthy()

    const unavailBook = { id: 11, title: 'Compiler Design', authors: [{ name: 'Aho' }], availableCopies: 0, totalCopies: 1 }
    const wr = mount(BookCard, { props: { book: unavailBook, showActions: true }, global: { plugins: [vuetify] } })
    expect(wr.text()).toContain('Reserve')
    await wr.find('button').trigger('click')
    expect(wr.emitted('reserve')).toBeTruthy()

    const borrowed = mount(BookCard, { props: { book: availBook, showActions: true, alreadyBorrowed: true }, global: { plugins: [vuetify] } })
    expect(borrowed.text()).toContain('Already Borrowed')
  })

  it('Theme store defaults to libraLight and persists toggle to localStorage', () => {
    const store = useThemeStore()
    expect(store.isDark).toBe(false)
    store.toggleTheme()
    expect(store.isDark).toBe(true)
    expect(window.localStorage.getItem('libra-theme')).toBe('libraDark')
  })

  it('Auth store starts unauthenticated and maps dashboard routes by role', () => {
    const auth = useAuthStore()
    expect(auth.isAuthenticated).toBe(false)
    expect(dashboardRouteForRole(ROLES.MEMBER)).toBe('/member/dashboard')
    expect(dashboardRouteForRole(ROLES.LIBRARIAN)).toBe('/librarian/dashboard')
    expect(dashboardRouteForRole(ROLES.ADMIN)).toBe('/admin/dashboard')
  })
})
