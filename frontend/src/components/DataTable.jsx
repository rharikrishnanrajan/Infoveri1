export function DataTable({ caption, columns, rows, rowKey, emptyState, onRowClick }) {
  if (!rows || rows.length === 0) {
    return emptyState || null;
  }

  return (
    <div
      tabIndex={0}
      role="region"
      aria-label={caption || 'Data table'}
      className="table-wrapper rounded-xl border border-border bg-surface"
    >
      <table className="responsive-table w-full border-collapse text-left text-sm">
        {caption && <caption className="sr-only">{caption}</caption>}
        <thead>
          <tr className="border-b border-border text-xs font-semibold uppercase tracking-wider text-ink-subtle">
            {columns.map((col) => (
              <th key={col.key} scope="col" className={`px-5 py-3.5 ${col.headerClassName || ''}`}>
                {col.label}
              </th>
            ))}
          </tr>
        </thead>
        <tbody className="divide-y divide-border">
          {rows.map((row, idx) => {
            const key = rowKey ? rowKey(row, idx) : row.id || idx;
            return (
              <tr
                key={key}
                onClick={onRowClick ? () => onRowClick(row) : undefined}
                className={onRowClick ? 'cursor-pointer transition hover:bg-white/[0.03]' : ''}
              >
                {columns.map((col) => (
                  <td
                    key={col.key}
                    data-label={col.label}
                    className={`px-5 py-3.5 text-ink ${col.cellClassName || ''}`}
                  >
                    {col.render ? col.render(row) : row[col.key]}
                  </td>
                ))}
              </tr>
            );
          })}
        </tbody>
      </table>
    </div>
  );
}
