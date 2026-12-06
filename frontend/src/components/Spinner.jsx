export default function Spinner({ label = 'Loading…', small = false }) {
  return (
    <div className={`d-flex align-items-center gap-2 text-secondary ${small ? '' : 'py-5 justify-content-center'}`}>
      <div className={`spinner-border ${small ? 'spinner-border-sm' : ''}`} role="status" aria-hidden="true" />
      <span>{label}</span>
    </div>
  );
}
