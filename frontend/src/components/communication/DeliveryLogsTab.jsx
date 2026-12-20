'use client';

import React, { useCallback, useEffect, useState } from 'react';
import { MailCheck } from 'lucide-react';
import { communicationService } from '../../services/communicationService';
import { Badge, EmptyState, ErrorBanner, Pager } from './CommonParts';
import { card, inputStyle, STATUS_TONES, formatDateTime, label } from './communicationUi';

const STATUSES = ['QUEUED', 'SENT', 'FAILED', 'SKIPPED'];
const SOURCES = ['ANNOUNCEMENT', 'SYSTEM_EVENT'];

export default function DeliveryLogsTab({ slug }) {
  const [filters, setFilters] = useState({ status: '', sourceType: '' });
  const [page, setPage] = useState(0);
  const [data, setData] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const load = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      setData(await communicationService.listDeliveryLogs(slug, { ...filters, page, size: 20 }));
    } catch (e) {
      setError(e.message || 'Unable to load delivery logs.');
    } finally {
      setLoading(false);
    }
  }, [slug, filters, page]);

  useEffect(() => { load(); }, [load]);

  const setFilter = (patch) => { setFilters((f) => ({ ...f, ...patch })); setPage(0); };
  const rows = data?.content || [];
  const th = { textAlign: 'left', padding: '10px 14px', fontSize: 11, fontWeight: 700, color: '#64748b', textTransform: 'uppercase', letterSpacing: '0.04em', backgroundColor: '#f8fafc', whiteSpace: 'nowrap' };
  const td = { padding: '11px 14px', fontSize: 13, color: '#334155', borderTop: '1px solid #f1f5f9', verticalAlign: 'top' };

  return (
    <div style={{ display: 'flex', flexDirection: 'column', gap: 14 }}>
      <div style={{ display: 'flex', gap: 10, flexWrap: 'wrap' }}>
        <select style={{ ...inputStyle, flex: '1 1 150px', width: 'auto', maxWidth: 220 }} value={filters.status} onChange={(e) => setFilter({ status: e.target.value })} aria-label="Status">
          <option value="">All statuses</option>
          {STATUSES.map((s) => <option key={s} value={s}>{label(s)}</option>)}
        </select>
        <select style={{ ...inputStyle, flex: '1 1 150px', width: 'auto', maxWidth: 220 }} value={filters.sourceType} onChange={(e) => setFilter({ sourceType: e.target.value })} aria-label="Source">
          <option value="">All sources</option>
          {SOURCES.map((s) => <option key={s} value={s}>{label(s)}</option>)}
        </select>
      </div>
      <ErrorBanner message={error} onRetry={load} />
      <div style={{ ...card, overflow: 'hidden' }}>
        {loading && !data ? (
          <div style={{ padding: 32, textAlign: 'center', fontSize: 13, color: '#64748b' }}>Loading delivery logs…</div>
        ) : rows.length === 0 ? (
          <EmptyState icon={MailCheck} title="No delivery records" text="External (email) deliveries will be listed here with their outcome." />
        ) : (
          <div style={{ overflowX: 'auto' }}>
            <table style={{ width: '100%', minWidth: 720, borderCollapse: 'collapse' }}>
              <thead>
                <tr>{['Recipient', 'Source', 'Channel', 'Status', 'Attempts', 'Sent at', 'Details'].map((h) => <th key={h} style={th}>{h}</th>)}</tr>
              </thead>
              <tbody>
                {rows.map((r) => (
                  <tr key={r.id}>
                    <td style={{ ...td, overflowWrap: 'anywhere' }}>{r.recipientAddress || `User #${r.recipientUserId}`}</td>
                    <td style={td}>{label(r.eventCode || r.sourceType)}{r.sourceType === 'ANNOUNCEMENT' && r.sourceId ? ` #${r.sourceId}` : ''}</td>
                    <td style={td}>{label(r.channel)}</td>
                    <td style={td}><Badge tone={STATUS_TONES[r.status]}>{label(r.status)}</Badge></td>
                    <td style={td}>{r.attemptCount}</td>
                    <td style={{ ...td, whiteSpace: 'nowrap' }}>{formatDateTime(r.sentAt)}</td>
                    <td style={{ ...td, color: r.errorMessage ? '#b91c1c' : '#94a3b8', overflowWrap: 'anywhere', maxWidth: 260 }}>{r.errorMessage || r.providerName || '—'}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
        <Pager page={data?.page ?? 0} totalPages={data?.totalPages} onChange={setPage} />
      </div>
    </div>
  );
}
