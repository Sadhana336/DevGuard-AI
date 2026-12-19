import { AlertCircle, CheckCircle2, LoaderCircle } from 'lucide-react';

export function Loading({ label = 'Loading workspace' }: { label?: string }) {
  return <div className="loading-state" role="status"><LoaderCircle className="spin" size={18} />{label}</div>;
}

export function InlineError({ message, onRetry }: { message: string; onRetry?: () => void }) {
  return <div className="inline-error" role="alert"><AlertCircle size={18} /><span>{message}</span>{onRetry && <button className="text-button" onClick={onRetry}>Retry</button>}</div>;
}

export function EmptyState({ title, detail, action }: { title: string; detail: string; action?: React.ReactNode }) {
  return <div className="empty-state"><span className="empty-icon"><CheckCircle2 size={22} /></span><h3>{title}</h3><p>{detail}</p>{action}</div>;
}

export function PageHeading({ eyebrow, title, detail, actions }: {
  eyebrow?: string; title: string; detail?: string; actions?: React.ReactNode;
}) {
  return <div className="page-heading"><div>{eyebrow && <p className="eyebrow">{eyebrow}</p>}<h1>{title}</h1>{detail && <p className="page-description">{detail}</p>}</div>{actions && <div className="heading-actions">{actions}</div>}</div>;
}
