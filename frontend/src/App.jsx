import React, { useState } from 'react';
import { clearAuth, getStoredAuth, saveAuth } from './api';
import AuthPage from './components/AuthPage';
import OnboardingPanel from './components/OnboardingPanel';
import LimitPanel from './components/LimitPanel';
import DisbursementPanel from './components/DisbursementPanel';
import PaymentPanel from './components/PaymentPanel';

const TABS = [
  { id: 'onboarding', label: 'Onboarding', port: '8081', icon: 'bi-building-add' },
  { id: 'limit', label: 'Credit Limits', port: '8082', icon: 'bi-speedometer2' },
  { id: 'disbursement', label: 'Disbursement', port: '8083', icon: 'bi-cash-stack' },
  { id: 'payment', label: 'RTGS Ledger', port: '8084', icon: 'bi-arrow-left-right' }
];

export default function App() {
  const [auth, setAuth] = useState(() => getStoredAuth());
  const [activeTab, setActiveTab] = useState('onboarding');
  const [alert, setAlert] = useState(null);

  const notify = (type, text) => setAlert({ type, text });

  const handleLoginSuccess = (data) => {
    saveAuth(data);
    setAuth(data);
    notify('success', `Welcome back, ${data.username}!`);
  };

  const handleLogout = () => {
    clearAuth();
    setAuth(null);
    setAlert(null);
  };

  if (!auth) {
    return <AuthPage onLoginSuccess={handleLoginSuccess} />;
  }

  const currentTab = TABS.find((t) => t.id === activeTab);

  return (
    <div className="d-flex">
      <aside className="sidebar d-flex flex-column p-3">
        <div className="d-flex align-items-center gap-2 px-2 py-3 mb-2 border-bottom border-secondary border-opacity-25">
          <div className="bg-primary rounded-3 d-flex align-items-center justify-content-center" style={{ width: 38, height: 38 }}>
            <i className="bi bi-bank2 fs-5"></i>
          </div>
          <div>
            <div className="fw-bold lh-1">CorpLoan</div>
            <small className="text-muted" style={{ fontSize: '0.73rem' }}>Corporate Banking</small>
          </div>
        </div>

        <div className="flex-grow-1">
          <div className="sidebar-section-label">Microservices</div>
          <div className="d-flex flex-column gap-1">
            {TABS.map((t) => (
              <button
                key={t.id}
                type="button"
                className={`nav-btn d-flex align-items-center justify-content-between ${activeTab === t.id ? 'active' : ''}`}
                onClick={() => { setAlert(null); setActiveTab(t.id); }}
              >
                <span>
                  <i className={`bi ${t.icon} me-2`}></i>
                  {t.label}
                </span>
                <span
                  className={`badge ${activeTab === t.id ? 'bg-primary text-dark' : 'bg-light text-muted border'}`}
                  style={{ fontSize: '0.68rem' }}
                >
                  {t.port}
                </span>
              </button>
            ))}
          </div>
        </div>

        <div className="pt-3 border-top border-secondary border-opacity-25 px-2">
          <div className="small fw-semibold">{auth.username}</div>
          <div className="text-muted mb-2" style={{ fontSize: '0.75rem' }}>{auth.email}</div>
          <button className="btn btn-sm btn-outline-light w-100" onClick={handleLogout}>
            <i className="bi bi-box-arrow-right me-1"></i> Logout
          </button>
        </div>
      </aside>

      <div className="flex-grow-1 d-flex flex-column min-vh-100">
        <header className="topbar px-4 py-3 d-flex align-items-center justify-content-between">
          <div className="d-flex align-items-center gap-2">
            <i className={`bi ${currentTab.icon} text-primary fs-5`}></i>
            <h5 className="mb-0 fw-bold">{currentTab.label}</h5>
            <span className="badge bg-light text-muted border">Port {currentTab.port}</span>
          </div>
          <div className="d-flex align-items-center gap-2">
            <a href="http://localhost:8080" target="_blank" rel="noreferrer" className="btn btn-sm btn-outline-secondary">
              <i className="bi bi-database me-1"></i>Adminer
            </a>
            <a href="http://localhost:8090" target="_blank" rel="noreferrer" className="btn btn-sm btn-outline-secondary">
              <i className="bi bi-diagram-3 me-1"></i>Kafka UI
            </a>
            <span className="badge bg-primary bg-opacity-10 text-primary px-3 py-2">
              <i className="bi bi-shield-lock me-1"></i>{auth.role}
            </span>
          </div>
        </header>

        <main className="p-4 flex-grow-1">
          {alert && (
            <div className={`alert alert-${alert.type} alert-dismissible shadow-sm mb-4`} role="alert">
              {alert.text}
              <button type="button" className="btn-close" onClick={() => setAlert(null)} />
            </div>
          )}

          {activeTab === 'onboarding' && <OnboardingPanel onNotify={notify} />}
          {activeTab === 'limit' && <LimitPanel onNotify={notify} />}
          {activeTab === 'disbursement' && <DisbursementPanel onNotify={notify} />}
          {activeTab === 'payment' && <PaymentPanel onNotify={notify} />}
        </main>
      </div>
    </div>
  );
}
