'use client';

const maxBytes = 2 * 1024 * 1024;
const photoError = 'Choose a JPG or PNG student photo up to 2 MB.';

export async function isStudentPhoto(file) {
  if (!file.size || file.size > maxBytes || !/^.+\.(jpe?g|png)$/i.test(file.name)) return false;
  const png = /\.png$/i.test(file.name);
  if (file.type && file.type !== (png ? 'image/png' : 'image/jpeg')) return false;
  const signature = png ? [137, 80, 78, 71, 13, 10, 26, 10] : [255, 216, 255];
  const bytes = new Uint8Array(await file.slice(0, signature.length).arrayBuffer());
  return signature.every((byte, index) => bytes[index] === byte);
}

export default function StudentPhotoInput({ onPhotoChange, disabled = false }) {
  async function choosePhoto(event) {
    const input = event.currentTarget;
    const file = input.files[0];
    input.setCustomValidity('');
    if (!file) return onPhotoChange(null);

    input.setCustomValidity('Checking photo…');
    const valid = await isStudentPhoto(file).catch(() => false);
    if (input.files[0] !== file) return;
    input.setCustomValidity(valid ? '' : photoError);
    if (!valid) {
      input.value = '';
      input.reportValidity();
    }
    onPhotoChange(valid ? file : null);
  }

  return (
    <label>
      Student photo (JPG or PNG, up to 2 MB)
      <input type="file" name="file" accept=".jpg,.jpeg,.png,image/jpeg,image/png"
        disabled={disabled} onChange={choosePhoto} />
    </label>
  );
}
