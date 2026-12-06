import { useEffect } from 'react';

/** Accessible confirmation modal (React-controlled Bootstrap markup). */
export default function ConfirmDialog({ open, title, children, confirmLabel = 'Confirm', variant = 'danger', busy, onConfirm, onCancel }) {
  useEffect(() => {
    if (!open) return undefined;
    const onKey = (e) => { if (e.key === 'Escape' && !busy) onCancel(); };
    window.addEventListener('keydown', onKey);
    return () => window.removeEventListener('keydown', onKey);
  }, [open, busy, onCancel]);

  if (!open) return null;
  return (
    <>
      <div className="modal d-block" tabIndex="-1" role="dialog" aria-modal="true" aria-labelledby="confirm-title">
        <div className="modal-dialog modal-dialog-centered">
          <div className="modal-content shadow">
            <div className="modal-header">
              <h5 className="modal-title" id="confirm-title">
                <i className={`bi ${variant === 'danger' ? 'bi-exclamation-triangle text-danger' : 'bi-question-circle text-primary'} me-2`} />
                {title}
              </h5>
              <button type="button" className="btn-close" aria-label="Close" onClick={onCancel} disabled={busy} />
            </div>
            <div className="modal-body">{children}</div>
            <div className="modal-footer">
              <button type="button" className="btn btn-outline-secondary" onClick={onCancel} disabled={busy}>Cancel</button>
              <button type="button" className={`btn btn-${variant}`} onClick={onConfirm} disabled={busy} autoFocus>
                {busy && <span className="spinner-border spinner-border-sm me-2" />}{confirmLabel}
              </button>
            </div>
          </div>
        </div>
      </div>
      <div className="modal-backdrop show" />
    </>
  );
}
