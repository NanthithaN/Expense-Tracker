import { useEffect, useState } from 'react';

export function LoadingState({ message = 'Loading...' }) {
  return <div className="state-box">{message}</div>;
}

export function ErrorState({ message = 'Something went wrong.', onClose }) {
  const [visible, setVisible] = useState(Boolean(message));

  useEffect(() => {
    setVisible(Boolean(message));
    if (!message) return undefined;
    const timer = setTimeout(() => {
      setVisible(false);
      if (onClose) onClose();
    }, 5000);
    return () => clearTimeout(timer);
  }, [message, onClose]);

  if (!visible || !message) return null;

  const handleClose = () => {
    setVisible(false);
    if (onClose) onClose();
  };

  return (
    <div className="toast-error" role="alert">
      <span className="toast-message">{message}</span>
      <button
        type="button"
        className="toast-close"
        aria-label="Close error"
        onClick={handleClose}
      >
        ×
      </button>
    </div>
  );
}

export function EmptyState({ message = 'No records found.' }) {
  return <div className="state-box muted">{message}</div>;
}
