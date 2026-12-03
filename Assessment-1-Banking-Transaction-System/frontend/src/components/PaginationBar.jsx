export function PaginationBar({ page, totalPages, totalElements, last, loading, onPageChange }) {
  return (
    <div className="pagination-bar">
      <span className="pagination-info">
        Page {page + 1} of {Math.max(totalPages ?? 1, 1)} ({totalElements ?? 0} total)
      </span>
      <div className="pagination-controls">
        <button
          type="button"
          className="btn btn-sm btn-secondary"
          disabled={page <= 0 || loading}
          onClick={() => onPageChange(Math.max(0, page - 1))}
        >
          Previous
        </button>
        <button
          type="button"
          className="btn btn-sm btn-secondary"
          disabled={last || loading}
          onClick={() => onPageChange(page + 1)}
        >
          Next
        </button>
      </div>
    </div>
  );
}
