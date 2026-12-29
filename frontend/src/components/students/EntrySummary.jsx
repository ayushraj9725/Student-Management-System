import { groups, protectedFields } from '../../config/studentForm';
import { checklist } from './StudentDocuments';
import styles from './StudentFields.module.css';

function display(value, kind) {
  if (typeof value === 'boolean') return value ? 'Yes' : 'No';
  return Array.isArray(kind) ? kind.find(option => option.value === value)?.label : String(value);
}

export default function EntrySummary({ entry, steps, options, edit }) {
  return <>{edit && <h2>Can be completed later</h2>}{steps.map(({ path, label, value }) => {
    const data = entry.sections[path]?.data || {};
    const rows = [];
    for (const [group, fields] of groups[path] || []) {
      for (const [key, caption, kind] of fields) {
        if (data[key] == null || key === 'governmentIdConsent') continue;
        const title = path === 'address' && key !== 'permanentSameAsCurrent' ? `${group} · ${caption}` : caption;
        rows.push([title, protectedFields.has(key) ? 'Hidden' : display(data[key], kind)]);
      }
    }
    for (const field of options.fields) {
      const extra = path === 'personal' && field.section === 'CUSTOM';
      if (!extra && field.section !== value) continue;
      const answer = entry.sections[extra ? 'custom' : path]?.customValues?.[field.code];
      if (answer != null || field.required) rows.push([field.label, answer == null ? 'Missing' : field.sensitive ? 'Hidden' : answer]);
    }
    if (path === 'parents') {
      for (const person of data.parents || []) {
        rows.push([person.primary ? 'Main contact' : 'Contact', person.fullName || 'Not recorded']);
      }
      rows.push(['Emergency contact', data.emergencyContact?.name || 'Not recorded'], ['Pickup people', data.pickupPersons?.length || 0]);
    }
    if (path === 'documents') {
      for (const { type, required, file } of checklist(options.types, entry.files, entry.sections)) {
        if (file || required) rows.push([type.name, file ? 'Awaiting review' : 'Required later']);
      }
    }
    if (data.measurement) rows.push(['Measurement', 'Hidden']);
    return <section key={path}><div className={styles.row}><h3>{label}</h3>
      {edit && <button className={styles.secondary} aria-label={`Edit ${label}`} onClick={() => edit(path)}>Edit</button>}</div>
      {!rows.length ? <p>No additional details</p> : <dl className={styles.grid}>{rows.map(([name, item], i) => <div key={i}>
        <dt className={styles.caption}>{name}</dt><dd>{item}</dd></div>)}</dl>}
    </section>;
  })}</>;
}
