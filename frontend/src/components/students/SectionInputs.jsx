import { contact, contactDetails, emergency, groups, identity, measurement } from '../../config/studentForm';
import { Inputs } from './FormControls';
import styles from './StudentFields.module.css';

function Contacts({ base, patch, change, access, disabled, minimal }) {
  const people = patch.parents ?? base.parents?.map(p => ({ relationship: p.relationship })) ?? [{ primary: true }];
  const pickups = patch.pickupPersons ?? base.pickupPersons ?? [];
  const update = (list, key, index, next) => change(key, list.map((item, i) => index === i ? { ...item, ...next } : item));
  const existing = p => base.parents?.find(b => b.relationship === p.relationship) || {};
  const primary = p => p.primary ?? existing(p).primary;
  const main = people.find(primary);
  const remove = (list, key, index) => {
    if (window.confirm('Remove this person?')) change(key, list.filter((_, i) => i !== index));
  };
  return <>
    {people.map((p, i) => {
      const original = existing(p);
      const edit = (key, value) => update(people, 'parents', i, { [key]: value });
      return <section key={i}>
        <h3>{primary(p) ? 'Main contact' : `Contact ${i + 1}`}</h3>
        {primary(p) && !access.studentId && <p>Relationship, full name and mobile are required to save the student.</p>}
        <Inputs fields={contact} base={original} patch={p} change={edit} access={access} disabled={disabled} />
        {!minimal && <Inputs fields={contactDetails} base={original} patch={p} change={edit} access={access}
          prefix={`parents.${p.relationship}.`} disabled={disabled} />}
        {!disabled && !primary(p) && <div className={styles.row}>
          <button type="button" className={styles.secondary} onClick={() => {
            if (window.confirm('Change the main contact?')) change('parents', people.map((item, j) => ({ ...item, primary: i === j })));
          }}>Make main contact</button>
          <button type="button" className={styles.secondary} onClick={() => remove(people, 'parents', i)}>Remove contact</button>
        </div>}
      </section>;
    })}
    {!minimal && <>
      {!disabled && <button type="button" className={styles.secondary} onClick={() => change('parents', [...people, { primary: false }])}>Add contact</button>}
      <section><div className={styles.row}><h3>Emergency contact</h3>
        {!disabled && main && <button type="button" className={styles.secondary} onClick={() => {
          const person = { ...existing(main), ...main };
          change('emergencyContact', { name: person.fullName, phone: person.mobile, relation: person.relationship });
        }}>Use main contact</button>}</div>
        <Inputs fields={emergency} base={base.emergencyContact || {}} patch={patch.emergencyContact}
          change={(key, value) => change('emergencyContact', { ...patch.emergencyContact, [key]: value })} disabled={disabled} />
      </section>
      {pickups.map((person, i) => <section key={i}><h3>Pickup person {i + 1}</h3>
        <Inputs fields={emergency} patch={person} change={(key, value) => update(pickups, 'pickupPersons', i, { [key]: value })} disabled={disabled} />
        {!disabled && <button type="button" className={styles.secondary} onClick={() => remove(pickups, 'pickupPersons', i)}>Remove pickup person</button>}
      </section>)}
      {!disabled && <button type="button" className={styles.secondary} onClick={() => change('pickupPersons', [...pickups, {}])}>Add pickup person</button>}
    </>}
  </>;
}

export default function SectionInputs({ path, base = {}, patch = {}, change, access, disabled, minimal }) {
  const props = { base, patch, change, access, disabled };
  const values = { ...base, ...patch };
  const consent = values.emergencyTreatmentConsent === true;
  if (path === 'parents') return <Contacts {...props} minimal={minimal} />;
  return <>
    {path === 'personal' && access.studentId && <Inputs fields={identity} {...props} />}
    {groups[path]?.map(([title, fields], i) => {
      if (path === 'health' && i > 0 && !consent && !fields.some(([key]) => base[key] != null)) return null;
      const first = path === 'previous-institution' && values.firstTimeAdmission !== false;
      return <section key={title}><h3>{title}</h3>
        {path === 'personal' && i === 0 && <p>Nationality is needed for registration. Other personal details can be added later.</p>}
        <Inputs fields={first ? fields.slice(0, 1) : fields} {...props} disabled={disabled || (path === 'health' && i > 0 && !consent)} />
      </section>;
    })}
    {path === 'health' && <>
      {base.medicalAlert && <p role="status">Medical alert</p>}
      {!consent && <p>Guardian consent is required for new health details.</p>}
      {consent && !disabled && <section><h3>New measurement</h3>
        <Inputs fields={measurement} patch={patch.measurement} change={(key, value) => change('measurement', { ...patch.measurement, [key]: value })} />
      </section>}
    </>}
    {path === 'previous-institution' && base.entranceScore != null && <p>Entrance score: {base.entranceScore}</p>}
    {path === 'address' && base.primaryContactMobile && <p>Main contact: {base.primaryContactMobile}</p>}
  </>;
}
