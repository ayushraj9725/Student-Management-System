import { useEffect, useState } from 'react';
import Link from 'next/link';
import { ArrowRight, ArrowUpRight, Users, UserCheck, UserPlus, ClipboardList } from 'lucide-react';
import { studentUrl } from '../../config/workspaceNavigation';
import { studentService } from '../../services/studentService';
import { STATUS_LABELS } from './StudentFilters';
import styles from './StudentDirectory.module.css';
import fields from './StudentFields.module.css';

const CARDS = [
  { label: 'Total students', icon: Users },
  { label: 'Active students', status: 'ACTIVE', icon: UserCheck },
  { label: 'Incomplete profiles', isReport: true, icon: ClipboardList }
];

function CountCard({ slug, card, filters }) {
  const [total, setTotal] = useState(null);
  const [revision, setRevision] = useState(0);
  const { icon: Icon, label, isReport } = card;
  const { standardId, className } = filters;
  const status = card.status || filters.status;
  useEffect(() => {
    const controller = new AbortController();
    const { signal } = controller;
    studentService.list(slug, { size: 1, status, standardId, isReport }, signal).then(result => {
      if (!signal.aborted) setTotal(result.totalElements);
    }).catch(() => { if (!signal.aborted) setTotal(false); });
    return () => controller.abort();
  }, [slug, status, standardId, isReport, revision]);

  if (total === false) return <div className={styles.card} role="alert">
    <span>{label} unavailable</span>
    <button className={styles.textButton} onClick={() => { setTotal(null); setRevision(n => n + 1); }}>Try again</button>
  </div>;
  return <Link className={styles.card} href={studentUrl(slug, isReport ? 'completion' : '', status, className)}>
    <span><Icon size={18} aria-hidden />{label}<ArrowUpRight size={16} aria-hidden /></span>
    <strong aria-live="polite">{total === null ? '…' : total.toLocaleString('en-IN')}</strong>
  </Link>;
}

export function AddStudentLink({ slug }) {
  return <Link className={styles.primary} href={studentUrl(slug, 'add')}><UserPlus size={16} aria-hidden />Add student</Link>;
}

export default function StudentOverview({ slug, isCompact = false, filters = {}, toolbar, canCreate }) {
  const { status, className } = filters;
  return <section className={fields.panel}>
    <div className={styles.heading}>
      {isCompact ? <h2>Students</h2> : <h1>Student overview</h1>}
      <div className={styles.actions}>
        <Link href={studentUrl(slug, '', status, className)}>View students <ArrowRight size={15} aria-hidden /></Link>
        {canCreate && <AddStudentLink slug={slug} />}
      </div>
    </div>
    {toolbar}
    {!isCompact && <p className={styles.scope}>{className || 'All classes / courses'} · {STATUS_LABELS[status] || 'All statuses'}</p>}
    <div className={styles.cards}>
      {CARDS.filter(card => !status || !card.status).map(card =>
        <CountCard key={card.label} slug={slug} card={card} filters={filters} />)}
    </div>
  </section>;
}
