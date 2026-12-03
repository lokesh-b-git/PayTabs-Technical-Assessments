import { useCallback, useEffect, useState } from 'react';
import { RefreshIcon } from '../components/Icons';
import { getAdminDashboard } from '../services/api';
import { formatCurrency } from '../utils/formatters';

export function AdminDashboardPage({ onOpenTransactions }) {
  const [summary, setSummary] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const loadDashboard = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const data = await getAdminDashboard();
      setSummary(data);
    } catch (err) {
      setError(err.message || 'Failed to load dashboard summary.');
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    loadDashboard();
  }, [loadDashboard]);

  return (
    <div className="page-stack">
      <div className="section-header">
        <div>
          <h2>Executive Overview</h2>
          <p className="section-subtitle">Real-time transaction metrics and registered customer activity</p>
        </div>
        <div className="header-actions">
          <button type="button" className="btn btn-secondary" onClick={loadDashboard} disabled={loading}>
            <RefreshIcon size={16} />
            <span>{loading ? 'Refreshing...' : 'Refresh'}</span>
          </button>
          <button type="button" className="btn btn-primary" onClick={onOpenTransactions}>
            Monitor Transactions
          </button>
        </div>
      </div>

      {error && (
        <div className="alert alert-error" role="alert">
          {error}
        </div>
      )}

      {loading && !summary ? (
        <div className="loading-panel">Loading dashboard metrics...</div>
      ) : summary ? (
        <div className="stats-grid">
          <div className="stat-card">
            <span className="stat-label">Total Transactions</span>
            <strong className="stat-value">{summary.total_transactions}</strong>
          </div>
          <div className="stat-card stat-success">
            <span className="stat-label">Successful Transactions</span>
            <strong className="stat-value">{summary.successful_transactions}</strong>
          </div>
          <div className="stat-card stat-danger">
            <span className="stat-label">Declined Transactions</span>
            <strong className="stat-value">{summary.declined_transactions}</strong>
          </div>
          <div className="stat-card">
            <span className="stat-label">Total Withdrawal Amount</span>
            <strong className="stat-value">{formatCurrency(summary.total_withdrawal_amount)}</strong>
          </div>
          <div className="stat-card">
            <span className="stat-label">Total Top-Up Amount</span>
            <strong className="stat-value">{formatCurrency(summary.total_topup_amount)}</strong>
          </div>
          <div className="stat-card">
            <span className="stat-label">Registered Customers</span>
            <strong className="stat-value">{summary.registered_customers}</strong>
          </div>
        </div>
      ) : null}
    </div>
  );
}
