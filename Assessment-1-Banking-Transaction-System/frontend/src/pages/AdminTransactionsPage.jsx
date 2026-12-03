import { useCallback, useEffect, useState } from 'react';
import { EyeIcon, RefreshIcon } from '../components/Icons';
import { PaginationBar } from '../components/PaginationBar';
import { getAdminTransactionById, getAdminTransactions } from '../services/api';
import { formatCurrency, formatTimestamp } from '../utils/formatters';

const INITIAL_FILTERS = {
  status: '',
  type: '',
  cardNumber: '',
  startDate: '',
  endDate: '',
  sortBy: 'timestamp',
  sortDir: 'desc',
  size: 10,
};

function normalizeDateTimeParam(value) {
  if (!value) return '';
  return value.length === 16 ? `${value}:00` : value;
}

export function AdminTransactionsPage() {
  const [filters, setFilters] = useState(INITIAL_FILTERS);
  const [appliedFilters, setAppliedFilters] = useState(INITIAL_FILTERS);
  const [page, setPage] = useState(0);
  const [data, setData] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const [selectedTx, setSelectedTx] = useState(null);
  const [detailLoading, setDetailLoading] = useState(false);
  const [detailError, setDetailError] = useState('');

  const loadTransactions = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const response = await getAdminTransactions({
        status: appliedFilters.status,
        type: appliedFilters.type,
        cardNumber: appliedFilters.cardNumber,
        startDate: normalizeDateTimeParam(appliedFilters.startDate),
        endDate: normalizeDateTimeParam(appliedFilters.endDate),
        page,
        size: appliedFilters.size,
        sortBy: appliedFilters.sortBy,
        sortDir: appliedFilters.sortDir,
      });
      setData(response);
    } catch (err) {
      setError(err.message || 'Failed to load transactions.');
    } finally {
      setLoading(false);
    }
  }, [appliedFilters, page]);

  useEffect(() => {
    loadTransactions();
  }, [loadTransactions]);

  const handleApplyFilters = (e) => {
    e.preventDefault();
    setPage(0);
    setAppliedFilters(filters);
  };

  const handleResetFilters = () => {
    setFilters(INITIAL_FILTERS);
    setAppliedFilters(INITIAL_FILTERS);
    setPage(0);
  };

  const handleViewDetails = async (transactionId) => {
    setDetailLoading(true);
    setDetailError('');
    setSelectedTx({ transaction_id: transactionId });
    try {
      const detail = await getAdminTransactionById(transactionId);
      setSelectedTx(detail);
    } catch (err) {
      setDetailError(err.message || 'Failed to load transaction details.');
    } finally {
      setDetailLoading(false);
    }
  };

  const rows = data?.content || [];

  return (
    <div className="page-stack">
      <div className="section-header">
        <div>
          <h2>Transaction Monitoring</h2>
          <p className="section-subtitle">Filter, sort, and inspect all system-wide transactions</p>
        </div>
        <button type="button" className="btn btn-secondary" onClick={loadTransactions} disabled={loading}>
          <RefreshIcon size={16} />
          <span>{loading ? 'Loading...' : 'Refresh'}</span>
        </button>
      </div>

      <form className="card filter-panel" onSubmit={handleApplyFilters}>
        <div className="filter-grid">
          <div className="form-group">
            <label htmlFor="admin-status">Status</label>
            <select
              id="admin-status"
              value={filters.status}
              onChange={(e) => setFilters((prev) => ({ ...prev, status: e.target.value }))}
            >
              <option value="">All Statuses</option>
              <option value="SUCCESS">SUCCESS</option>
              <option value="DECLINED">DECLINED</option>
            </select>
          </div>

          <div className="form-group">
            <label htmlFor="admin-type">Transaction Type</label>
            <select
              id="admin-type"
              value={filters.type}
              onChange={(e) => setFilters((prev) => ({ ...prev, type: e.target.value }))}
            >
              <option value="">All Types</option>
              <option value="WITHDRAW">WITHDRAW</option>
              <option value="TOPUP">TOPUP</option>
            </select>
          </div>

          <div className="form-group">
            <label htmlFor="admin-card">Card Number (Exact)</label>
            <input
              id="admin-card"
              type="text"
              placeholder="e.g. 4111111111111111"
              value={filters.cardNumber}
              onChange={(e) => setFilters((prev) => ({ ...prev, cardNumber: e.target.value }))}
            />
          </div>

          <div className="form-group">
            <label htmlFor="admin-start">Start Date</label>
            <input
              id="admin-start"
              type="datetime-local"
              value={filters.startDate}
              onChange={(e) => setFilters((prev) => ({ ...prev, startDate: e.target.value }))}
            />
          </div>

          <div className="form-group">
            <label htmlFor="admin-end">End Date</label>
            <input
              id="admin-end"
              type="datetime-local"
              value={filters.endDate}
              onChange={(e) => setFilters((prev) => ({ ...prev, endDate: e.target.value }))}
            />
          </div>

          <div className="form-group">
            <label htmlFor="admin-sort-by">Sort By</label>
            <select
              id="admin-sort-by"
              value={filters.sortBy}
              onChange={(e) => setFilters((prev) => ({ ...prev, sortBy: e.target.value }))}
            >
              <option value="timestamp">Timestamp</option>
              <option value="amount">Amount</option>
              <option value="status">Status</option>
              <option value="transactionType">Type</option>
              <option value="transactionId">Transaction ID</option>
            </select>
          </div>

          <div className="form-group">
            <label htmlFor="admin-sort-dir">Direction</label>
            <select
              id="admin-sort-dir"
              value={filters.sortDir}
              onChange={(e) => setFilters((prev) => ({ ...prev, sortDir: e.target.value }))}
            >
              <option value="desc">Descending</option>
              <option value="asc">Ascending</option>
            </select>
          </div>

          <div className="form-group">
            <label htmlFor="admin-page-size">Rows per Page</label>
            <select
              id="admin-page-size"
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
          <button type="button" className="btn btn-secondary" onClick={handleResetFilters}>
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
          <div className="loading-panel">Loading transactions...</div>
        ) : rows.length === 0 ? (
          <div className="empty-state">No transactions matched your current filters.</div>
        ) : (
          <>
            <div className="table-responsive">
              <table className="data-table">
                <thead>
                  <tr>
                    <th>Transaction ID</th>
                    <th>Masked Card Number</th>
                    <th>Transaction Type</th>
                    <th>Amount</th>
                    <th>Status</th>
                    <th>Timestamp</th>
                    <th>Decline Reason</th>
                    <th>View Details</th>
                  </tr>
                </thead>
                <tbody>
                  {rows.map((tx) => (
                    <tr key={tx.transaction_id}>
                      <td>#{tx.transaction_id}</td>
                      <td className="mono">{tx.card_number}</td>
                      <td className="uppercase">{tx.type || '—'}</td>
                      <td className="mono">{formatCurrency(tx.amount)}</td>
                      <td>
                        <span className={`badge ${tx.status === 'SUCCESS' ? 'badge-success' : 'badge-danger'}`}>
                          {tx.status}
                        </span>
                      </td>
                      <td>{formatTimestamp(tx.timestamp)}</td>
                      <td>{tx.decline_reason || '—'}</td>
                      <td>
                        <button
                          type="button"
                          className="btn btn-sm btn-secondary"
                          onClick={() => handleViewDetails(tx.transaction_id)}
                        >
                          <EyeIcon size={14} />
                          <span>Details</span>
                        </button>
                      </td>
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

      {selectedTx && (
        <div className="modal-backdrop" role="dialog" aria-modal="true" aria-labelledby="tx-detail-title">
          <div className="modal-card">
            <div className="modal-header">
              <h3 id="tx-detail-title" className="modal-title">
                Transaction #{selectedTx.transaction_id}
              </h3>
              <button
                type="button"
                className="btn btn-sm btn-secondary"
                onClick={() => setSelectedTx(null)}
              >
                Close
              </button>
            </div>

            {detailLoading ? (
              <div className="loading-panel">Loading transaction details...</div>
            ) : detailError ? (
              <div className="alert alert-error">{detailError}</div>
            ) : (
              <dl className="detail-list">
                <div>
                  <dt>Transaction ID</dt>
                  <dd>#{selectedTx.transaction_id}</dd>
                </div>
                <div>
                  <dt>Masked Card Number</dt>
                  <dd className="mono">{selectedTx.card_number}</dd>
                </div>
                <div>
                  <dt>Transaction Type</dt>
                  <dd className="uppercase">{selectedTx.type || '—'}</dd>
                </div>
                <div>
                  <dt>Amount</dt>
                  <dd className="mono">{formatCurrency(selectedTx.amount)}</dd>
                </div>
                <div>
                  <dt>Status</dt>
                  <dd>
                    <span className={`badge ${selectedTx.status === 'SUCCESS' ? 'badge-success' : 'badge-danger'}`}>
                      {selectedTx.status}
                    </span>
                  </dd>
                </div>
                <div>
                  <dt>Timestamp</dt>
                  <dd>{formatTimestamp(selectedTx.timestamp)}</dd>
                </div>
                <div>
                  <dt>Decline Reason</dt>
                  <dd>{selectedTx.decline_reason || 'None'}</dd>
                </div>
              </dl>
            )}
          </div>
        </div>
      )}
    </div>
  );
}
