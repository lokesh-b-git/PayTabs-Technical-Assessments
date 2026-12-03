import { useCallback, useEffect, useState } from 'react';
import './App.css';
import {
  AccountIcon,
  DashboardIcon,
  TopUpIcon,
  TransactionsIcon,
} from './components/Icons';
import { SidebarLayout } from './components/SidebarLayout';
import { AdminDashboardPage } from './pages/AdminDashboardPage';
import { AdminTransactionsPage } from './pages/AdminTransactionsPage';
import { CustomerDashboardPage } from './pages/CustomerDashboardPage';
import { CustomerTopUpPage } from './pages/CustomerTopUpPage';
import { CustomerTransactionsPage } from './pages/CustomerTransactionsPage';
import { LoginPage } from './pages/LoginPage';
import {
  clearSession,
  getCustomerAccount,
  getStoredSession,
  setUnauthorizedHandler,
} from './services/api';

const ADMIN_NAV = [
  { id: 'admin-dashboard', label: 'Admin Dashboard', icon: DashboardIcon },
  { id: 'admin-transactions', label: 'Transaction Monitoring', icon: TransactionsIcon },
];

const CUSTOMER_NAV = [
  { id: 'customer-account', label: 'Account Overview', icon: AccountIcon },
  { id: 'customer-transactions', label: 'Transaction History', icon: TransactionsIcon },
  { id: 'customer-topup', label: 'Top-Up Funds', icon: TopUpIcon },
];

function defaultPageForRole(role) {
  return role === 'SUPER_ADMIN' ? 'admin-dashboard' : 'customer-account';
}

function App() {
  const [session, setSession] = useState(() => getStoredSession());
  const [activePage, setActivePage] = useState(() =>
    session ? defaultPageForRole(session.role) : 'login'
  );
  const [authNotice, setAuthNotice] = useState('');

  const [customerAccount, setCustomerAccount] = useState(null);
  const [accountLoading, setAccountLoading] = useState(false);
  const [accountError, setAccountError] = useState('');

  const handleLogout = useCallback((notice = '') => {
    clearSession();
    setSession(null);
    setCustomerAccount(null);
    setAccountError('');
    setActivePage('login');
    setAuthNotice(notice);
  }, []);

  useEffect(() => {
    setUnauthorizedHandler((message) => {
      handleLogout(message);
    });
    return () => setUnauthorizedHandler(null);
  }, [handleLogout]);

  const loadCustomerAccount = useCallback(async () => {
    if (!session || session.role !== 'CUSTOMER') return;
    setAccountLoading(true);
    setAccountError('');
    try {
      const data = await getCustomerAccount();
      setCustomerAccount(data);
    } catch (err) {
      setAccountError(err.message || 'Failed to load account details.');
    } finally {
      setAccountLoading(false);
    }
  }, [session]);

  useEffect(() => {
    if (session?.role === 'CUSTOMER') {
      loadCustomerAccount();
    }
  }, [session, loadCustomerAccount]);

  const handleLoginSuccess = (newSession) => {
    setAuthNotice('');
    setSession(newSession);
    setActivePage(defaultPageForRole(newSession.role));
  };

  const handleNavigate = (targetPage) => {
    if (!session) {
      setActivePage('login');
      return;
    }
    if (session.role === 'SUPER_ADMIN' && targetPage.startsWith('admin-')) {
      setActivePage(targetPage);
    } else if (session.role === 'CUSTOMER' && targetPage.startsWith('customer-')) {
      setActivePage(targetPage);
    }
  };

  if (!session) {
    return <LoginPage onLoginSuccess={handleLoginSuccess} initialNotice={authNotice} />;
  }

  if (session.role === 'SUPER_ADMIN') {
    const safePage = activePage.startsWith('admin-') ? activePage : 'admin-dashboard';
    return (
      <SidebarLayout
        session={session}
        navItems={ADMIN_NAV}
        activePage={safePage}
        onNavigate={handleNavigate}
        onLogout={() => handleLogout('')}
        portalLabel="Admin Console"
      >
        {safePage === 'admin-dashboard' && (
          <AdminDashboardPage onOpenTransactions={() => handleNavigate('admin-transactions')} />
        )}
        {safePage === 'admin-transactions' && <AdminTransactionsPage />}
      </SidebarLayout>
    );
  }

  if (session.role === 'CUSTOMER') {
    const safePage = activePage.startsWith('customer-') ? activePage : 'customer-account';
    return (
      <SidebarLayout
        session={session}
        navItems={CUSTOMER_NAV}
        activePage={safePage}
        onNavigate={handleNavigate}
        onLogout={() => handleLogout('')}
        portalLabel="Customer Banking"
      >
        {safePage === 'customer-account' && (
          <CustomerDashboardPage
            account={customerAccount}
            loading={accountLoading}
            error={accountError}
            onRefresh={loadCustomerAccount}
            onGoToTopUp={() => handleNavigate('customer-topup')}
            onGoToHistory={() => handleNavigate('customer-transactions')}
          />
        )}
        {safePage === 'customer-transactions' && <CustomerTransactionsPage />}
        {safePage === 'customer-topup' && (
          <CustomerTopUpPage account={customerAccount} onTopUpSuccess={loadCustomerAccount} />
        )}
      </SidebarLayout>
    );
  }

  return <LoginPage onLoginSuccess={handleLoginSuccess} initialNotice="Unsupported role. Please sign in again." />;
}

export default App;
