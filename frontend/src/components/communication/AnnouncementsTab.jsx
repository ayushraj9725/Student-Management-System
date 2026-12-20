'use client';

import React, { useCallback, useEffect, useState } from 'react';
import { Megaphone, Plus, Search } from 'lucide-react';
import { communicationService } from '../../services/communicationService';
import { Badge, EmptyState, ErrorBanner, Modal, Pager } from './CommonParts';
import ComposeAnnouncementModal from './ComposeAnnouncementModal';
import {
  CATEGORIES, CATEGORY_LABELS, PRIORITIES, PRIORITY_TONES, STATUS_TONES, AUDIENCE_LABELS,
  card, inputStyle, primaryBtn, formatDateTime, label
} from './communicationUi';

function DetailModal({ slug, id, onClose }) {
  const [data, setData] = useState(null);
  const [error, setError] = useState('');

  useEffect(() => {
    let alive = true;
    communicationService.getAnnouncement(slug, id)
      .then((d) => alive && setData(d))
      .catch((e) => alive && setError(e.message || 'Unable to load announcement.'));
    return () => { alive = false; };
  }, [slug, id]);

  const s = data?.deliverySummary;
  const stat = (name, value) => (
    <div style={{ flex: '1 1 110px', padding: '10px 12px', borderRadius: 10, backgroundColor: '#f8fafc', border: '1px solid #f1f5f9' }}>
      <div style={{ fontSize: 18, fontWeight: 700, color: '#0f172a' }}>{value}</div>
      <div style={{ fontSize: 11, color: '#64748b' }}>{name}</div>
    </div>
  );

  return (
    <Modal title="Announcement details" onClose={onClose}>
      {error ? <ErrorBanner message={error} /> : !data ? (
        <div style={{ color: '#64748b', fontSize: 13 }}>Loading…</div>
      ) : (
        <div style={{ display: 'flex', flexDirection: 'column', gap: 14 }}>
          <div>
            <h4 style={{ margin: 0, fontSize: 16, color: '#0f172a', overflowWrap: 'anywhere' }}>{data.title}</h4>
            <div style={{ display: 'flex', gap: 6, flexWrap: 'wrap', marginTop: 8 }}>
              <Badge tone={STATUS_TONES[data.status]}>{label(data.status)}</Badge>
              <Badge tone={PRIORITY_TONES[data.priority]}>{label(data.priority)}</Badge>
              <Badge>{CATEGORY_LABELS[data.category] || label(data.category)}</Badge>
            </div>
          </div>
          <p style={{ margin: 0, fontSize: 13, color: '#334155', lineHeight: 1.6, whiteSpace: 'pre-wrap', overflowWrap: 'anywhere' }}>{data.message}</p>
          <div style={{ fontSize: 12, color: '#64748b' }}>
            Audience: <strong>{AUDIENCE_LABELS[data.audienceType] || label(data.audienceType)}</strong> · Channels: {(data.channels || []).map(label).join(', ') || '—'} · Published {formatDateTime(data.publishedAt)}
          </div>
          <div style={{ display: 'flex', flexWrap: 'wrap', gap: 10 }}>
            {stat('Recipients', data.totalRecipients)}
            {s && stat('In-app delivered', s.inAppDelivered)}
            {s && (data.channels || []).includes('EMAIL') && (
              <>
                {stat('Email queued', s.emailQueued)}
                {stat('Email sent', s.emailSent)}
                {stat('Email failed', s.emailFailed)}
                {stat('Email skipped', s.emailSkipped)}
              </>
            )}
          </div>
          {data.status === 'PROCESSING' && <div style={{ fontSize: 12, color: '#0369a1' }}>Delivery is still in progress. Reopen this window to see updated counts.</div>}
        </div>
      )}
    </Modal>
  );
}

export default function AnnouncementsTab({ slug, canBroadcast, onToast }) {
  const [page, setPage] = useState(0);
  const [filters, setFilters] = useState({ search: '', category: '', priority: '' });
  const [query, setQuery] = useState({ search: '', category: '', priority: '' });
  const [data, setData] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [composing, setComposing] = useState(false);
  const [detailId, setDetailId] = useState(null);

  useEffect(() => {
    const t = setTimeout(() => { setQuery(filters); setPage(0); }, 350);
    return () => clearTimeout(t);
  }, [filters]);

  const load = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      setData(await communicationService.listAnnouncements(slug, { ...query, page, size: 15 }));
    } catch (e) {
      setError(e.message || 'Unable to load announcements.');
    } finally {
      setLoading(false);
    }
  }, [slug, query, page]);

  useEffect(() => { load(); }, [load]);

  const rows = data?.content || [];
  const setFilter = (patch) => setFilters((f) => ({ ...f, ...patch }));

  return (
    <div style={{ display: 'flex', flexDirection: 'column', gap: 14 }}>
      <div style={{ display: 'flex', gap: 10, flexWrap: 'wrap', alignItems: 'center' }}>
        <div style={{ position: 'relative', flex: '1 1 220px' }}>
          <Search size={14} color="#94a3b8" style={{ position: 'absolute', left: 12, top: 12 }} />
          <input style={{ ...inputStyle, paddingLeft: 34 }} placeholder="Search by title" value={filters.search} onChange={(e) => setFilter({ search: e.target.value })} />
        </div>
        <select style={{ ...inputStyle, flex: '1 1 140px', width: 'auto' }} value={filters.category} onChange={(e) => setFilter({ category: e.target.value })} aria-label="Category">
          <option value="">All categories</option>
          {CATEGORIES.map((c) => <option key={c} value={c}>{CATEGORY_LABELS[c]}</option>)}
        </select>
        <select style={{ ...inputStyle, flex: '1 1 140px', width: 'auto' }} value={filters.priority} onChange={(e) => setFilter({ priority: e.target.value })} aria-label="Priority">
          <option value="">All priorities</option>
          {PRIORITIES.map((p) => <option key={p} value={p}>{label(p)}</option>)}
        </select>
        {canBroadcast && (
          <button type="button" style={primaryBtn()} onClick={() => setComposing(true)}><Plus size={15} /> New announcement</button>
        )}
      </div>

      <ErrorBanner message={error} onRetry={load} />

      <div style={{ ...card, overflow: 'hidden' }}>
        {loading && !data ? (
          <div style={{ padding: 32, textAlign: 'center', fontSize: 13, color: '#64748b' }}>Loading announcements…</div>
        ) : rows.length === 0 ? (
          <EmptyState icon={Megaphone} title="No announcements yet" text={canBroadcast ? 'Publish your first circular with “New announcement”.' : 'Circulars published by your school will appear here.'} />
        ) : (
          rows.map((a) => (
            <button key={a.id} type="button" onClick={() => setDetailId(a.id)} style={{ display: 'flex', width: '100%', textAlign: 'left', gap: 12, alignItems: 'center', justifyContent: 'space-between', flexWrap: 'wrap', padding: '14px 18px', border: 'none', borderBottom: '1px solid #f1f5f9', backgroundColor: '#ffffff', cursor: 'pointer', fontFamily: 'inherit' }}>
              <span style={{ minWidth: 0, flex: '1 1 260px' }}>
                <span style={{ display: 'block', fontSize: 14, fontWeight: 600, color: '#0f172a', overflowWrap: 'anywhere' }}>{a.title}</span>
                <span style={{ display: 'block', fontSize: 12, color: '#64748b', marginTop: 3 }}>
                  {AUDIENCE_LABELS[a.audienceType] || label(a.audienceType)} · {a.totalRecipients} recipients · {formatDateTime(a.publishedAt)}
                </span>
              </span>
              <span style={{ display: 'flex', gap: 6, flexWrap: 'wrap' }}>
                <Badge>{CATEGORY_LABELS[a.category] || label(a.category)}</Badge>
                <Badge tone={PRIORITY_TONES[a.priority]}>{label(a.priority)}</Badge>
                {(a.channels || []).includes('EMAIL') && <Badge tone={{ bg: '#eef2ff', fg: '#4338ca' }}>Email</Badge>}
              </span>
            </button>
          ))
        )}
        <Pager page={data?.page ?? 0} totalPages={data?.totalPages} onChange={setPage} />
      </div>

      {composing && (
        <ComposeAnnouncementModal
          slug={slug}
          onClose={() => setComposing(false)}
          onPublished={() => {
            setComposing(false);
            onToast('Announcement accepted. Delivery is in progress.');
            setPage(0);
            load();
          }}
        />
      )}
      {detailId && <DetailModal slug={slug} id={detailId} onClose={() => setDetailId(null)} />}
    </div>
  );
}
