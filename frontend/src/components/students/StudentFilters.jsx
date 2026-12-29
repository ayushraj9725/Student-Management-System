import { useEffect, useLayoutEffect, useRef, useState } from 'react';
import { useRouter } from 'next/navigation';
import { Search, SlidersHorizontal, X } from 'lucide-react';
import { studentService } from '../../services/studentService';
import { studentUrl } from '../../config/workspaceNavigation';
import { Choice } from './FormControls';
import styles from './StudentDirectory.module.css';
import fields from './StudentFields.module.css';

export const STATUS_LABELS = {
  ACTIVE: 'Active', INACTIVE: 'Inactive', APPLICANT: 'Applicant', TC_ISSUED: 'Transfer certificate issued',
  PASSED_OUT: 'Passed out', WITHDRAWN: 'Withdrawn'
};
const STATUS_OPTIONS = [{ value: '', label: 'All statuses' },
  ...Object.entries(STATUS_LABELS).map(([value, label]) => ({ value, label }))];

export function StudentStandards({ slug, children }) {
  const [classes, setClasses] = useState(null);
  const [revision, setRevision] = useState(0);
  useEffect(() => {
    const controller = new AbortController();
    const { signal } = controller;
    studentService.standards(slug, signal).then(result => {
      if (!signal.aborted) setClasses(result);
    }).catch(() => { if (!signal.aborted) setClasses(false); });
    return () => controller.abort();
  }, [slug, revision]);

  if (classes === false) return <div role="alert">Could not load classes. <button className={fields.secondary}
    onClick={() => { setClasses(null); setRevision(n => n + 1); }}>Try again</button></div>;
  if (!classes) return <p role="status">Loading classes…</p>;
  return children(classes);
}

export default function StudentFilters({ slug, classes, sections, isReport, isOverview, statusFilter, classFilter, children }) {
  const router = useRouter();
  const hasRegistration = sections.some(section => section.path !== 'health');
  const defaults = { q: '', status: '', className: '', section: isReport && !hasRegistration ? 'health' : '' };
  const [filters, setFilters] = useState({ ...defaults, status: statusFilter || '', className: classFilter || '' });
  const [draft, setDraft] = useState(filters);
  const [isMobile, setIsMobile] = useState(false);
  const sheet = useRef(null);
  useLayoutEffect(() => {
    const query = window.matchMedia('(max-width: 600px)');
    const resize = () => setIsMobile(query.matches);
    resize();
    query.addEventListener('change', resize);
    return () => query.removeEventListener('change', resize);
  }, []);

  function apply(next) {
    sheet.current?.close();
    if (isOverview) {
      router.replace(studentUrl(slug, 'overview', next.status, next.className), { scroll: false });
    } else setFilters(next);
    setDraft(next);
  }

  const selected = classes.find(entry => entry.name === filters.className);
  if ((filters.className && !selected) || (filters.status && !Object.hasOwn(STATUS_LABELS, filters.status))) {
    return <div role="alert">Filter unavailable. <button className={fields.secondary} onClick={() => apply(defaults)}>Clear filters</button></div>;
  }
  const sectionOptions = sections.map(section => ({ value: section.path, label: section.label }));
  if (hasRegistration) sectionOptions.unshift({ value: '', label: 'Registration sections' });
  const isDirectory = !isOverview && !isReport;
  const filterCount = [filters.className, filters.status, filters.section !== defaults.section].filter(Boolean).length;
  const controls = <>
    <Choice label="Class or course" value={draft.className} onChange={className => setDraft({ ...draft, className })}
      options={[{ value: '', label: 'All classes / courses' }, ...classes.map(c => ({ value: c.name, label: c.name }))]} />
    <Choice label="Status" value={draft.status} options={STATUS_OPTIONS} onChange={status => setDraft({ ...draft, status })} />
    {isReport && sectionOptions.length > 1 && <Choice label="Incomplete section" value={draft.section}
      options={sectionOptions} onChange={section => setDraft({ ...draft, section })} />}
    <div className={styles.actions}>
      <button type="submit" className={fields.action}>{isDirectory && !isMobile ? 'Search' : 'Apply filters'}</button>
      <button type="button" className={styles.textButton} onClick={() => apply(defaults)}>Clear</button>
    </div>
  </>;
  const toolbar = <form className={styles.toolbar} onSubmit={event => {
    event.preventDefault();
    apply({ ...draft, q: draft.q.trim() });
  }}>
    {isDirectory && <label className={styles.search}>
      <span className={fields.caption}>Search students</span>
      <Search size={16} aria-hidden />
      <input type="search" value={draft.q} placeholder="Name, ID, admission no. or mobile" aria-label="Search students"
        onChange={event => setDraft({ ...draft, q: event.target.value })} />
    </label>}
    {isMobile ? <>
      {isDirectory && <button className={fields.action} type="submit">Search</button>}
      <button type="button" className={fields.secondary} aria-haspopup="dialog" onClick={() => sheet.current.showModal()}>
        <SlidersHorizontal size={15} aria-hidden /> Filters{filterCount > 0 && ` (${filterCount})`}
      </button>
      <dialog ref={sheet} className={styles.sheet} aria-label="Filters"
        onCancel={() => setDraft({ ...filters, q: draft.q })}>
        <div className={styles.heading}>
          <h2>Filters</h2>
          <button type="button" className={styles.textButton} aria-label="Close filters" onClick={() => {
            setDraft({ ...filters, q: draft.q });
            sheet.current.close();
          }}><X size={20} /></button>
        </div>
        {controls}
      </dialog>
    </> : controls}
  </form>;
  return children({ ...filters, standardId: selected?.id }, toolbar);
}
