import { FullScreenLoader } from '../common/Busy';
import { Link } from 'react-router-dom';
import { AlertCircle, Inbox, ShieldOff } from 'lucide-react';
import Button from './Button';

export const LoadingState = FullScreenLoader;

export function EmptyState({ icon: Icon = Inbox, title = 'Nothing here yet', description, action = undefined }) {
  return (
    <div className="bg-white rounded-[22px] border border-[#E2E8F0] p-10 text-center shadow-soft space-y-3">
      <div className="w-12 h-12 rounded-full bg-[#F4F7FC] border border-[#E2E8F0] text-[#363D4E] flex items-center justify-center mx-auto">
        <Icon className="w-5 h-5" />
      </div>
      <h3 className="font-display font-bold text-base text-[#1E2432]">{title}</h3>
      {description && <p className="text-xs text-[#525E72] max-w-md mx-auto">{description}</p>}
      {action && <div className="pt-2">{action}</div>}
    </div>
  );
}

export function ErrorState({ title = 'Unable to Load Data', message, onRetry }) {
  return (
    <div
      role="alert"
      className="bg-white rounded-[22px] border border-[#FECDD3] p-8 text-center shadow-soft space-y-3"
    >
      <div className="w-12 h-12 rounded-full bg-[#FEECEE] text-[#991B1B] flex items-center justify-center mx-auto">
        <AlertCircle className="w-6 h-6" />
      </div>
      <h3 className="font-display font-bold text-base text-[#1E2432]">{title}</h3>
      <p className="text-xs text-[#525E72] max-w-md mx-auto">{message}</p>
      {onRetry && (
        <div className="pt-1">
          <Button variant="primary" size="sm" onClick={onRetry}>
            Try Again
          </Button>
        </div>
      )}
    </div>
  );
}

export function NotAuthorisedState({ homePath = '/' }) {
  return (
    <div className="min-h-screen w-full ice-canvas flex items-center justify-center px-4 sm:px-8 lg:px-12 py-10">
      <div className="w-full bg-white rounded-[28px] border border-[#E2E8F0] shadow-frame p-10 sm:p-14 text-center space-y-4">
        <div className="w-14 h-14 rounded-full bg-[#FEECEE] text-[#991B1B] flex items-center justify-center mx-auto">
          <ShieldOff className="w-7 h-7" />
        </div>
        <h1 className="font-display font-extrabold text-2xl text-[#1E2432]">Not Authorised</h1>
        <p className="text-xs text-[#525E72] leading-relaxed">
          Your current role does not have permission to view this workspace or event resource. Event Heads may access only their assigned event.
        </p>
        <div className="pt-2 flex flex-wrap items-center justify-center gap-2.5">
          <Link to={homePath}>
            <Button variant="primary">Go to My Workspace</Button>
          </Link>
          <Link to="/login">
            <Button variant="secondary">Switch Account</Button>
          </Link>
        </div>
      </div>
    </div>
  );
}
