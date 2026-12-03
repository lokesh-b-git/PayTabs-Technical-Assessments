import { useCallback, useEffect, useState } from 'react';
import { RefreshIcon } from '../components/Icons';
import { PaginationBar } from '../components/PaginationBar';
import { getCustomerTransactions } from '../services/api';
import { formatCurrency, formatTimestamp } from '../utils/formatters';

const INITIAL_FILTERS = {
  status: '',
  type: '',
  sortDir: 'desc',
  size: 10,
};

export function CustomerTransactionsPage() {
  const [filters, setFilters] = useState(INITIAL_FILTERS);
  const [appliedFilters, setAppliedFilters] = useState(INITIAL_FILTERS);
  const [page, setPage] = useState(0);
  const [data, setData] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const loadHistory = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const response = await getCustomerTransactions({
        status: appliedFilters.status,
        type: appliedFilters.type,
        sortDir: appliedFilters.sortDir,
        page,
        size: appliedFilters.size,
      });
      setData(response);
    } catch (err) {
      setError(err.message || 'Failed to load transaction history.');
    } finally {
      setLoading(false);
    }
  }, [appliedFilters, page]);

  useEffect(() => {
    loadHistory();
  }, [loadHistory]);

  const handleApply = (e) => {
    e.preventDefault();
    setPage(0);
    setAppliedFilters(filters);
  };

  const handleReset = () => {
    setFilters(INITIAL_FILTERS);
    setAppliedFilters(INITIAL_FILTERS);
    setPage(0);
  };

  const rows = data?.content || [];

  return (
    <div className="page-stack">
      <div className="section-header">
        <div>
          <h2>Transaction History</h2>
          <p className="section-subtitle">Your recent withdrawals and top-ups</p>
        </div>
        <button type="button" className="btn btn-secondary" onClick={loadHistory} disabled={loading}>
          <RefreshIcon size={16} />
          <span>{loading ? 'Loading...' : 'Refresh'}</span>
        </button>
      </div>

      <form className="card filter-panel" onSubmit={handleApply}>
        <div className="filter-grid">
          <div className="form-group">
            <label htmlFor="cust-status">Status</label>
            <select
              id="cust-status"
              value={filters.status}
              onChange={(e) => setFilters((prev) => ({ ...prev, status: e.target.value }))}
            >
              <option value="">All Statuses</option>
              <option value="SUCCESS">SUCCESS</option>
              <option value="DECLINED">DECLINED</option>
            </select>
          </div>

          <div className="form-group">
            <label htmlFor="cust-type">Transaction Type</label>
            <select
              id="cust-type"
              value={filters.type}
              onChange={(e) => setFilters((prev) => ({ ...prev, type: e.target.value }))}
            >
              <option value="">All Types</option>
              <option value="WITHDRAW">WITHDRAW</option>
              <option value="TOPUP">TOPUP</option>
            </select>
          </div>

          <div className="form-group">
            <label htmlFor="cust-sort">Sort Order</label>
            <select
              id="cust-sort"
              value={filters.sortDir}
              onChange={(e) => setFilters((prev) => ({ ...prev, sortDir: e.target.value }))}
            >
              <option value="desc">Newest First</option>
              <option value="asc">Oldest First</option>
            </select>
          </div>

          <div className="form-group">
            <label htmlFor="cust-size">Rows per Page</label>
            <select
              id="cust-size"
              value={filters.size}
              onChange={(e) => setFilters((prev) => ({ ...prev, size: Number(e.target.value) }))}
            >
              <option value={10}>10</option>
              <option value={20}>20</option>
              <option value={50}>50</option>
            </select>
          </div>
        </div>

        <div className="filter-actions">
          <button type="button" className="btn btn-secondary" onClick={handleReset}>
            Reset
          </button>
          <button type="submit" className="btn btn-primary">
            Apply Filters
          </button>
        </div>
      </form>

      {error && (
        <div className="alert alert-error" role="alert">
          {error}
        </div>
      )}

      <div className="card table-card">
        {loading && !data ? (
          <div className="loading-panel">Loading transaction history...</div>
        ) : rows.length === 0 ? (
          <div className="empty-state">No transactions found for your account.</div>
        ) : (
          <>
            <div className="table-responsive">
              <table className="data-table">
                <thead>
                  <tr>
                    <th>Transaction ID</th>
                    <th>Transaction Type</th>
                    <th>Amount</th>
                    <th>Status</th>
                    <th>Date and Time</th>
                    <th>Decline Reason</th>
                  </tr>
                </thead>
                <tbody>
                  {rows.map((tx) => (
                    <tr key={tx.transaction_id}>
                      <td>#{tx.transaction_id}</td>
                      <td className="uppercase">{tx.type || '—'}</td>
                      <td className="mono">{formatCurrency(tx.amount)}</td>
                      <td>
                        <span className={`badge ${tx.status === 'SUCCESS' ? 'badge-success' : 'badge-danger'}`}>
                          {tx.status}
                        </span>
                      </td>
                      <td>{formatTimestamp(tx.timestamp)}</td>
                      <td>{tx.decline_reason || '—'}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>

            <PaginationBar
              page={data?.page ?? page}
              totalPages={data?.total_pages}
              totalElements={data?.total_elements}
              last={data?.last}
              loading={loading}
              onPageChange={setPage}
            />
          </>
        )}
      </div>
    </div>
  );
}
