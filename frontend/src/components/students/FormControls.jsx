import { useEffect, useId, useLayoutEffect, useRef, useState } from 'react';
import { Check } from 'lucide-react';
import { studentService } from '../../services/studentService';
import { protectedFields } from '../../config/studentForm';
import SmoothDropdown from '../common/SmoothDropdown';
import styles from './StudentFields.module.css';

export function Tracker({ steps, current, saved = [], onSelect, disabled, title }) {
  const active = useRef(null);
  useLayoutEffect(() => {
    const button = active.current;
    if (!button) return;
    const bar = button.parentElement;
    const align = () => {
      const left = button.offsetLeft;
      const right = left + button.offsetWidth;
      if (left < bar.scrollLeft || right > bar.scrollLeft + bar.clientWidth) {
        bar.scrollLeft = left - (bar.clientWidth - button.offsetWidth) / 2;
      }
    };
    align();
    const observer = new ResizeObserver(align);
    observer.observe(bar);
    observer.observe(button);
    return () => observer.disconnect();
  }, [current]);
  return <nav aria-label={title || 'Form progress'} className={styles.steps}>
    {steps.map(({ path, label }, i) => {
      const here = current === path;
      const done = !here && saved.includes(path);
      return <button key={path} ref={here ? active : undefined} type="button" aria-current={here ? 'step' : undefined}
        aria-label={title ? label : `${i + 1}. ${label}${done ? ', saved' : ''}`} data-saved={done} disabled={disabled}
        onClick={() => !here && onSelect(path)}>{!title && <span>{done ? <Check size={15} aria-hidden /> : i + 1}</span>}{label}</button>;
    })}
  </nav>;
}

function Dropdown({ label, value, options, onChange, disabled, placeholder = 'Select' }) {
  return <SmoothDropdown fullWidth minWidth={0} ariaLabel={label} placeholder={placeholder}
    value={value ?? ''} options={options} onChange={onChange} disabled={disabled} />;
}

export function Choice(props) {
  return <div><span className={styles.caption}>{props.label}</span><Dropdown {...props} /></div>;
}

function Lookup({ slug, code, ...props }) {
  const [items, setItems] = useState(null);
  const [retry, setRetry] = useState(0);
  useEffect(() => {
    let current = true;
    studentService.choices(slug, code).then(data => {
      if (current) setItems(data.map(item => ({ value: item.code, label: item.label })));
    }).catch(() => { if (current) setItems(false); });
    return () => { current = false; };
  }, [code, slug, retry]);
  return <div><Dropdown {...props} placeholder={props.value || (items ? 'Select' : 'Loading…')}
    disabled={props.disabled || !items} options={items || []} />
    {items === false && <button type="button" className={styles.secondary} onClick={() => setRetry(n => n + 1)}>Retry {props.label}</button>}</div>;
}

export function Reveal({ slug, studentId, code, label }) {
  const [shown, setShown] = useState(null);
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);
  useEffect(() => {
    const hide = () => setShown(null);
    window.addEventListener('blur', hide);
    const timer = setTimeout(hide, 30000);
    return () => { clearTimeout(timer); window.removeEventListener('blur', hide); };
  }, [shown]);
  async function toggle() {
    if (shown != null) return setShown(null);
    setBusy(true);
    setError('');
    try { setShown((await studentService.reveal(slug, studentId, code)).value); }
    catch (e) { setError(e.message); }
    finally { setBusy(false); }
  }
  return <div>{shown != null && <span>{shown} </span>}<button type="button" className={styles.secondary} disabled={busy}
    aria-label={`${shown == null ? 'Reveal' : 'Hide'} ${label}`} onClick={toggle}>{shown == null ? 'Reveal' : 'Hide'}</button>
    {error && <p role="alert">{error}</p>}</div>;
}

export function Inputs({ fields, base = {}, patch = {}, change, access = {}, prefix = '', disabled = false }) {
  const group = useId();
  const values = { ...base, ...patch };
  return <div className={styles.grid}>{fields.map(([key, label, kind = 'text', max]) => {
    if (key === 'custodyNote' && !access.admin || key === 'counsellingNote' && !access.counselling) return null;
    if (key.startsWith('permanent') && key !== 'permanentSameAsCurrent' && values.permanentSameAsCurrent !== false) return null;
    if (key === 'specialNeedsType' && values.specialNeeds === 'N') return null;
    if (key === 'governmentId' && !prefix && !access.studentId && !values.governmentIdConsent) return null;
    const locked = disabled || (key === 'lastName' && values.singleName) || (key === 'relationship' && !!base.relationship);
    const secret = protectedFields.has(key);
    const masked = secret && base[key] != null && !Object.hasOwn(patch, key);
    const value = masked ? '' : values[key] ?? '';
    const set = next => change(key, next === '' ? null : next);
    const choice = Array.isArray(kind) || /^[A-Z_]+$/.test(kind);
    const props = { label, value, onChange: set, disabled: !!locked };
    const input = { id: `${group}-${key}`, value, disabled: !!locked, maxLength: max || (kind === 'textarea' ? 5000 : 500), autoComplete: 'off',
      placeholder: masked ? 'Saved (hidden)' : undefined,
      onChange: e => set(kind === 'number' && e.target.value !== '' ? e.target.valueAsNumber : e.target.value) };
    if (kind === 'check') return <div key={key} className={styles.control}>
      <label className={styles.tick}><input type="checkbox" checked={!!value} disabled={!!locked}
        onChange={e => set(e.target.checked)} /> {label}</label>
    </div>;
    const clear = !locked && (masked || value !== '' && choice) && !['gender', 'relationship', 'permanentSameAsCurrent'].includes(key) &&
      <button type="button" className={styles.clear} aria-label={`Clear ${label}`} onClick={() => set(null)}>Clear</button>;
    return <div key={key} className={styles.control}>
      {choice ? <span className={styles.caption}>{label}</span> : <label className={styles.caption} htmlFor={input.id}>{label}</label>}
      <div>
        {choice ? <div className={styles.choiceRow}>
          {Array.isArray(kind) ? <Dropdown {...props} options={kind} placeholder={masked ? 'Saved (hidden)' : 'Select'} />
            : <Lookup {...props} slug={access.slug} code={kind} />}
          {clear}
        </div> : kind === 'textarea' ? <textarea {...input} rows={2} />
          : <input {...input} type={secret ? 'password' : kind} step={kind === 'number' ? 'any' : undefined} />}
        {masked && access.reveal && <Reveal {...access} code={prefix + key} label={label} />}
        {!choice && clear}
      </div>
    </div>;
  })}</div>;
}
