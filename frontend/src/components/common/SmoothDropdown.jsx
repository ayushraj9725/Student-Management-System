
'use client';

import React, { useState, useRef, useEffect } from 'react';
import { ChevronDown, Check } from 'lucide-react';

/**
 * Smooth, accessible, and polished SaaS dropdown component.
 * Replaces native OS <select> elements with an elegant, smoothly animated floating menu.
 */
export default function SmoothDropdown({
  value,
  options = [],
  onChange,
  placeholder = 'Select option...',
  align = 'left', // 'left' | 'right'
  minWidth = 140,
  buttonStyle = {},
  menuStyle = {},
  fullWidth = false,
  menuMaxHeight = 260,
  disabled = false,
  ariaLabel
}) {
  const [isOpen, setIsOpen] = useState(false);
  const [menuPos, setMenuPos] = useState(null);
  const [activeIndex, setActiveIndex] = useState(-1);
  const containerRef = useRef(null);
  const buttonRef = useRef(null);
  const menuRef = useRef(null);

  // Normalize options to [{ value, label }]
  const normalizedOptions = options.map((opt) => {
    if (typeof opt === 'object' && opt !== null) {
      return {
        value: opt.value ?? opt.id ?? '',
        label: opt.label ?? opt.name ?? String(opt.value ?? '')
      };
    }
    return { value: opt, label: String(opt) };
  });

  const selectedOption = normalizedOptions.find((opt) => opt.value === value);
  const displayLabel = selectedOption ? selectedOption.label : placeholder;

  const selectedIndex = normalizedOptions.findIndex((opt) => opt.value === value);

  // Fixed positioning keeps the menu from being clipped by popups / scrolling cards, and it
  // flips upward with a reduced height when there is not enough room below.
  const openMenu = () => {
    if (disabled || !buttonRef.current) return;
    const r = buttonRef.current.getBoundingClientRect();
    const below = window.innerHeight - r.bottom - 12;
    const above = r.top - 12;
    const flip = below < 180 && above > below;
    const maxHeight = Math.max(120, Math.min(menuMaxHeight, flip ? above : below));
    setMenuPos({
      ...(flip ? { bottom: window.innerHeight - r.top + 4 } : { top: r.bottom + 4 }),
      ...(align === 'right' ? { right: Math.max(8, window.innerWidth - r.right) } : { left: Math.max(8, r.left) }),
      minWidth: r.width,
      maxHeight
    });
    setActiveIndex(selectedIndex);
    setIsOpen(true);
  };

  const choose = (option) => {
    if (typeof onChange === 'function') onChange(option.value);
    setIsOpen(false);
    buttonRef.current?.focus();
  };

  const handleTriggerKeyDown = (event) => {
    if (disabled) return;
    const last = normalizedOptions.length - 1;
    if (!isOpen) {
      if (['ArrowDown', 'ArrowUp', 'Enter', ' '].includes(event.key)) {
        event.preventDefault();
        openMenu();
      }
      return;
    }
    if (event.key === 'ArrowDown') {
      event.preventDefault();
      setActiveIndex((i) => (i >= last ? 0 : i + 1));
    } else if (event.key === 'ArrowUp') {
      event.preventDefault();
      setActiveIndex((i) => (i <= 0 ? last : i - 1));
    } else if (event.key === 'Enter' || event.key === ' ') {
      event.preventDefault();
      if (normalizedOptions[activeIndex]) choose(normalizedOptions[activeIndex]);
    } else if (event.key === 'Tab') {
      setIsOpen(false);
    }
  };

  // Keep the highlighted option visible while using the keyboard
  useEffect(() => {
    if (!isOpen || !menuRef.current) return;
    const el = menuRef.current.querySelector(`[data-idx="${activeIndex}"]`);
    if (el && el.scrollIntoView) el.scrollIntoView({ block: 'nearest' });
  }, [isOpen, activeIndex]);

  // Close on outside scroll / resize so the fixed menu never floats away from its button
  useEffect(() => {
    if (!isOpen) return undefined;
    const close = (e) => {
      if (e.type === 'scroll' && menuRef.current && menuRef.current.contains(e.target)) return;
      setIsOpen(false);
    };
    window.addEventListener('scroll', close, true);
    window.addEventListener('resize', close);
    return () => {
      window.removeEventListener('scroll', close, true);
      window.removeEventListener('resize', close);
    };
  }, [isOpen]);

  // Close when clicking outside
  useEffect(() => {
    function handleClickOutside(event) {
      if (containerRef.current && !containerRef.current.contains(event.target)) {
        setIsOpen(false);
      }
    }
    if (isOpen) {
      document.addEventListener('mousedown', handleClickOutside);
    }
    return () => {
      document.removeEventListener('mousedown', handleClickOutside);
    };
  }, [isOpen]);

  // Close on Escape key
  useEffect(() => {
    function handleKeyDown(event) {
      if (event.key === 'Escape') {
        setIsOpen(false);
      }
    }
    if (isOpen) {
      document.addEventListener('keydown', handleKeyDown);
    }
    return () => {
      document.removeEventListener('keydown', handleKeyDown);
    };
  }, [isOpen]);

  return (
    <div
      ref={containerRef}
      style={{
        position: 'relative',
        display: fullWidth ? 'block' : 'inline-block',
        ...(fullWidth ? { width: '100%' } : {}),
        minWidth: minWidth,
        userSelect: 'none'
      }}
    >
      {/* Trigger Button */}
      <button
        type="button"
        ref={buttonRef}
        disabled={disabled}
        aria-haspopup="listbox"
        aria-expanded={isOpen}
        aria-label={ariaLabel}
        title={selectedOption ? selectedOption.label : undefined}
        onKeyDown={handleTriggerKeyDown}
        onClick={(e) => {
          e.stopPropagation();
          if (isOpen) setIsOpen(false);
          else openMenu();
        }}
        style={{
          width: '100%',
          display: 'inline-flex',
          alignItems: 'center',
          justifyContent: 'space-between',
          gap: 8,
          backgroundColor: '#ffffff',
          border: isOpen ? '1px solid #4f46e5' : '1px solid #cbd5e1',
          borderRadius: 6,
          padding: '6px 12px',
          fontSize: '12px',
          fontWeight: 500,
          color: '#334155',
          cursor: disabled ? 'not-allowed' : 'pointer',
          opacity: disabled ? 0.6 : 1,
          outline: 'none',
          boxShadow: isOpen
            ? '0 0 0 2px rgba(79, 70, 229, 0.14)'
            : '0 1px 2px rgba(15, 23, 42, 0.04)',
          transition: 'border-color 0.15s ease, box-shadow 0.15s ease, background-color 0.15s ease',
          whiteSpace: 'nowrap',
          ...buttonStyle
        }}
        onMouseEnter={(e) => {
          if (!isOpen) e.currentTarget.style.backgroundColor = '#f8fafc';
        }}
        onMouseLeave={(e) => {
          if (!isOpen) e.currentTarget.style.backgroundColor = '#ffffff';
        }}
      >
        <span style={{ overflow: 'hidden', textOverflow: 'ellipsis', whiteSpace: 'nowrap' }}>
          {displayLabel}
        </span>
        <ChevronDown
          size={13}
          color="#64748b"
          style={{
            flexShrink: 0,
            transform: isOpen ? 'rotate(180deg)' : 'rotate(0deg)',
            transition: 'transform 0.2s cubic-bezier(0.16, 1, 0.3, 1)'
          }}
        />
      </button>

      {/* Floating Smooth Menu */}
      {isOpen && (
        <div
          ref={menuRef}
          role="listbox"
          onClick={(e) => e.stopPropagation()}
          style={{
            position: 'fixed',
            ...menuPos,
            maxWidth: 'min(340px, calc(100vw - 16px))',
            overflowY: 'auto',
            overscrollBehavior: 'contain',
            boxSizing: 'border-box',
            backgroundColor: '#ffffff',
            border: '1px solid #e2e8f0',
            borderRadius: 8,
            boxShadow: '0 10px 25px -5px rgba(15, 23, 42, 0.1), 0 8px 10px -6px rgba(15, 23, 42, 0.04)',
            padding: 4,
            zIndex: 200,
            animation: 'smoothDropdownFade 0.15s ease-out',
            ...menuStyle
          }}
        >
          <div style={{ display: 'flex', flexDirection: 'column', gap: 2 }}>
            {normalizedOptions.map((option, index) => {
              const isSelected = option.value === value;
              const isActive = index === activeIndex;
              return (
                <div
                  key={String(option.value)}
                  role="option"
                  aria-selected={isSelected}
                  data-idx={index}
                  title={option.label}
                  onClick={() => choose(option)}
                  style={{
                    display: 'flex',
                    alignItems: 'center',
                    justifyContent: 'space-between',
                    gap: 10,
                    padding: '7px 10px',
                    borderRadius: 5,
                    fontSize: '12px',
                    fontWeight: isSelected ? 600 : 500,
                    color: isSelected ? '#4338ca' : '#334155',
                    backgroundColor: isSelected ? '#eef2ff' : isActive ? '#f1f5f9' : 'transparent',
                    cursor: 'pointer',
                    transition: 'background-color 0.12s ease'
                  }}
                  onMouseEnter={() => setActiveIndex(index)}
                >
                  <span style={{ minWidth: 0, overflow: 'hidden', textOverflow: 'ellipsis', whiteSpace: 'nowrap' }}>{option.label}</span>
                  {isSelected && <Check size={13} color="#4338ca" style={{ flexShrink: 0 }} />}
                </div>
              );
            })}
          </div>
        </div>
      )}
    </div>
  );
}
