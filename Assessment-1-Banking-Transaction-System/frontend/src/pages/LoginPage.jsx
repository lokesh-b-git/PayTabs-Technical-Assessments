import { useState } from 'react';
import { BankIcon } from '../components/Icons';
import { loginUser, saveSession } from '../services/api';

export function LoginPage({ onLoginSuccess, initialNotice }) {
  const [username, setUsername] = useState('');
  const [password, setPassword] = useState('');
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState(initialNotice || '');

  const handleSubmit = async (e) => {
    e.preventDefault();
    setError('');

    if (!username.trim() || !password) {
      setError('Please enter both username and password.');
      return;
    }

    setLoading(true);
    try {
      const authData = await loginUser(username.trim(), password);
      const session = saveSession(authData);
      setPassword('');
      onLoginSuccess(session);
    } catch (err) {
      setError(err.message || 'Authentication failed. Please check your credentials.');
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="login-page">
      <div className="login-card">
        <div className="login-header">
          <div className="login-logo">
            <BankIcon size={26} />
          </div>
          <h1>ApexBank Portal</h1>
          <p>Secure Banking Transaction Processing System</p>
        </div>

        {error && (
          <div className="alert alert-error" role="alert">
            {error}
          </div>
        )}

        <form onSubmit={handleSubmit} className="login-form" noValidate>
          <div className="form-group">
            <label htmlFor="login-username">Username</label>
            <input
              id="login-username"
              type="text"
              value={username}
              onChange={(e) => setUsername(e.target.value)}
              placeholder="Enter your username"
              autoComplete="username"
              disabled={loading}
              required
            />
          </div>

          <div className="form-group">
            <label htmlFor="login-password">Password</label>
            <input
              id="login-password"
              type="password"
              value={password}
              onChange={(e) => setPassword(e.target.value)}
              placeholder="Enter your password"
              autoComplete="current-password"
              disabled={loading}
              required
            />
          </div>

          <button type="submit" className="btn btn-primary btn-full" disabled={loading}>
            {loading ? 'Signing in...' : 'Sign In'}
          </button>
        </form>

        <div className="login-footer-hint">
          <div className="hint-title">Development Accounts</div>
          <div className="hint-grid">
            <span><strong>Super Admin:</strong> admin / admin123</span>
            <span><strong>Customer 1:</strong> alice / alice123</span>
            <span><strong>Customer 2:</strong> bob / bob123</span>
          </div>
        </div>
      </div>
    </div>
  );
}
