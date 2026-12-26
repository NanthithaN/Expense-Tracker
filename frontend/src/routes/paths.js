/**
 * Centralized route path barrel.
 * Import PATHS constants wherever navigation or route matching is needed.
 */
export const PATHS = Object.freeze({
  LOGIN: '/login',
  REGISTER: '/register',
  DASHBOARD: '/',
  EXPENSES: '/expenses',
  EXPENSE_NEW: '/expenses/new',
  EXPENSE_EDIT: (id = ':id') => `/expenses/${id}/edit`,
  CATEGORIES: '/categories',
  RULES: '/rules',
  RULE_TEST: '/rules/test',
  SUMMARIES: '/summaries',
  SUMMARY_HISTORY: '/summaries/history',
  ADMIN_JOBS: '/admin/jobs',
  ADMIN_USERS: '/admin/users',
  NOT_FOUND: '*',
});
