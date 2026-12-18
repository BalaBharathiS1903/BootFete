import { useState } from 'react';
export default function DataTable({ columns, rows, emptyMessage = 'No records found.', keyField = 'id' }) {
  const [index, setIndex] = useState(0);
  const pages = Math.ceil((rows?.length || 0) / 15);
  const page = Math.min(index, pages - 1);
  if (!rows || rows.length === 0) {
    return (
      <div className="bg-white rounded-[18px] border border-[#E2E8F0] p-8 text-center text-xs text-[#525E72]">
        {emptyMessage}
      </div>
    );
  }

  return (
    <div className="bg-white rounded-[20px] border border-[#E2E8F0] overflow-hidden shadow-soft">
      <div className="overflow-x-auto">
        <table className="w-full text-left text-xs">
          <thead className="bg-[#F4F7FC] border-b border-[#E2E8F0] text-[#525E72] uppercase text-[11px] tracking-wide">
            <tr>
              {columns.map((col) => (
                <th key={col.key} className={`py-3 px-4 font-semibold ${col.headerClass || ''}`}>
                  {col.label}
                </th>
              ))}
            </tr>
          </thead>
          <tbody className="divide-y divide-[#E2E8F0]/70">
            {rows.slice(page*15, page*15+15).map((row, idx) => (
              <tr
                key={row[keyField] ?? idx}
                className="hover:bg-[#F4F7FC]/60 transition-colors"
              >
                {columns.map((col) => (
                  <td key={col.key} className={`py-3.5 px-4 align-top ${col.cellClass || ''}`}>
                    {col.render ? col.render(row) : row[col.key]}
                  </td>
                ))}
              </tr>
            ))}
          </tbody>
        </table>
      </div>
      {pages > 1 && <nav className="flex justify-end gap-4 p-4 text-sm" aria-label="Table pages">
        <button type="button" disabled={!page} onClick={() => setIndex(page-1)}>Previous</button>
        {page+1} / {pages}
        <button type="button" disabled={page+1 === pages} onClick={() => setIndex(page+1)}>Next</button>
      </nav>}
    </div>
  );
}
