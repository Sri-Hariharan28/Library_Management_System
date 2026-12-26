import '@mdi/font/css/materialdesignicons.css'
import 'vuetify/styles'
import { createVuetify } from 'vuetify'

export const LIBRA_LIGHT = 'libraLight'
export const LIBRA_DARK = 'libraDark'

const libraLight = {
  dark: false,
  colors: {
    primary: '#0F766E',
    'on-primary': '#FFFFFF',
    'primary-soft': '#DDF4EE',
    'on-primary-soft': '#064E46',
    'brand-chrome': '#064E46',
    'on-brand-chrome': '#FFFFFF',
    secondary: '#14532D',
    'on-secondary': '#FFFFFF',
    accent: '#E9B44C',
    'on-accent': '#064E46',
    background: '#F4F7F6',
    'on-background': '#172B28',
    surface: '#FFFFFF',
    'on-surface': '#172B28',
    'surface-variant': '#EBF2F0',
    'on-surface-variant': '#314743',
    'on-surface-muted': '#647570',
    outline: '#E2EAE7',
    success: '#15803D',
    'on-success': '#FFFFFF',
    info: '#1D4ED8',
    'on-info': '#FFFFFF',
    warning: '#B45309',
    'on-warning': '#FFFFFF',
    error: '#B91C1C',
    'on-error': '#FFFFFF',
  },
}

const libraDark = {
  dark: true,
  colors: {
    primary: '#2DD4BF',
    'on-primary': '#042F2E',
    'primary-soft': '#113C36',
    'on-primary-soft': '#CCFBF1',
    'brand-chrome': '#042F2A',
    'on-brand-chrome': '#E6F2EF',
    secondary: '#5EEAD4',
    'on-secondary': '#042F2E',
    accent: '#E9B44C',
    'on-accent': '#064E46',
    background: '#0B1413',
    'on-background': '#E6F2EF',
    surface: '#111E1C',
    'on-surface': '#E6F2EF',
    'surface-variant': '#182A27',
    'on-surface-variant': '#C4D7D2',
    'on-surface-muted': '#92A8A2',
    outline: '#233A36',
    success: '#4ADE80',
    'on-success': '#052E16',
    info: '#60A5FA',
    'on-info': '#0B1A33',
    warning: '#FBBF24',
    'on-warning': '#291700',
    error: '#F87171',
    'on-error': '#310B0B',
  },
}

const savedTheme = (() => {
  try {
    const stored = window.localStorage.getItem('libra-theme')
    return stored === LIBRA_DARK || stored === LIBRA_LIGHT ? stored : LIBRA_LIGHT
  } catch {
    return LIBRA_LIGHT
  }
})()

export default createVuetify({
  theme: {
    defaultTheme: savedTheme,
    themes: {
      [LIBRA_LIGHT]: libraLight,
      [LIBRA_DARK]: libraDark,
    },
  },
  icons: {
    defaultSet: 'mdi',
  },
  defaults: {
    VCard: {
      elevation: 0,
      rounded: 'lg',
    },
    VBtn: {
      rounded: 'md',
      elevation: 0,
      class: 'text-none font-weight-medium',
    },
    VTextField: {
      variant: 'outlined',
      density: 'comfortable',
      color: 'primary',
      hideDetails: 'auto',
    },
    VSelect: {
      variant: 'outlined',
      density: 'comfortable',
      color: 'primary',
      hideDetails: 'auto',
    },
    VTextarea: {
      variant: 'outlined',
      density: 'comfortable',
      color: 'primary',
      hideDetails: 'auto',
    },
    VChip: {
      size: 'small',
      class: 'font-weight-medium',
    },
    VDialog: {
      maxWidth: 560,
    },
  },
})
