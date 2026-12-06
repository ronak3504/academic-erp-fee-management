import { createContext, useCallback, useContext, useState } from 'react';

const ToastContext = createContext(null);
let nextId = 1;

export function ToastProvider({ children }) {
  const [toasts, setToasts] = useState([]);

  const dismiss = useCallback((id) => setToasts((t) => t.filter((x) => x.id !== id)), []);

  const push = useCallback((type, message, details = []) => {
    const id = nextId++;
    setToasts((t) => [...t, { id, type, message, details }]);
    setTimeout(() => dismiss(id), type === 'error' ? 7000 : 4000);
  }, [dismiss]);

  const toast = {
    success: (m) => push('success', m),
    error: (m, details) => push('error', m, details),
    info: (m) => push('info', m),
  };

  return (
    <ToastContext.Provider value={toast}>
      {children}
      <div className="toast-stack" aria-live="polite">
        {toasts.map((t) => (
          <div key={t.id} className={`erp-toast erp-toast-${t.type}`} role="alert">
            <i className={`bi ${t.type === 'success' ? 'bi-check-circle-fill' : t.type === 'error' ? 'bi-exclamation-octagon-fill' : 'bi-info-circle-fill'}`} />
            <div className="flex-grow-1">
              <div>{t.message}</div>
              {t.details?.length > 0 && (
                <div className="small mt-1 opacity-75">{t.details.slice(0, 8).join(', ')}{t.details.length > 8 ? ' …' : ''}</div>
              )}
            </div>
            <button type="button" className="btn-close btn-close-sm" aria-label="Close" onClick={() => dismiss(t.id)} />
          </div>
        ))}
      </div>
    </ToastContext.Provider>
  );
}

export const useToast = () => useContext(ToastContext);
