/**
 * Turns a backend enum or code value into readable Sentence case for the UI,
 * for example PENDING_APPROVAL becomes "Pending approval". The UI never shows ALL CAPS.
 */
export function formatLabel(value) {
  const text = String(value ?? '').replace(/[_-]+/g, ' ').trim().toLowerCase();
  return text.charAt(0).toUpperCase() + text.slice(1);
}
