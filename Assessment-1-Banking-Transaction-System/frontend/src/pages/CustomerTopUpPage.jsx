import { useState } from 'react';
import { submitCustomerTopUp } from '../services/api';
import { formatCurrency } from '../utils/formatters';

export function CustomerTopUpPage({ account, onTopUpSuccess }) {
  const [cardNumber, setCardNumber] = useState('');
  const [pin, setPin] = useState('');
  const [amount, setAmount] = useState('');
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState('');
  const [result, setResult] = useState(null);

  const handleSubmit = async (e) => {
    e.preventDefault();
    setError('');
    setResult(null);

    const trimmedCard = cardNumber.trim();
    const numericAmount = Number(amount);

    if (!trimmedCard) {
      setError('Card number is required.');
      return;
    }
    if (!pin.trim()) {
      setError('PIN is required.');
      return;
    }
    if (!amount || Number.isNaN(numericAmount) || numericAmount <= 0) {
      setError('Amount must be greater than zero.');
      return;
    }

    setLoading(true);
    try {
      const response = await submitCustomerTopUp({
        card_number: trimmedCard,
        pin,
        amount: numericAmount,
      });
      setPin('');
      setResult(response);
      if (response.status === 'SUCCESS') {
        setAmount('');
        await onTopUpSuccess();
      }
    } catch (err) {
      setPin('');
      setError(err.message || 'Top-up request failed.');
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="page-stack">
      <div className="section-header">
        <div>
          <h2>Card Top-Up</h2>
          <p className="section-subtitle">Add funds to your verified banking card</p>
        </div>
        {account && (
          <div className="balance-pill">
            Current Balance: <strong>{formatCurrency(account.current_balance)}</strong>
          </div>
        )}
      </div>

      <div className="card form-card">
        {error && (
          <div className="alert alert-error" role="alert">
            {error}
          </div>
        )}

        {result && result.status === 'SUCCESS' && (
          <div className="alert alert-success" role="status">
            Top-up successful (Transaction #{result.transaction_id}). Updated balance:{' '}
            <strong>{formatCurrency(result.balance)}</strong>
          </div>
        )}

        {result && result.status === 'DECLINED' && (
          <div className="alert alert-error" role="alert">
            Top-up declined: <strong>{result.decline_reason}</strong>
          </div>
        )}

        <form onSubmit={handleSubmit} className="topup-form" noValidate>
          <div className="form-group">
            <label htmlFor="topup-card">Card Number</label>
            <input
              id="topup-card"
              type="text"
              inputMode="numeric"
              maxLength={19}
              placeholder="Enter your 16-digit card number"
              value={cardNumber}
              onChange={(e) => setCardNumber(e.target.value)}
              disabled={loading}
              required
            />
          </div>

          <div className="form-group">
            <label htmlFor="topup-pin">Card PIN</label>
            <input
              id="topup-pin"
              type="password"
              inputMode="numeric"
              maxLength={12}
              placeholder="Enter your card PIN"
              value={pin}
              onChange={(e) => setPin(e.target.value)}
              autoComplete="off"
              disabled={loading}
              required
            />
          </div>

          <div className="form-group">
            <label htmlFor="topup-amount">Amount (USD)</label>
            <input
              id="topup-amount"
              type="number"
              step="0.01"
              min="0.01"
              placeholder="e.g. 500.00"
              value={amount}
              onChange={(e) => setAmount(e.target.value)}
              disabled={loading}
              required
            />
          </div>

          <button type="submit" className="btn btn-primary" disabled={loading}>
            {loading ? 'Processing Top-Up...' : 'Submit Top-Up'}
          </button>
        </form>
      </div>
    </div>
  );
}
