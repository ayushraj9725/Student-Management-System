import { apiRequest, getActiveTenantSlug } from './apiClient';

function resolveSlug(slug) {
  const resolved = slug || getActiveTenantSlug();
  if (!resolved) {
    throw new Error('Tenant context is required for this action. Please select an active school.');
  }
  return encodeURIComponent(resolved);
}

function toQuery(params = {}) {
  const query = new URLSearchParams();
  Object.entries(params).forEach(([key, value]) => {
    if (value !== undefined && value !== null && value !== '') query.append(key, String(value));
  });
  const qs = query.toString();
  return qs ? `?${qs}` : '';
}

const json = (method, body) => ({ method, body: JSON.stringify(body) });

export const communicationService = {
  // ---- Tier 1: personal notification inbox (bell) ----
  getUnreadCount(slug) {
    return apiRequest(`/${resolveSlug(slug)}/notifications/unread-count`, {}, true);
  },

  listNotifications(slug, params = {}) {
    return apiRequest(`/${resolveSlug(slug)}/notifications${toQuery(params)}`, {}, true);
  },

  markRead(slug, id) {
    return apiRequest(`/${resolveSlug(slug)}/notifications/${id}/read`, { method: 'PATCH' }, true);
  },

  markAllRead(slug) {
    return apiRequest(`/${resolveSlug(slug)}/notifications/read-all`, { method: 'PATCH' }, true);
  },

  // ---- Tier 2: announcements ----
  listAnnouncements(slug, params = {}) {
    return apiRequest(`/${resolveSlug(slug)}/communication/announcements${toQuery(params)}`, {}, true);
  },

  getAnnouncement(slug, id) {
    return apiRequest(`/${resolveSlug(slug)}/communication/announcements/${id}`, {}, true);
  },

  getAudienceOptions(slug) {
    return apiRequest(`/${resolveSlug(slug)}/communication/audience-options`, {}, true);
  },

  publishAnnouncement(slug, payload) {
    return apiRequest(`/${resolveSlug(slug)}/communication/announcements`, json('POST', payload), true);
  },

  // ---- Tier 2: governance ----
  getSettings(slug) {
    return apiRequest(`/${resolveSlug(slug)}/communication/settings`, {}, true);
  },

  updateSettings(slug, payload) {
    return apiRequest(`/${resolveSlug(slug)}/communication/settings`, json('PUT', payload), true);
  },

  listEventRules(slug) {
    return apiRequest(`/${resolveSlug(slug)}/communication/event-rules`, {}, true);
  },

  updateEventRule(slug, eventCode, payload) {
    return apiRequest(
      `/${resolveSlug(slug)}/communication/event-rules/${encodeURIComponent(eventCode)}`,
      json('PUT', payload),
      true
    );
  },

  listTemplates(slug, params = {}) {
    return apiRequest(`/${resolveSlug(slug)}/communication/templates${toQuery(params)}`, {}, true);
  },

  upsertTemplate(slug, templateKey, channel, payload) {
    return apiRequest(
      `/${resolveSlug(slug)}/communication/templates/${encodeURIComponent(templateKey)}/${encodeURIComponent(channel)}`,
      json('PUT', payload),
      true
    );
  },

  listDeliveryLogs(slug, params = {}) {
    return apiRequest(`/${resolveSlug(slug)}/communication/delivery-logs${toQuery(params)}`, {}, true);
  }
};
