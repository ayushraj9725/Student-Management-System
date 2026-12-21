'use client';

import { useCallback, useEffect, useRef, useState } from 'react';
import { communicationService } from '../services/communicationService';

const POLL_BASE_MS = 50000;
const POLL_JITTER_MS = 20000;
const PAGE_SIZE = 20;

/**
 * Personal notification inbox state with visibility-aware smart polling.
 * Polls the lightweight unread-count endpoint every 50-70s only while the tab is visible,
 * and loads the full feed lazily when the bell is opened.
 */
export function useNotifications(slug, enabled = true) {
  const [unreadCount, setUnreadCount] = useState(0);
  const [items, setItems] = useState([]);
  const [loading, setLoading] = useState(false);
  const [loadingMore, setLoadingMore] = useState(false);
  const [hasMore, setHasMore] = useState(false);
  const [error, setError] = useState('');
  const latestIdRef = useRef(null);
  const pageRef = useRef(0);
  const busyRef = useRef(false);
  const mountedRef = useRef(true);

  useEffect(() => {
    mountedRef.current = true;
    return () => {
      mountedRef.current = false;
    };
  }, []);

  const loadItems = useCallback(async () => {
    if (!slug || !enabled) return;
    busyRef.current = true;
    setLoading(true);
    setError('');
    try {
      const page = await communicationService.listNotifications(slug, { page: 0, size: PAGE_SIZE });
      if (!mountedRef.current) return;
      pageRef.current = 0;
      setItems(Array.isArray(page?.content) ? page.content : []);
      setHasMore(Number(page?.totalPages) > 1);
    } catch (err) {
      if (mountedRef.current) setError(err?.message || 'Unable to load notifications.');
    } finally {
      busyRef.current = false;
      if (mountedRef.current) setLoading(false);
    }
  }, [slug, enabled]);

  const loadMore = useCallback(async () => {
    if (!slug || !enabled || busyRef.current || !hasMore) return;
    busyRef.current = true;
    setLoadingMore(true);
    try {
      const next = pageRef.current + 1;
      const page = await communicationService.listNotifications(slug, { page: next, size: PAGE_SIZE });
      if (!mountedRef.current) return;
      pageRef.current = next;
      const incoming = Array.isArray(page?.content) ? page.content : [];
      // New notifications may have arrived meanwhile and shifted pages, so skip duplicates
      setItems((prev) => {
        const seen = new Set(prev.map((n) => n.id));
        return [...prev, ...incoming.filter((n) => !seen.has(n.id))];
      });
      setHasMore(next + 1 < Number(page?.totalPages));
    } catch {
      // Keep what is shown; scrolling again retries.
    } finally {
      busyRef.current = false;
      if (mountedRef.current) setLoadingMore(false);
    }
  }, [slug, enabled, hasMore]);

  const refreshCount = useCallback(async () => {
    if (!slug || !enabled) return;
    try {
      const res = await communicationService.getUnreadCount(slug);
      if (!mountedRef.current) return;
      setUnreadCount(Number(res?.unreadCount) || 0);
      latestIdRef.current = res?.latestNotificationId ?? null;
    } catch {
      // Silent: the badge is non-critical and the next poll retries.
    }
  }, [slug, enabled]);

  useEffect(() => {
    if (!slug || !enabled) {
      setUnreadCount(0);
      setItems([]);
      return undefined;
    }

    let timer = null;
    const schedule = () => {
      clearTimeout(timer);
      timer = setTimeout(async () => {
        if (document.visibilityState === 'visible') await refreshCount();
        schedule();
      }, POLL_BASE_MS + Math.random() * POLL_JITTER_MS);
    };
    const onVisible = () => {
      if (document.visibilityState === 'visible') refreshCount();
    };

    refreshCount();
    schedule();
    document.addEventListener('visibilitychange', onVisible);
    return () => {
      clearTimeout(timer);
      document.removeEventListener('visibilitychange', onVisible);
    };
  }, [slug, enabled, refreshCount]);

  const markRead = useCallback(
    async (id) => {
      const target = items.find((n) => n.id === id);
      if (!target || target.isRead) return;
      setItems((prev) => prev.map((n) => (n.id === id ? { ...n, isRead: true } : n)));
      setUnreadCount((c) => Math.max(0, c - 1));
      try {
        await communicationService.markRead(slug, id);
      } catch {
        refreshCount();
        loadItems();
      }
    },
    [items, slug, refreshCount, loadItems]
  );

  const markAllRead = useCallback(async () => {
    setItems((prev) => prev.map((n) => ({ ...n, isRead: true })));
    setUnreadCount(0);
    try {
      await communicationService.markAllRead(slug);
    } catch {
      refreshCount();
      loadItems();
    }
  }, [slug, refreshCount, loadItems]);

  return { unreadCount, items, loading, loadingMore, hasMore, error, loadItems, loadMore, refreshCount, markRead, markAllRead };
}
