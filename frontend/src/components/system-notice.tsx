import type { ReactNode } from 'react';

type NoticeTone = 'loading' | 'error' | 'empty' | 'syncing';
type NoticeRole = 'status' | 'alert';

type SystemNoticeProps = {
  role: NoticeRole;
  tone: NoticeTone;
  title: string;
  children: ReactNode;
  action?: ReactNode;
};

export function SystemNotice({ role, tone, title, children, action }: SystemNoticeProps) {
  return <div className={`system-notice system-notice-${tone}`} role={role}>
    <span className="system-notice-icon" aria-hidden="true" />
    <div className="system-notice-copy"><strong>{title}</strong><span>{children}</span></div>
    {action && <div className="system-notice-action">{action}</div>}
  </div>;
}
