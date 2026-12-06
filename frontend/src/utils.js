const inr = new Intl.NumberFormat('en-IN', { style: 'currency', currency: 'INR', maximumFractionDigits: 2 });
export const formatAmount = (n) => inr.format(Number(n || 0));

export const formatDate = (iso) =>
  iso ? new Date(iso).toLocaleString('en-IN', { day: '2-digit', month: 'short', year: 'numeric', hour: '2-digit', minute: '2-digit' }) : '—';

/** Client-side mirror of the backend amount rules. Returns an error string or ''. */
export function validateAmount(value) {
  if (value === '' || value == null) return 'Fee amount is required';
  if (!/^\d+(\.\d{1,2})?$/.test(String(value).trim())) return 'Enter a positive number with at most 2 decimal places';
  const n = Number(value);
  if (n <= 0) return 'Fee amount must be greater than 0';
  if (n > 1000000) return 'Fee amount cannot exceed ₹10,00,000';
  return '';
}

export function validateDescription(value) {
  if (!value || !value.trim()) return 'Fee description is required';
  if (value.trim().length > 150) return 'Description must be at most 150 characters';
  return '';
}

export const CATEGORY_BADGE = {
  TUITION: 'primary', HOSTEL: 'info', MESS: 'warning', LIBRARY: 'secondary',
  EXAMINATION: 'danger', LABORATORY: 'success', TRANSPORT: 'dark', MISCELLANEOUS: 'light',
};
