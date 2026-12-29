import { useId } from 'react';
import SmoothDropdown from '../common/SmoothDropdown';
import { Reveal } from './FormControls';
import styles from './StudentFields.module.css';

function AnswerInput({ answer, changes, onChange, isDisabled, access }) {
  const id = useId();
  const { field, value, suggested } = answer;
  const { code, label, dataType, required, sensitive, helpText } = field;
  const hasChange = Object.hasOwn(changes, code);
  const isMasked = sensitive && value != null && !hasChange;
  const hasSuggestion = suggested && !hasChange;
  const current = hasChange ? changes[code] : (isMasked || suggested ? null : value);
  const isMissing = required && !isMasked && !current?.trim();
  const caption = `${label} (${required ? 'Required' : 'Optional'})`;
  const update = next => onChange(code, next === '' ? null : next);

  return (
    <div className={styles.control}>
      <label className={styles.caption} htmlFor={dataType === 'DROPDOWN' ? undefined : id}>{caption}</label>
      <div>
        {dataType === 'DROPDOWN' ? (
          <SmoothDropdown fullWidth minWidth={0} ariaLabel={caption} value={current ?? ''} options={field.options}
            placeholder={isMasked ? 'Saved (hidden)' : 'Choose an answer'} disabled={isDisabled} onChange={update} />
        ) : (
          <input id={id} type={dataType === 'DATE' ? 'date' : sensitive ? 'password' : 'text'} maxLength={2000}
            inputMode={dataType === 'NUMBER' ? 'decimal' : undefined}
            pattern={dataType === 'NUMBER' ? '[+\\-]?[0-9]+(\\.[0-9]+)?' : undefined}
            title={dataType === 'NUMBER' ? 'Enter a whole number or decimal.' : undefined}
            autoComplete="off" aria-required={required} value={current ?? ''} disabled={isDisabled}
            onChange={event => update(event.target.value)} />
        )}
        {helpText && <small>{helpText}</small>}
        {isMasked && <small>Saved answer hidden.{!isDisabled && ' Enter a new answer to replace it.'}</small>}
        {isMasked && access?.reveal && <Reveal {...access} code={`custom.${code}`} label={label} />}
        {isMissing && <small className={styles.missing}>Still required</small>}
        {hasSuggestion && <small>Suggested: {value} (not saved)</small>}
        {!isDisabled && (hasSuggestion || isMasked || current != null || hasChange) && (
          <div className={styles.row}>
            {hasSuggestion && <button type="button" className={styles.secondary} onClick={() => update(value)}>Use suggestion</button>}
            {(hasSuggestion || isMasked || current != null) && <button type="button" className={styles.secondary}
              aria-label={`Clear ${label}`} onClick={() => update(null)}>Clear</button>}
            {hasChange && <button type="button" className={styles.secondary} aria-label={`Undo ${label}`}
              onClick={() => onChange(code, undefined)}>Undo</button>}
          </div>
        )}
      </div>
    </div>
  );
}

export default function StudentCustomFields({ answers, changes, onChange, isDisabled, access }) {
  if (!answers.length) return null;
  return (
    <section>
      <h3>Additional fields</h3>
      <div className={styles.grid}>
        {answers.map(answer => <AnswerInput key={answer.field.code} answer={answer}
          changes={changes} onChange={onChange} isDisabled={isDisabled} access={access} />)}
      </div>
    </section>
  );
}
