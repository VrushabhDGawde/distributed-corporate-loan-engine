import React, { useState } from 'react';
import { apiRequest, SERVICE_URLS } from '../api';

export default function AuthPage({ onLoginSuccess }) {
  const [mode, setMode] = useState('login');
  const [form, setForm] = useState({ username: '', email: '', password: '' });
  const [error, setError] = useState('');
  const [loading, setLoading] = useState(false);

  const handleSubmit = async (e) => {
    e.preventDefault();
    setError('');
    setLoading(true);
    try {
      const endpoint = mode === 'login' ? '/api/auth/login' : '/api/auth/register';
      const payload =
        mode === 'login'
          ? { username: form.username, password: form.password }
          : { username: form.username, email: form.email, password: form.password };

      const data = await apiRequest(`${SERVICE_URLS.onboarding}${endpoint}`, {
        method: 'POST',
        body: JSON.stringify(payload)
      });
      onLoginSuccess(data);
    } catch (err) {
      setError(err.message);
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="auth-wrapper d-flex align-items-center justify-content-center p-3">
      <div className="card auth-card p-4">
        <div className="text-center mb-4">
          <div className="d-inline-flex align-items-center justify-content-center bg-primary bg-opacity-10 text-primary rounded-circle mb-2" style={{ width: 52, height: 52 }}>
            <i className="bi bi-bank2 fs-4"></i>
          </div>
          <h4 className="fw-bold mb-1">CorpLoan Portal</h4>
          <p className="text-muted small mb-0">Corporate Banking Microservices Lab</p>
        </div>

        <ul className="nav nav-pills lab-subnav nav-fill mb-4">
          <li className="nav-item">
            <button
              type="button"
              className={`nav-link ${mode === 'login' ? 'active' : ''}`}
              onClick={() => { setMode('login'); setError(''); }}
            >
              Sign In
            </button>
          </li>
          <li className="nav-item">
            <button
              type="button"
              className={`nav-link ${mode === 'register' ? 'active' : ''}`}
              onClick={() => { setMode('register'); setError(''); }}
            >
              Register
            </button>
          </li>
        </ul>

        {error && (
          <div className="alert alert-danger py-2 small" role="alert">
            <i className="bi bi-exclamation-circle me-1"></i> {error}
          </div>
        )}

        <form onSubmit={handleSubmit}>
          <div className="mb-3">
            <label className="form-label small fw-semibold">Username</label>
            <input
              className="form-control"
              placeholder="e.g. vrushabh"
              value={form.username}
              onChange={(e) => setForm({ ...form, username: e.target.value })}
              required
            />
          </div>

          {mode === 'register' && (
            <div className="mb-3">
              <label className="form-label small fw-semibold">Work Email</label>
              <input
                type="email"
                className="form-control"
                placeholder="vrushabh@bank.com"
                value={form.email}
                onChange={(e) => setForm({ ...form, email: e.target.value })}
                required
              />
            </div>
          )}

          <div className="mb-4">
            <label className="form-label small fw-semibold">Password</label>
            <input
              type="password"
              className="form-control"
              placeholder="••••••••"
              value={form.password}
              onChange={(e) => setForm({ ...form, password: e.target.value })}
              required
              minLength={4}
            />
          </div>

          <button type="submit" className="btn btn-primary w-100 py-2 fw-semibold" disabled={loading}>
            {loading ? 'Please wait...' : mode === 'login' ? 'Sign In' : 'Create Banker Account'}
          </button>
        </form>

        <div className="text-center mt-3">
          <small className="text-muted">Secured by Spring Security + JWT (Port 8081)</small>
        </div>
      </div>
    </div>
  );
}
