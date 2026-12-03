import { RefreshIcon } from '../components/Icons';
import { formatCurrency } from '../utils/formatters';

export function CustomerDashboardPage({ account, loading, error, onRefresh, onGoToTopUp, onGoToHistory }) {
  return (
    <div className="page-stack">
      <div className="section-header">
        <div>
          <h2>Account Overview</h2>
          <p className="section-subtitle">Your linked card and current available balance</p>
        </div>
        <div className="header-actions">
          <button type="button" className="btn btn-secondary" onClick={onRefresh} disabled={loading}>
            <RefreshIcon size={16} />
            <span>{loading ? 'Refreshing...' : 'Refresh'}</span>
          </button>
          <button type="button" className="btn btn-primary" onClick={onGoToTopUp}>
            Top Up Account
          </button>
        </div>
      </div>

      {error && (
        <div className="alert alert-error" role="alert">
          {error}
        </div>
      )}

      {loading && !account ? (
        <div className="loading-panel">Loading account details...</div>
      ) : account ? (
        <>
          <div className="account-hero card">
            <div className="hero-left">
              <span className="hero-label">Current Account Balance</span>
              <div className="hero-balance">{formatCurrency(account.current_balance)}</div>
              <div className="hero-meta">
                <span>Card: <strong className="mono">{account.card_number}</strong></span>
                <span className={`badge ${account.account_status === 'ACTIVE' ? 'badge-success' : 'badge-danger'}`}>
                  {account.account_status}
                </span>
              </div>
            </div>
            <div className="hero-right">
              <dl className="account-details-grid">
                <div>
                  <dt>Customer Name</dt>
                  <dd>{account.customer_name}</dd>
                </div>
                <div>
                  <dt>Customer ID</dt>
                  <dd className="mono">{account.customer_id}</dd>
                </div>
                <div>
                  <dt>Masked Card Number</dt>
                  <dd className="mono">{account.card_number}</dd>
                </div>
                <div>
                  <dt>Account Status</dt>
                  <dd>{account.account_status}</dd>
                </div>
              </dl>
            </div>
          </div>

          <div className="card quick-links-card">
            <div>
              <h3>Manage Your Account</h3>
              <p className="section-subtitle">
                View your full paginated transaction history or top up your card balance.
              </p>
            </div>
            <div className="header-actions">
              <button type="button" className="btn btn-secondary" onClick={onGoToHistory}>
                View Transaction History
              </button>
              <button type="button" className="btn btn-primary" onClick={onGoToTopUp}>
                Make a Top-Up
              </button>
            </div>
          </div>
        </>
      ) : null}
    </div>
  );
}
