import { useState } from 'react';
import { BankIcon, LogoutIcon, MenuIcon } from './Icons';
import { ConfirmModal } from './ConfirmModal';

export function SidebarLayout({ session, navItems, activePage, onNavigate, onLogout, portalLabel, children }) {
  const [mobileOpen, setMobileOpen] = useState(false);
  const [logoutConfirmOpen, setLogoutConfirmOpen] = useState(false);

  const handleSelectNav = (id) => {
    onNavigate(id);
    setMobileOpen(false);
  };

  return (
    <div className="app-shell">
      <aside className={`sidebar ${mobileOpen ? 'sidebar-open' : ''}`}>
        <div className="sidebar-brand">
          <div className="brand-mark">
            <BankIcon size={20} />
          </div>
          <div>
            <div className="brand-title">ApexBank</div>
            <div className="brand-subtitle">{portalLabel}</div>
          </div>
        </div>

        <nav className="sidebar-nav" aria-label="Primary navigation">
          {navItems.map((item) => {
            const Icon = item.icon;
            const isActive = activePage === item.id;
            return (
              <button
                key={item.id}
                type="button"
                className={`nav-item ${isActive ? 'nav-item-active' : ''}`}
                onClick={() => handleSelectNav(item.id)}
              >
                <Icon size={18} />
                <span>{item.label}</span>
              </button>
            );
          })}
        </nav>

        <div className="sidebar-footer">
          <div className="user-chip">
            <div className="user-avatar">
              {(session?.username || 'U').charAt(0).toUpperCase()}
            </div>
            <div className="user-meta">
              <div className="user-name">{session?.username}</div>
              <div className="user-role">{session?.role}</div>
            </div>
          </div>
          <button
            type="button"
            className="btn btn-ghost logout-btn"
            onClick={() => setLogoutConfirmOpen(true)}
          >
            <LogoutIcon size={18} />
            <span>Sign Out</span>
          </button>
        </div>
      </aside>

      {mobileOpen && (
        <div
          className="sidebar-overlay"
          onClick={() => setMobileOpen(false)}
          aria-hidden="true"
        />
      )}

      <div className="main-area">
        <header className="topbar">
          <button
            type="button"
            className="mobile-menu-btn"
            onClick={() => setMobileOpen((prev) => !prev)}
            aria-label="Toggle navigation menu"
          >
            <MenuIcon size={20} />
          </button>
          <div className="topbar-title">
            {navItems.find((item) => item.id === activePage)?.label || portalLabel}
          </div>
          <div className="topbar-right">
            <span className="role-pill">{session?.role === 'SUPER_ADMIN' ? 'Super Admin' : 'Customer'}</span>
          </div>
        </header>

        <main className="page-content">{children}</main>
      </div>

      <ConfirmModal
        open={logoutConfirmOpen}
        title="Confirm Sign Out"
        message="Are you sure you want to sign out of your banking session?"
        confirmLabel="Sign Out"
        onConfirm={() => {
          setLogoutConfirmOpen(false);
          onLogout();
        }}
        onCancel={() => setLogoutConfirmOpen(false)}
      />
    </div>
  );
}
