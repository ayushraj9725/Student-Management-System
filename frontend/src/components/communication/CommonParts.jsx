'use client';

import React, { useEffect } from 'react';
import { X } from 'lucide-react';
import SmoothDropdown from '../common/SmoothDropdown';
import { card, ghostBtn, dropdownButtonStyle } from './communicationUi';

/** Form-sized wrapper around the shared SmoothDropdown (replaces native <select>). */
export function Select({ value, options, onChange, ariaLabel, placeholder, wrapperStyle }) {
  return (
    <div style={{ minWidth: 0, ...wrapperStyle }}>
      <SmoothDropdown
        fullWidth
        minWidth={0}
        value={value}
        options={options}
        onChange={onChange}
        ariaLabel={ariaLabel}
        placeholder={placeholder}
        buttonStyle={dropdownButtonStyle}
      />
    </div>
  );
}

export function Badge({ tone, children }) {
  const t = tone || { bg: '#f1f5f9', fg: '#475569' };
  return (
    <span style={{ display: 'inline-block', fontSize: 11, fontWeight: 700, padding: '2px 9px', borderRadius: 9999, backgroundColor: t.bg, color: t.fg, whiteSpace: 'nowrap' }}>
      {children}
    </span>
  );
}

export function Field({ label, hint, error, children }) {
  return (
    <div style={{ display: 'flex', flexDirection: 'column', gap: 6 }}>
      <label style={{ fontSize: 12, fontWeight: 600, color: '#334155' }}>{label}</label>
      {children}
      {error ? (
        <span style={{ fontSize: 11, color: '#b91c1c' }}>{error}</span>
      ) : hint ? (
        <span style={{ fontSize: 11, color: '#94a3b8' }}>{hint}</span>
      ) : null}
    </div>
  );
}

export function Toggle({ checked, onChange, disabled, ariaLabel }) {
  return (
    <button
      type="button"
      role="switch"
      aria-checked={checked}
      aria-label={ariaLabel}
      disabled={disabled}
      onClick={() => onChange(!checked)}
      style={{
        width: 40,
        height: 22,
        borderRadius: 9999,
        border: 'none',
        padding: 2,
        flexShrink: 0,
        backgroundColor: checked ? '#4f46e5' : '#cbd5e1',
        opacity: disabled ? 0.55 : 1,
        cursor: disabled ? 'not-allowed' : 'pointer',
        display: 'flex',
        justifyContent: checked ? 'flex-end' : 'flex-start',
        transition: 'background-color 0.15s ease'
      }}
    >
      <span style={{ width: 18, height: 18, borderRadius: '50%', backgroundColor: '#ffffff' }} />
    </button>
  );
}

export function Modal({ title, onClose, children, footer, width = 620 }) {
  useEffect(() => {
    const onKey = (e) => e.key === 'Escape' && onClose();
    document.addEventListener('keydown', onKey);
    return () => document.removeEventListener('keydown', onKey);
  }, [onClose]);

  return (
    <div
      onMouseDown={(e) => e.target === e.currentTarget && onClose()}
      style={{ position: 'fixed', inset: 0, zIndex: 80, backgroundColor: 'rgba(15, 23, 42, 0.45)', display: 'flex', alignItems: 'center', justifyContent: 'center', padding: 12 }}
    >
      <div role="dialog" aria-modal="true" aria-label={title} style={{ ...card, width, maxWidth: '100%', maxHeight: '92vh', display: 'flex', flexDirection: 'column', boxShadow: '0 20px 40px -12px rgba(15, 23, 42, 0.3)' }}>
        <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', padding: '14px 18px', borderBottom: '1px solid #f1f5f9' }}>
          <h3 style={{ margin: 0, fontSize: 15, fontWeight: 700, color: '#0f172a' }}>{title}</h3>
          <button type="button" onClick={onClose} aria-label="Close" style={{ ...ghostBtn, width: 32, height: 32, padding: 0 }}>
            <X size={15} />
          </button>
        </div>
        <div style={{ padding: 18, overflowY: 'auto', flex: 1 }}>{children}</div>
        {footer && <div style={{ padding: '12px 18px', borderTop: '1px solid #f1f5f9', display: 'flex', gap: 10, justifyContent: 'flex-end', flexWrap: 'wrap' }}>{footer}</div>}
      </div>
    </div>
  );
}

export function EmptyState({ icon: Icon, title, text }) {
  return (
    <div style={{ padding: '44px 20px', textAlign: 'center', color: '#94a3b8' }}>
      {Icon && <Icon size={30} />}
      <div style={{ fontSize: 14, fontWeight: 600, color: '#334155', marginTop: 10 }}>{title}</div>
      {text && <div style={{ fontSize: 12, marginTop: 4 }}>{text}</div>}
    </div>
  );
}

export function ErrorBanner({ message, onRetry }) {
  if (!message) return null;
  return (
    <div style={{ backgroundColor: '#fef2f2', border: '1px solid #fecaca', borderRadius: 10, padding: '10px 14px', color: '#b91c1c', fontSize: 13, display: 'flex', gap: 12, justifyContent: 'space-between', alignItems: 'center', flexWrap: 'wrap' }}>
      <span>{message}</span>
      {onRetry && (
        <button type="button" onClick={onRetry} style={{ ...ghostBtn, height: 30, color: '#b91c1c', borderColor: '#fecaca' }}>
          Retry
        </button>
      )}
    </div>
  );
}

export function Pager({ page, totalPages, onChange }) {
  if (!totalPages || totalPages <= 1) return null;
  return (
    <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'flex-end', gap: 10, padding: '12px 16px', borderTop: '1px solid #f1f5f9', fontSize: 12, color: '#64748b' }}>
      <button type="button" disabled={page <= 0} onClick={() => onChange(page - 1)} style={{ ...ghostBtn, height: 30, opacity: page <= 0 ? 0.5 : 1 }}>Previous</button>
      <span>Page {page + 1} of {totalPages}</span>
      <button type="button" disabled={page + 1 >= totalPages} onClick={() => onChange(page + 1)} style={{ ...ghostBtn, height: 30, opacity: page + 1 >= totalPages ? 0.5 : 1 }}>Next</button>
    </div>
  );
}
