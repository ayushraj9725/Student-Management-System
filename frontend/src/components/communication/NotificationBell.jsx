'use client';

import React, { useState, useRef, useEffect } from 'react';
import { useRouter } from 'next/navigation';
import { Bell, CheckCheck, Inbox } from 'lucide-react';
import { useNotifications } from '../../hooks/useNotifications';
import { PRIORITY_TONES, timeAgo, label } from './communicationUi';

export default function NotificationBell({ slug }) {
  const router = useRouter();
  const [open, setOpen] = useState(false);
  const ref = useRef(null);
  const { unreadCount, items, loading, loadingMore, hasMore, error, loadItems, loadMore, markRead, markAllRead } = useNotifications(slug);

  // Fetch the next page a little before the user reaches the end so scrolling feels continuous
  const onListScroll = (e) => {
    const el = e.currentTarget;
    if (hasMore && !loadingMore && el.scrollHeight - el.scrollTop - el.clientHeight < 120) loadMore();
  };

  useEffect(() => {
    const onDown = (e) => {
      if (ref.current && !ref.current.contains(e.target)) setOpen(false);
    };
    document.addEventListener('mousedown', onDown);
    return () => document.removeEventListener('mousedown', onDown);
  }, []);

  const toggle = () => {
    const next = !open;
    setOpen(next);
    if (next) loadItems();
  };

  const openItem = (n) => {
    markRead(n.id);
    if (n.actionUrl && n.actionUrl.startsWith('/')) {
      setOpen(false);
      router.push(n.actionUrl);
    }
  };

  return (
    <div style={{ position: 'relative' }} ref={ref}>
      <button
        type="button"
        onClick={toggle}
        title="Notifications"
        aria-label={unreadCount > 0 ? `Notifications, ${unreadCount} unread` : 'Notifications'}
        aria-expanded={open}
        style={{
          position: 'relative',
          width: 38,
          height: 38,
          borderRadius: 8,
          border: '1px solid #e2e8f0',
          backgroundColor: open ? '#f8fafc' : '#ffffff',
          display: 'flex',
          alignItems: 'center',
          justifyContent: 'center',
          cursor: 'pointer',
          color: '#334155'
        }}
      >
        <Bell size={18} />
        {unreadCount > 0 && (
          <span
            style={{
              position: 'absolute',
              top: -5,
              right: -5,
              minWidth: 18,
              height: 18,
              boxSizing: 'border-box',
              padding: '0 5px',
              backgroundColor: '#4f46e5',
              color: '#ffffff',
              fontSize: 10,
              fontWeight: 700,
              borderRadius: 9999,
              display: 'flex',
              alignItems: 'center',
              justifyContent: 'center'
            }}
          >
            {unreadCount > 99 ? '99+' : unreadCount}
          </span>
        )}
      </button>

      {open && (
        <div
          style={{
            position: 'absolute',
            right: 0,
            top: 'calc(100% + 8px)',
            width: 380,
            maxWidth: 'calc(100vw - 24px)',
            backgroundColor: '#ffffff',
            border: '1px solid #e2e8f0',
            borderRadius: 12,
            boxShadow: '0 10px 25px -5px rgba(15, 23, 42, 0.12)',
            zIndex: 60,
            overflow: 'hidden'
          }}
        >
          <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', padding: '12px 16px', borderBottom: '1px solid #f1f5f9' }}>
            <span style={{ fontSize: 14, fontWeight: 700, color: '#0f172a' }}>Notifications</span>
            <button
              type="button"
              onClick={markAllRead}
              disabled={unreadCount === 0}
              style={{ display: 'flex', alignItems: 'center', gap: 4, background: 'none', border: 'none', fontSize: 12, fontWeight: 600, color: unreadCount === 0 ? '#cbd5e1' : '#4f46e5', cursor: unreadCount === 0 ? 'default' : 'pointer' }}
            >
              <CheckCheck size={14} /> Mark all read
            </button>
          </div>

          <div
            onScroll={onListScroll}
            style={{ height: 'min(420px, 60vh)', overflowY: 'auto', overscrollBehavior: 'contain', scrollBehavior: 'smooth' }}
          >
            {loading && items.length === 0 ? (
              [0, 1, 2, 3, 4].map((i) => (
                <div key={i} style={{ display: 'flex', gap: 10, padding: '14px 16px', borderBottom: '1px solid #f1f5f9' }}>
                  <span style={{ width: 8, height: 8, borderRadius: '50%', marginTop: 6, backgroundColor: '#e2e8f0' }} />
                  <span style={{ flex: 1, display: 'flex', flexDirection: 'column', gap: 8 }}>
                    <span style={{ height: 11, width: '55%', borderRadius: 4, backgroundColor: '#e2e8f0' }} />
                    <span style={{ height: 9, width: '90%', borderRadius: 4, backgroundColor: '#f1f5f9' }} />
                  </span>
                </div>
              ))
            ) : error && items.length === 0 ? (
              <div style={{ height: '100%', display: 'flex', alignItems: 'center', justifyContent: 'center', padding: 20, textAlign: 'center', fontSize: 13, color: '#b91c1c' }}>{error}</div>
            ) : items.length === 0 ? (
              <div style={{ height: '100%', display: 'flex', flexDirection: 'column', alignItems: 'center', justifyContent: 'center', color: '#94a3b8' }}>
                <Inbox size={26} />
                <div style={{ fontSize: 13, marginTop: 8 }}>You&apos;re all caught up.</div>
              </div>
            ) : (
              <>
              {items.map((n) => {
                const tone = PRIORITY_TONES[n.priority];
                return (
                  <button
                    key={n.id}
                    type="button"
                    onClick={() => openItem(n)}
                    style={{
                      display: 'flex',
                      gap: 10,
                      width: '100%',
                      textAlign: 'left',
                      padding: '12px 16px',
                      border: 'none',
                      borderBottom: '1px solid #f1f5f9',
                      backgroundColor: n.isRead ? '#ffffff' : '#f8fafc',
                      cursor: 'pointer',
                      fontFamily: 'inherit'
                    }}
                  >
                    <span style={{ width: 8, height: 8, borderRadius: '50%', marginTop: 6, flexShrink: 0, backgroundColor: n.isRead ? 'transparent' : '#4f46e5' }} />
                    <span style={{ minWidth: 0, flex: 1 }}>
                      <span style={{ display: 'flex', justifyContent: 'space-between', gap: 8 }}>
                        <span style={{ fontSize: 13, fontWeight: n.isRead ? 500 : 700, color: '#0f172a' }}>{n.title}</span>
                        <span style={{ fontSize: 11, color: '#94a3b8', whiteSpace: 'nowrap' }}>{timeAgo(n.createdAt)}</span>
                      </span>
                      <span style={{ display: 'block', fontSize: 12, color: '#64748b', marginTop: 2, lineHeight: 1.45, overflowWrap: 'anywhere' }}>{n.message}</span>
                      {n.priority && n.priority !== 'NORMAL' && tone && (
                        <span style={{ display: 'inline-block', marginTop: 6, fontSize: 10, fontWeight: 700, padding: '2px 8px', borderRadius: 9999, backgroundColor: tone.bg, color: tone.fg }}>
                          {label(n.priority)}
                        </span>
                      )}
                    </span>
                  </button>
                );
              })}
              <div style={{ padding: '12px 16px', textAlign: 'center', fontSize: 11, color: '#94a3b8', minHeight: 18 }}>
                {loadingMore ? 'Loading more…' : hasMore ? '' : 'No more notifications'}
              </div>
              </>
            )}
          </div>
        </div>
      )}
    </div>
  );
}
