'use client';

import React, { useEffect, useMemo, useState } from 'react';
import { Send } from 'lucide-react';
import { communicationService } from '../../services/communicationService';
import { Modal, Field, Toggle, ErrorBanner, Select } from './CommonParts';
import { CATEGORIES, PRIORITIES, CATEGORY_LABELS, AUDIENCE_LABELS, inputStyle, primaryBtn, ghostBtn } from './communicationUi';

const NO_TARGET_TYPES = ['ALL_TENANT_USERS', 'ALL_TEACHERS', 'ALL_STUDENTS', 'ALL_PARENTS'];
const newKey = () => `ann-${typeof crypto !== 'undefined' && crypto.randomUUID ? crypto.randomUUID() : Date.now()}`;

export default function ComposeAnnouncementModal({ slug, onClose, onPublished }) {
  const [options, setOptions] = useState(null);
  const [loadError, setLoadError] = useState('');
  const [submitError, setSubmitError] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const [touched, setTouched] = useState(false);
  const [idempotencyKey] = useState(newKey);
  const [form, setForm] = useState({
    title: '',
    message: '',
    category: 'GENERAL',
    priority: 'NORMAL',
    audienceType: 'ALL_TENANT_USERS',
    audienceTargetIds: [],
    syncEmail: false
  });

  useEffect(() => {
    let alive = true;
    communicationService
      .getAudienceOptions(slug)
      .then((o) => alive && setOptions(o))
      .catch((e) => alive && setLoadError(e.message || 'Unable to load audience options.'));
    return () => {
      alive = false;
    };
  }, [slug]);

  const groups = options?.schoolGroups || [];
  const roles = options?.roles || [];

  const audienceTypes = useMemo(() => {
    const supported = options?.supportedTargetTypes || ['ALL_TENANT_USERS'];
    return supported.filter((t) => NO_TARGET_TYPES.includes(t) || (t === 'SCHOOL_GROUPS' && groups.length) || (t === 'ROLES' && roles.length));
  }, [options, groups.length, roles.length]);

  const targetList = form.audienceType === 'SCHOOL_GROUPS' ? groups : form.audienceType === 'ROLES' ? roles : [];
  const needsTargets = !NO_TARGET_TYPES.includes(form.audienceType);
  const set = (patch) => setForm((f) => ({ ...f, ...patch }));

  const errors = {
    title: form.title.trim().length < 3 ? 'Title must be at least 3 characters.' : form.title.length > 200 ? 'Title is too long (max 200).' : '',
    message: form.message.trim().length < 5 ? 'Message must be at least 5 characters.' : form.message.length > 5000 ? 'Message is too long (max 5000).' : '',
    targets: needsTargets && form.audienceTargetIds.length === 0 ? 'Select at least one recipient group.' : ''
  };
  const invalid = Object.values(errors).some(Boolean);

  const toggleTarget = (id) =>
    set({ audienceTargetIds: form.audienceTargetIds.includes(id) ? form.audienceTargetIds.filter((x) => x !== id) : [...form.audienceTargetIds, id] });

  const submit = async () => {
    setTouched(true);
    if (invalid || submitting) return;
    setSubmitting(true);
    setSubmitError('');
    try {
      const res = await communicationService.publishAnnouncement(slug, {
        title: form.title.trim(),
        message: form.message.trim(),
        category: form.category,
        priority: form.priority,
        audienceType: form.audienceType,
        audienceTargetIds: needsTargets ? form.audienceTargetIds : [],
        syncEmail: form.syncEmail,
        idempotencyKey
      });
      onPublished(res);
    } catch (e) {
      setSubmitError(e.message || 'Unable to publish the announcement.');
      setSubmitting(false);
    }
  };

  return (
    <Modal
      title="New announcement"
      onClose={submitting ? () => {} : onClose}
      footer={
        <>
          <button type="button" onClick={onClose} disabled={submitting} style={ghostBtn}>Cancel</button>
          <button type="button" onClick={submit} disabled={submitting || !options} style={primaryBtn(submitting || !options)}>
            <Send size={14} /> {submitting ? 'Publishing…' : 'Publish'}
          </button>
        </>
      }
    >
      <div style={{ display: 'flex', flexDirection: 'column', gap: 14 }}>
        <ErrorBanner message={loadError || submitError} />
        <Field label="Title" error={touched && errors.title}>
          <input style={inputStyle} value={form.title} maxLength={200} onChange={(e) => set({ title: e.target.value })} placeholder="e.g. Mid-term staff review meeting" />
        </Field>
        <Field label="Message" error={touched && errors.message} hint={`${form.message.length}/5000 · plain text`}>
          <textarea style={{ ...inputStyle, height: 120, padding: 12, resize: 'vertical', lineHeight: 1.5 }} value={form.message} maxLength={5000} onChange={(e) => set({ message: e.target.value })} />
        </Field>
        <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(180px, 1fr))', gap: 14 }}>
          <Field label="Category">
            <Select
              ariaLabel="Category"
              value={form.category}
              onChange={(v) => set({ category: v })}
              options={CATEGORIES.map((c) => ({ value: c, label: CATEGORY_LABELS[c] }))}
            />
          </Field>
          <Field label="Priority">
            <Select
              ariaLabel="Priority"
              value={form.priority}
              onChange={(v) => set({ priority: v })}
              options={PRIORITIES.map((p) => ({ value: p, label: p.charAt(0) + p.slice(1).toLowerCase() }))}
            />
          </Field>
        </div>
        <Field label="Send to" error={touched && errors.targets}>
          <Select
            ariaLabel="Send to"
            value={form.audienceType}
            onChange={(v) => set({ audienceType: v, audienceTargetIds: [] })}
            options={audienceTypes.map((t) => ({ value: t, label: AUDIENCE_LABELS[t] || t }))}
          />
        </Field>
        {needsTargets && (
          <div style={{ display: 'flex', flexWrap: 'wrap', gap: 8 }}>
            {targetList.map((t) => {
              const on = form.audienceTargetIds.includes(t.id);
              return (
                <button key={t.id} type="button" onClick={() => toggleTarget(t.id)} aria-pressed={on} style={{ ...ghostBtn, height: 32, backgroundColor: on ? '#f1f5f9' : '#ffffff', borderColor: on ? '#64748b' : '#e2e8f0', color: '#334155', fontWeight: on ? 600 : 500 }}>
                  {t.name}{typeof t.memberCount === 'number' ? ` (${t.memberCount})` : ''}
                </button>
              );
            })}
          </div>
        )}
        <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', gap: 12, padding: '10px 12px', borderRadius: 10, backgroundColor: '#f8fafc', border: '1px solid #f1f5f9' }}>
          <div>
            <div style={{ fontSize: 13, fontWeight: 600, color: '#0f172a' }}>Also send by email</div>
            <div style={{ fontSize: 11, color: '#64748b' }}>In-app delivery always happens. Requires email sync enabled in settings.</div>
          </div>
          <Toggle checked={form.syncEmail} onChange={(v) => set({ syncEmail: v })} ariaLabel="Also send by email" />
        </div>
      </div>
    </Modal>
  );
}
