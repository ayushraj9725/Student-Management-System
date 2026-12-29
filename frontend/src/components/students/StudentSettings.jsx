import { useEffect, useState } from 'react';
import { studentService } from '../../services/studentService';
import CustomFieldSettings from './CustomFieldSettings';
import { Choice, Tracker } from './FormControls';
import styles from './StudentFields.module.css';

const tabs = { fields: 'Custom fields', standards: 'Classes and courses', 'document-types': 'Document requirements', lists: 'Lists' };
const lists = { NATIONALITY: 'Nationality', MOTHER_TONGUE: 'Mother tongue', BOARD: 'Board or university', MEDIUM: 'Medium of instruction', QUALIFICATION: 'Qualification' };
const rules = { M: 'Required', C: 'Conditional', O: 'Optional' };
const conditions = { PREVIOUS_SCHOOL: 'Attended another school', CATEGORY_BENEFIT: 'Claiming a category benefit' };
const options = map => Object.entries(map).map(([value, label]) => ({ value, label }));

function Editor({ tab, item, save, cancel, busy }) {
  const list = tab === 'lists';
  const docs = tab === 'document-types';
  const [rule, setRule] = useState(item.requirement || 'O');
  const [condition, setCondition] = useState(item.conditionCode || 'PREVIOUS_SCHOOL');
  function submit(e) {
    e.preventDefault();
    const data = new FormData(e.currentTarget);
    const common = { sortOrder: Number(data.get('order')), active: data.has('active') };
    const name = data.get('name').trim();
    if (list) save({ ...common, code: item.code || data.get('code').trim(), label: name, version: item.version });
    else if (!docs) save({ ...common, name });
    else save({ ...common, name, version: item.version, sensitive: data.has('sensitive'), requirement: rule,
      conditionCode: rule === 'C' ? condition : null, conditionNote: data.get('note')?.trim() || null });
  }
  return <form onSubmit={submit}><fieldset disabled={busy}>
    <div className={styles.grid}>
      <label>{list ? 'Choice label' : docs ? 'Document name' : 'Class or course name'}<input required name="name" maxLength={list ? 150 : 100} defaultValue={item.name || item.label} /></label>
      {list && <label>Choice code<input name="code" required pattern="[A-Z][A-Z0-9_]{0,39}" title="Start with a capital letter. Use capitals, digits and underscores." defaultValue={item.code} readOnly={!!item.code} /></label>}
      <label>Display order<input type="number" name="order" min="0" required defaultValue={item.sortOrder ?? 0} /></label>
      {docs && <><Choice label="Requirement" value={rule} options={options(rules)} onChange={setRule} disabled={busy} />
        {rule === 'C' && <><Choice label="Required when" value={condition} options={options(conditions)} onChange={setCondition} disabled={busy} />
          <label>Instructions<input name="note" maxLength={300} defaultValue={item.conditionNote} /></label></>}
        <label className={styles.tick}><input type="checkbox" name="sensitive" defaultChecked={item.sensitive} /> Sensitive document</label></>}
      <label className={styles.tick}><input type="checkbox" name="active" defaultChecked={item.active ?? true} /> Active</label>
    </div>
    {docs && <p>Changing requirements can affect existing profiles. Student photos accept JPG or PNG only.</p>}
    <div className={styles.footer}><button type="button" className={styles.secondary} onClick={cancel}>Cancel</button>
      <button className={styles.action}>Save changes</button></div>
  </fieldset></form>;
}

function SettingsList({ slug, tab, isReadOnly }) {
  const [list, setList] = useState('NATIONALITY');
  const [rows, setRows] = useState(null);
  const [policy, setPolicy] = useState(null);
  const [editing, setEditing] = useState(null);
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);
  const [revision, setRevision] = useState(0);
  const docs = tab === 'document-types';
  const choices = tab === 'lists';
  const path = choices ? `lookups/${list}` : tab;
  useEffect(() => {
    let live = true;
    setRows(null); setError('');
    Promise.all([choices ? studentService.choices(slug, list, true) : studentService.settings(slug, tab),
      docs ? studentService.settings(slug, 'document-policy') : null]).then(([items, config]) => {
      if (live) { setRows(items); setPolicy(config); }
    }).catch(e => { if (live) setError(e.message); });
    return () => { live = false; };
  }, [slug, choices, docs, tab, list, revision]);
  async function save(body, policyChange = false) {
    const id = editing?.code ?? editing?.id;
    setBusy(true); setError('');
    try {
      if (policyChange) setPolicy(await studentService.configure(slug, 'document-policy', body, true));
      else {
        await studentService.configure(slug, id ? `${path}/${encodeURIComponent(id)}` : path, body, !!id);
        setEditing(null); setRevision(n => n + 1);
      }
    } catch (e) { setError(e.message); } finally { setBusy(false); }
  }
  return <div className={styles.editor}>
    {choices && <Choice label="List" value={list} options={options(lists)} onChange={setList} disabled={!!editing || busy} />}
    {policy && <div className={styles.row}><span>Storage used: {(policy.storageBytes / 1048576).toFixed(2)} MB</span>
      <label><input type="checkbox" disabled={isReadOnly || busy || !!editing} checked={policy.separateReviewer}
        onChange={e => save({ version: policy.version, separateReviewer: e.target.checked }, true)} /> Require a different reviewer</label></div>}
    {error && <p role="alert">{error} {!rows && <button className={styles.secondary} onClick={() => setRevision(n => n + 1)}>Retry</button>}</p>}
    {!rows && !error && <p role="status">Loading settings…</p>}
    {editing ? <Editor tab={tab} item={editing} save={save} busy={busy} cancel={() => { setEditing(null); setError(''); }} /> : rows && <>
      {!isReadOnly && <button className={styles.action} disabled={busy} onClick={() => setEditing({})}>{choices ? 'Add choice' : docs ? 'Add document type' : 'Add class or course'}</button>}
      {rows.map(row => <div key={row.id ?? row.code} className={styles.row}>
        <div>{row.label || row.name}<small>{row.active ? 'Active' : 'Inactive'} · {choices ? row.global ? 'Shared' : 'School' : docs ? rules[row.requirement] : row.sortOrder}</small></div>
        {!isReadOnly && !row.global && <button className={styles.secondary} disabled={busy} onClick={() => setEditing(row)}>Edit</button>}
      </div>)}
    </>}
  </div>;
}

export default function StudentSettings(props) {
  const [tab, setTab] = useState('fields');
  return <><h1>Student settings</h1>
    <Tracker title="Student settings" current={tab} steps={Object.entries(tabs).map(([path, label]) => ({ path, label }))} onSelect={setTab} />
    {tab === 'fields' ? <CustomFieldSettings {...props} /> : <SettingsList key={tab} {...props} tab={tab} />}</>;
}
