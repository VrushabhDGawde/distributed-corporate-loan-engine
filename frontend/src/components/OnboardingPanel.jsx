import React, { useEffect, useState } from 'react';
import { apiRequest, SERVICE_URLS } from '../api';

export default function OnboardingPanel({ onNotify }) {
  const [users, setUsers] = useState([]);
  const [form, setForm] = useState({
    corpId: '',
    companyName: '',
    email: '',
    sanctionedLimitCr: 500
  });

  const loadUsers = async () => {
    try {
      const data = await apiRequest(`${SERVICE_URLS.onboarding}/api/users`);
      setUsers(data);
    } catch (err) {
      onNotify('danger', `Onboarding Service (8081) error: ${err.message}`);
    }
  };

  useEffect(() => {
    loadUsers();
  }, []);

  const handleSubmit = async (e) => {
    e.preventDefault();
    try {
      await apiRequest(`${SERVICE_URLS.onboarding}/api/users`, {
        method: 'POST',
        body: JSON.stringify({
          ...form,
          sanctionedLimitCr: Number(form.sanctionedLimitCr)
        })
      });
      onNotify('success', `Corporate borrower ${form.corpId.toUpperCase()} onboarded & published to Kafka!`);
      setForm({ corpId: '', companyName: '', email: '', sanctionedLimitCr: 500 });
      loadUsers();
    } catch (err) {
      onNotify('danger', `Create failed: ${err.message}`);
    }
  };

  const handleBulkOnboard = async () => {
    const start = performance.now();
    try {
      const res = await apiRequest(`${SERVICE_URLS.onboarding}/api/users/bulk?count=30`, {
        method: 'POST'
      });
      const ms = Math.round(performance.now() - start);
      onNotify('success', `[KAFKA BURST | ${ms} ms] ${res.message || 'Queued 30 corporate onboardings!'}`);
      loadUsers();
    } catch (err) {
      onNotify('danger', `Bulk onboard failed: ${err.message}`);
    }
  };

  const totalSanctioned = users.reduce((sum, u) => sum + (u.sanctionedLimitCr || 0), 0);

  return (
    <div>
      <div className="row g-3 mb-4">
        <div className="col-md-4">
          <div className="card card-clean p-3">
            <div className="text-muted small">Onboarded Corporates</div>
            <div className="fs-3 fw-bold text-dark">{users.length}</div>
          </div>
        </div>
        <div className="col-md-4">
          <div className="card card-clean p-3">
            <div className="text-muted small">Total Sanctioned Book</div>
            <div className="fs-3 fw-bold text-primary">₹{totalSanctioned} Cr</div>
          </div>
        </div>
        <div className="col-md-4">
          <div className="card card-clean p-3">
            <div className="text-muted small">Database</div>
            <div className="fs-5 fw-semibold text-success mt-1">
              <i className="bi bi-database-check me-1"></i> onboarding_db
            </div>
          </div>
        </div>
      </div>

      <div className="row g-4">
        <div className="col-md-4">
          <div className="card card-clean">
            <div className="card-header fw-bold">
              <i className="bi bi-plus-circle me-2 text-primary"></i>Onboard Corporate Borrower
            </div>
            <div className="card-body">
              <form onSubmit={handleSubmit}>
                <div className="mb-3">
                  <label className="form-label small fw-semibold">Corp ID</label>
                  <input
                    className="form-control"
                    placeholder="CORP-001"
                    value={form.corpId}
                    onChange={(e) => setForm({ ...form, corpId: e.target.value })}
                    required
                  />
                </div>
                <div className="mb-3">
                  <label className="form-label small fw-semibold">Company Name</label>
                  <input
                    className="form-control"
                    placeholder="Tata Motors Ltd"
                    value={form.companyName}
                    onChange={(e) => setForm({ ...form, companyName: e.target.value })}
                    required
                  />
                </div>
                <div className="mb-3">
                  <label className="form-label small fw-semibold">Treasury Email</label>
                  <input
                    type="email"
                    className="form-control"
                    placeholder="treasury@tatamotors.com"
                    value={form.email}
                    onChange={(e) => setForm({ ...form, email: e.target.value })}
                    required
                  />
                </div>
                <div className="mb-3">
                  <label className="form-label small fw-semibold">Sanctioned Limit (Cr)</label>
                  <input
                    type="number"
                    className="form-control"
                    min="1"
                    value={form.sanctionedLimitCr}
                    onChange={(e) => setForm({ ...form, sanctionedLimitCr: e.target.value })}
                    required
                  />
                </div>
                <button type="submit" className="btn btn-primary w-100 fw-semibold">
                  Save Corporate Borrower
                </button>
              </form>
              <hr />
              <div className="small text-muted mb-2">Partner Bank Bulk Import (Kafka Lag Test)</div>
              <button
                type="button"
                className="btn btn-outline-warning btn-sm w-100 fw-semibold"
                onClick={handleBulkOnboard}
              >
                <i className="bi bi-lightning-fill me-1"></i>Bulk Onboard 30 Corporates
              </button>
            </div>
          </div>
        </div>

        <div className="col-md-8">
          <div className="card card-clean">
            <div className="card-header d-flex justify-content-between align-items-center">
              <span className="fw-bold">Onboarded Corporates</span>
              <button className="btn btn-sm btn-outline-secondary" onClick={loadUsers}>
                <i className="bi bi-arrow-clockwise me-1"></i>Refresh
              </button>
            </div>
            <div className="card-body p-0">
              <table className="table table-hover mb-0">
                <thead className="table-light">
                  <tr>
                    <th>Corp ID</th>
                    <th>Company</th>
                    <th>Email</th>
                    <th>Sanctioned Limit</th>
                  </tr>
                </thead>
                <tbody>
                  {users.length === 0 ? (
                    <tr>
                      <td colSpan="4" className="text-center text-muted py-4">
                        No corporates onboarded yet.
                      </td>
                    </tr>
                  ) : (
                    users.map((u) => (
                      <tr key={u.corpId}>
                        <td><span className="badge bg-dark">{u.corpId}</span></td>
                        <td className="fw-semibold">{u.companyName}</td>
                        <td className="text-muted">{u.email}</td>
                        <td className="fw-bold text-primary">₹{u.sanctionedLimitCr} Cr</td>
                      </tr>
                    ))
                  )}
                </tbody>
              </table>
            </div>
          </div>
        </div>
      </div>
    </div>
  );
}
