import React, { useEffect, useState } from 'react';
import { apiRequest, SERVICE_URLS } from '../api';

export default function LimitPanel({ onNotify }) {
  const [limits, setLimits] = useState([]);

  const loadLimits = async () => {
    try {
      const data = await apiRequest(`${SERVICE_URLS.limit}/api/limits`);
      setLimits(data);
    } catch (err) {
      onNotify('danger', `Limit Service (8082) unreachable: ${err.message}`);
    }
  };

  useEffect(() => {
    loadLimits();
  }, []);

  const deduct = async (corpId, amount) => {
    try {
      const res = await apiRequest(
        `${SERVICE_URLS.limit}/api/limits/${corpId}/deduct?amount=${amount}`,
        { method: 'POST' }
      );
      onNotify('success', `Deducted ₹${amount} Cr from ${corpId}. Available: ₹${res.availableLimitCr} Cr`);
      loadLimits();
    } catch (err) {
      onNotify('danger', `Deduct failed: ${err.message}`);
      loadLimits();
    }
  };

  const resetAll = async () => {
    try {
      await apiRequest(`${SERVICE_URLS.limit}/api/limits/reset-lua`, { method: 'POST' });
      onNotify('success', 'All credit limits reset in Postgres + Redis.');
      loadLimits();
    } catch (err) {
      onNotify('danger', `Reset failed: ${err.message}`);
    }
  };

  const totalAvail = limits.reduce((s, l) => s + (l.availableLimitCr || 0), 0);

  return (
    <div>
      <div className="row g-3 mb-4">
        <div className="col-md-4">
          <div className="card card-clean p-3">
            <div className="text-muted small">Active Credit Facilities</div>
            <div className="fs-3 fw-bold text-dark">{limits.length}</div>
          </div>
        </div>
        <div className="col-md-4">
          <div className="card card-clean p-3">
            <div className="text-muted small">Total Available Limit</div>
            <div className="fs-3 fw-bold text-success">₹{totalAvail} Cr</div>
          </div>
        </div>
        <div className="col-md-4">
          <div className="card card-clean p-3">
            <div className="text-muted small">Database</div>
            <div className="fs-5 fw-semibold text-primary mt-1">
              <i className="bi bi-database-check me-1"></i> limit_db
            </div>
          </div>
        </div>
      </div>

      <div className="card card-clean">
        <div className="card-header d-flex justify-content-between align-items-center">
          <span className="fw-bold">Corporate Credit Facilities</span>
          <div className="d-flex gap-2">
            <button className="btn btn-sm btn-outline-secondary" onClick={loadLimits}>
              <i className="bi bi-arrow-clockwise me-1"></i>Refresh
            </button>
            <button className="btn btn-sm btn-outline-dark" onClick={resetAll}>
              Reset All Limits
            </button>
          </div>
        </div>
        <div className="card-body p-0">
          <table className="table table-hover mb-0">
            <thead className="table-light">
              <tr>
                <th>Corp ID</th>
                <th>Company</th>
                <th>Sanctioned</th>
                <th>Available</th>
                <th>Utilization</th>
                <th>Quick Action</th>
              </tr>
            </thead>
            <tbody>
              {limits.length === 0 ? (
                <tr>
                  <td colSpan="6" className="text-center text-muted py-4">
                    No credit facilities found.
                  </td>
                </tr>
              ) : (
                limits.map((l) => {
                  const pct = l.sanctionedLimitCr > 0
                    ? Math.round(((l.sanctionedLimitCr - l.availableLimitCr) / l.sanctionedLimitCr) * 100)
                    : 0;
                  return (
                    <tr key={l.corpId}>
                      <td><span className="badge bg-dark">{l.corpId}</span></td>
                      <td className="fw-semibold">{l.companyName}</td>
                      <td>₹{l.sanctionedLimitCr} Cr</td>
                      <td className={l.availableLimitCr <= 0 ? 'text-danger fw-bold' : 'text-success fw-bold'}>
                        ₹{l.availableLimitCr} Cr
                      </td>
                      <td style={{ width: 160 }}>
                        <div className="progress" style={{ height: 8 }}>
                          <div
                            className={`progress-bar ${pct >= 80 ? 'bg-danger' : 'bg-primary'}`}
                            style={{ width: `${Math.min(100, Math.max(0, pct))}%` }}
                          />
                        </div>
                        <small className="text-muted">{pct}% used</small>
                      </td>
                      <td>
                        <button className="btn btn-sm btn-outline-primary" onClick={() => deduct(l.corpId, 100)}>
                          Drawdown -₹100 Cr
                        </button>
                      </td>
                    </tr>
                  );
                })
              )}
            </tbody>
          </table>
        </div>
      </div>
    </div>
  );
}
