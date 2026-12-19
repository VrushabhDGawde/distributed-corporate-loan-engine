import React, { useEffect, useState } from 'react';
import { apiRequest, SERVICE_URLS } from '../api';

export default function DisbursementPanel({ onNotify }) {
  const [limits, setLimits] = useState([]);
  const [orders, setOrders] = useState([]);
  const [corpId, setCorpId] = useState('');
  const [amountCr, setAmountCr] = useState(100);

  const loadData = async () => {
    try {
      const lim = await apiRequest(`${SERVICE_URLS.limit}/api/limits`);
      setLimits(lim);
      if (!corpId && lim.length > 0) setCorpId(lim[0].corpId);
    } catch {
      // limit-service optional
    }
    try {
      const ord = await apiRequest(`${SERVICE_URLS.disbursement}/api/disbursements`);
      setOrders(ord);
    } catch (err) {
      onNotify('danger', `Disbursement Service (8083) unreachable: ${err.message}`);
    }
  };

  useEffect(() => {
    loadData();
  }, []);

  const disburse = async (e) => {
    e.preventDefault();
    try {
      const res = await apiRequest(
        `${SERVICE_URLS.disbursement}/api/disbursements?corpId=${corpId}&amount=${amountCr}`,
        { method: 'POST' }
      );
      onNotify(res.status === 'COMPLETED' ? 'success' : 'danger', `${res.orderId}: ${res.status} - ${res.message}`);
      loadData();
    } catch (err) {
      onNotify('danger', `Disburse failed: ${err.message}`);
      loadData();
    }
  };

  const burst = async () => {
    if (!corpId) return;
    try {
      await apiRequest(
        `${SERVICE_URLS.disbursement}/api/disbursements/burst?corpId=${corpId}&amount=${amountCr}&count=10`,
        { method: 'POST' }
      );
      onNotify('success', `Fired 10 concurrent drawdowns for ${corpId} (Rate Limiter allows 3/10s).`);
      loadData();
    } catch (err) {
      onNotify('danger', `Burst failed: ${err.message}`);
      loadData();
    }
  };

  return (
    <div className="row g-4">
      <div className="col-md-4">
        <div className="card card-clean">
          <div className="card-header fw-bold">
            <i className="bi bi-send-check me-2 text-primary"></i>Request Loan Drawdown
          </div>
          <div className="card-body">
            <form onSubmit={disburse}>
              <div className="mb-3">
                <label className="form-label small fw-semibold">Corporate Borrower</label>
                {limits.length > 0 ? (
                  <select className="form-select" value={corpId} onChange={(e) => setCorpId(e.target.value)} required>
                    {limits.map((l) => (
                      <option key={l.corpId} value={l.corpId}>
                        {l.corpId} - {l.companyName} (₹{l.availableLimitCr} Cr)
                      </option>
                    ))}
                  </select>
                ) : (
                  <input
                    className="form-control"
                    placeholder="CORP-001"
                    value={corpId}
                    onChange={(e) => setCorpId(e.target.value)}
                    required
                  />
                )}
              </div>
              <div className="mb-3">
                <label className="form-label small fw-semibold">Amount (Cr)</label>
                <input
                  type="number"
                  className="form-control"
                  min="1"
                  value={amountCr}
                  onChange={(e) => setAmountCr(e.target.value)}
                  required
                />
              </div>
              <button type="submit" className="btn btn-primary w-100 fw-semibold">
                Disburse Loan
              </button>
            </form>
            <hr />
            <div className="small text-muted mb-2">Spam / Rate Limiter Test (Max 3 per 10s)</div>
            <button type="button" className="btn btn-outline-danger btn-sm w-100" onClick={burst}>
              Burst 10x{amountCr} Cr ({corpId || 'CORP-001'})
            </button>
          </div>
        </div>
      </div>

      <div className="col-md-8">
        <div className="card card-clean">
          <div className="card-header d-flex justify-content-between align-items-center">
            <span className="fw-bold">Disbursement Orders (disbursement_db)</span>
            <button className="btn btn-sm btn-outline-secondary" onClick={loadData}>
              <i className="bi bi-arrow-clockwise me-1"></i>Refresh
            </button>
          </div>
          <div className="card-body p-0">
            <table className="table table-hover mb-0">
              <thead className="table-light">
                <tr>
                  <th>Order ID</th>
                  <th>Corp ID</th>
                  <th>Amount</th>
                  <th>Status</th>
                  <th>Details</th>
                </tr>
              </thead>
              <tbody>
                {orders.length === 0 ? (
                  <tr>
                    <td colSpan="5" className="text-center text-muted py-4">
                      No disbursements yet.
                    </td>
                  </tr>
                ) : (
                  orders.map((o) => (
                    <tr key={o.orderId}>
                      <td className="fw-bold">{o.orderId}</td>
                      <td><span className="badge bg-dark">{o.corpId}</span></td>
                      <td className="fw-semibold">₹{o.amountCr} Cr</td>
                      <td>
                        <span className={`badge ${o.status === 'COMPLETED' ? 'bg-success' : 'bg-danger'}`}>
                          {o.status}
                        </span>
                      </td>
                      <td><small className="text-muted">{o.message}</small></td>
                    </tr>
                  ))
                )}
              </tbody>
            </table>
          </div>
        </div>
      </div>
    </div>
  );
}
