import { useState } from 'react';
import SmoothDropdown from '../common/SmoothDropdown';
import { STUDENT_SECTIONS } from '../../config/studentSections';
import styles from './StudentFields.module.css';

const TYPES = [
  { value: 'TEXT', label: 'Text' }, { value: 'NUMBER', label: 'Number' },
  { value: 'DATE', label: 'Date' }, { value: 'DROPDOWN', label: 'Dropdown' }
];

export default function FieldDefinitionForm({ field, onSave, onCancel, isSaving }) {
  const [section, setSection] = useState(field.section ?? 'CUSTOM');
  const [dataType, setDataType] = useState(field.dataType ?? 'TEXT');
  const [isSensitive, setIsSensitive] = useState(field.sensitive ?? false);
  const [isRequired, setIsRequired] = useState(field.required ?? false);
  const isEditing = field.version != null;
  const isHealth = section === 'HEALTH';

  function submit(event) {
    event.preventDefault();
    const form = new FormData(event.currentTarget);
    onSave({
      version: field.version,
      code: form.get('code'),
      label: form.get('label').trim(),
      section, dataType,
      required: isRequired,
      sensitive: isHealth || isSensitive,
      retired: false,
      sortOrder: Number(form.get('order')),
      helpText: form.get('help').trim() || null,
      defaultValue: form.get('suggestion')?.trim() || null,
      options: form.get('choices')?.split('\n').map(choice => choice.trim()).filter(Boolean) ?? null
    });
  }

  return (
    <form onSubmit={submit}>
      <h2>{isEditing ? 'Edit field' : 'Add field'}</h2>
      <fieldset disabled={isSaving}>
        <div className={styles.grid}>
          <label><span className={styles.caption}>Field label</span>
            <input name="label" required maxLength={100} defaultValue={field.label} />
          </label>
          <label><span className={styles.caption}>Permanent field code</span>
            <input name="code" required readOnly={isEditing} pattern="[a-z][a-z0-9_]{0,49}"
              maxLength={50} placeholder="bus_stop" defaultValue={field.code} />
            <small>Start with a lowercase letter. Use lowercase letters, digits and underscores only.</small>
          </label>
          <div><span className={styles.caption}>Profile section</span>
            <SmoothDropdown fullWidth ariaLabel="Profile section" value={section} options={STUDENT_SECTIONS}
              onChange={setSection} disabled={isSaving} />
          </div>
          <div><span className={styles.caption}>Field type</span>
            <SmoothDropdown fullWidth ariaLabel="Field type" value={dataType} options={TYPES}
              onChange={setDataType} disabled={isEditing || isSaving} />
          </div>
          <div><span className={styles.caption}>Answer</span>
            <SmoothDropdown fullWidth ariaLabel="Answer requirement" value={isRequired} disabled={isSaving}
              options={[{ value: false, label: 'Optional' }, { value: true, label: 'Required' }]}
              onChange={setIsRequired} />
            <small>{isHealth ? 'Health never blocks registration.' : 'Required answers can be saved later, before registration.'}</small>
          </div>
          <label><span className={styles.caption}>Order within additional fields</span>
            <input name="order" type="number" required min="0" max="2147483647" defaultValue={field.sortOrder ?? 0} />
          </label>
          {dataType === 'DROPDOWN' && <label><span className={styles.caption}>Choices (one per line)</span>
            <textarea name="choices" required rows={4} defaultValue={field.options?.join('\n')} />
          </label>}
          <label><span className={styles.caption}>Help text</span>
            <textarea name="help" rows={2} maxLength={300} defaultValue={field.helpText ?? ''} />
          </label>
          {!isHealth && !isSensitive && <label><span className={styles.caption}>Suggested answer</span>
            <input name="suggestion" maxLength={200} type={dataType === 'DATE' ? 'date' : 'text'}
              defaultValue={field.defaultValue ?? ''} />
          </label>}
        </div>
        <label><input type="checkbox" checked={isHealth || isSensitive} disabled={isHealth}
          onChange={event => setIsSensitive(event.target.checked)} /> Sensitive (mask saved answers)</label>
        <div className={styles.row}>
          <button className={styles.action} type="submit">{isSaving ? 'Saving…' : 'Save field'}</button>
          <button className={styles.secondary} type="button" onClick={onCancel}>Cancel</button>
        </div>
      </fieldset>
    </form>
  );
}
