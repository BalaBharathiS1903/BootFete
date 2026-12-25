import EventWordmark from './EventWordmark';
import { useEffect, useRef, useState } from 'react';
import { createPortal } from 'react-dom';
import { Printer } from 'lucide-react';
import { Button } from '../ui';

export default function PrintReport({ title, sections }) {
  const [preview, setPreview] = useState(null);
  const panel = useRef(null);

  useEffect(() => {
    if (!preview) return;
    const app = document.getElementById('root');
    const previous = document.activeElement;
    const oldInert = app.inert;
    app.inert = true;
    panel.current.focus();
    const escape = event => {
      if (event.key !== 'Escape') return;
      event.stopPropagation();
      setPreview(null);
    };
    window.addEventListener('keydown', escape, true);
    return () => {
      window.removeEventListener('keydown', escape, true);
      app.inert = oldInert;
      if (previous instanceof HTMLElement) previous.focus();
    };
  }, [preview]);

  // Render beside the portal app so print CSS can exclude the entire underlying page.
  return <>
    <Button variant="secondary" size="sm" disabled={!sections.some(s => s.rows.length)}
      onClick={() => setPreview({ title, sections, date: new Date().toLocaleString() })}>
      <Printer size={14} /> Print / Save as PDF
    </Button>
    {preview && createPortal(
      <div ref={panel} tabIndex={-1} role="dialog" aria-label="Report preview" aria-modal="true"
        className="print-report fixed inset-0 z-[100] overflow-auto bg-white text-[#1e2432] p-5 text-xs">
        <style>{`
          .print-report table { border-collapse: collapse; width: 100%; margin: 12px 0 24px }
          .print-report td, .print-report th { text-align: left; border-bottom: 1px solid #b7c1cf; padding: 7px; overflow-wrap: anywhere }
          @media print {
            @page { size: A4 landscape; margin: 14mm }
            body > :not(.print-report), .print-report nav { display: none !important }
            html, body, .print-report { height: auto !important; overflow: visible !important; background: white !important }
            .print-report { position: static !important; padding: 0 !important }
            .print-report h2 { break-after: avoid }
            .print-report thead { display: table-header-group }
            .print-report tr { break-inside: avoid }
          }
        `}</style>
        <nav className="flex flex-wrap items-center gap-3 border-b pb-4 mb-5">
          <Button variant="secondary" onClick={() => setPreview(null)}>Close preview</Button>
          <Button onClick={() => window.print()}><Printer size={14} /> Print</Button>
          <span>Choose Save as PDF in the browser print dialog to download this report.</span>
        </nav>
        <strong><EventWordmark className="text-xl" /> · Bishop Heber College</strong>
        <h1 className="text-xl font-bold my-2">{preview.title}</h1>
        <p>{preview.date}</p>
        {preview.sections.map((section, i) => section.rows.length > 0 && <section key={i}>
          <h2 className="font-bold text-base mt-5">{section.title} ({section.rows.length})</h2>
          <table>
            <thead><tr>{section.columns.map(col => <th key={col}>{col}</th>)}</tr></thead>
            <tbody>{section.rows.map((row, j) => <tr key={j}>
              {row.map((cell, k) => <td key={k}>{cell ?? '—'}</td>)}
            </tr>)}</tbody>
          </table>
        </section>)}
      </div>, document.body
    )}
  </>;
}

export function RosterReport({ registrations }) {
  return <PrintReport title="Registration report" sections={[{
    title: 'Participants', columns: ['Event', 'Code', 'Student or team', 'Register numbers', 'College', 'Status', 'Checked in', 'Finalist'],
    rows: registrations.map(r => [
      r.eventTitle, r.registrationCode, r.teamName ? r.teamName + ' · ' + r.teamMembers.map(m => m.name).join(', ') : r.studentName,
      r.teamName ? r.teamMembers.map(m => m.registerNo).join(', ') : r.registerNo,
      r.college, r.status, r.checkedIn ? 'Yes' : 'No', r.qualified ? 'Yes' : 'No'
    ])
  }]} />;
}
