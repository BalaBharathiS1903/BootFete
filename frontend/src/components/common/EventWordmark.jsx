import { EVENT_WORD, EVENT_EDITION } from '../../data/brand';

export default function EventWordmark({ className = '' }) {
  return (
    <span className={`event-wordmark ${className}`}>
      {EVENT_WORD}<span>{EVENT_EDITION}</span>
    </span>
  );
}
