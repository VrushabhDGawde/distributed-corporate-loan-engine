import React, { useEffect, useState } from 'react';
import { apiRequest, SERVICE_URLS } from '../api';

export default function PaymentPanel({ onNotify }) {
  const [forceFail, setForceFail] = useState(false);
  const [delayMs, setDelayMs] = useState(0);
  const [history, setHistory] = useState([]);

  const loadPayments = async () => {
    try {
      const status = await apiRequest(`${SERVICE_URLS.payment}/api/payments/status`);
      setForceFail(status.forceFail);
      setDelayMs(status.delayMs);
      const list = await apiRequest(`${SERVICE_URLS.payment}/api/payments/history`);
      setHistory(list);
    } catch (err) {
      onNotify('danger', `Payment Service (8084) unreachable: ${err.message}`);
    }
  };

  useEffect(() => {
    loadPayments();
  }, []);

  const toggleFail = async () => {
    try {
      const res = await apiRequest(`${SERVICE_URLS.payment}/api/payments/toggle-fail`, { method: 'POST' });
      setForceFail(res.forceFail);
      onNotify(res.forceFail ? 'danger' : 'success', `RTGS Gateway is now ${res.forceFail ? 'DOWN' : 'HEALTHY'}`);
    } catch (err) {
      onNotify('danger', `Toggle failed: ${err.message}`);
    }
  };

  const saveDelay = async (e) => {
    e.preventDefault();
    try {
      const res = await apiRequest(`${SERVICE_URLS.payment}/api/payments/delay?ms=${delayMs}`, { method: 'POST' });
      setDelayMs(res.delayMs);
      onNotify('success', `RTGS delay set to ${res.delayMs} ms`);
    } catch (err) {
      onNotify('danger', `Set delay failed: ${err.message}`);
    }
  };

  return (
    <div>
      <div className="row g-3 mb-4">
        <div className="col-md-4">
          <div className="card card-clean p-3">
            <div className="text-muted small">Gateway Status</div>
            <div className={`fs-4 fw-bold ${forceFail ? 'text-danger' : 'text-success'}`}>
              {forceFail ? 'DOWN (500)' : 'HEALTHY'}
            </div>
          </div>
        </div>
        <div className="col-md-4">
          <div className="card card-clean p-3">
            <div className="text-muted small">Total RTGS Entries</div>
            <div className="fs-3 fw-bold text-primary">{history.length}</div>
          </div>
        </div>
        <div className="col-md-4">
          <div className="card card-clean p-3">
            <div className="text-muted small">Database</div>
            <div className="fs-5 fw-semibold text-success mt-1">
              <i className="bi bi-database-check me-1"></i> payment_db
            </div>
          </div>
        </div>
      </div>

      <div className="card card-clean mb-4">
        <div className="card-header fw-bold">RTGS Gateway Fault Controls (8084)</div>
        <div className="card-body d-flex flex-wrap gap-3 align-items-center">
          <div>
            <span className="me-2">Gateway Status:</span>
            <span className={`badge me-2 ${forceFail ? 'bg-danger' : 'bg-success'}`}>
              {forceFail ? 'FAILING (500 Error)' : 'HEALTHY'}
            </span>
            <button className={`btn btn-sm ${forceFail ? 'btn-success' : 'btn-danger'}`} onClick={toggleFail}>
              {forceFail ? 'Switch to HEALTHY' : 'Simulate Gateway DOWN'}
            </button>
          </div>

          <form onSubmit={saveDelay} className="d-flex align-items-center gap-2 ms-auto">
            <label className="form-label mb-0 small fw-semibold">Latency (ms):</label>
            <input
              type="number"
              className="form-control form-control-sm"
              style={{ width: '110px' }}
              value={delayMs}
              onChange={(e) => setDelayMs(e.target.value)}
            />
            <button type="submit" className="btn btn-sm btn-outline-primary">
              Set Delay
            </button>
          </form>
        </div>
      </div>

      <div className="card card-clean">
        <div className="card-header d-flex justify-content-between align-items-center">
          <span className="fw-bold">RTGS Settlement Ledger (payment_db)</span>
          <button className="btn btn-sm btn-outline-secondary" onClick={loadPayments}>
            <i className="bi bi-arrow-clockwise me-1"></i>Refresh
          </button>
        </div>
        <div className="card-body p-0">
          <table className="table table-hover mb-0">
            <thead className="table-light">
              <tr>
                <th>Txn ID</th>
                <th>Corp ID</th>
                <th>Amount</th>
                <th>Status</th>
                <th>Timestamp</th>
              </tr>
            </thead>
            <tbody>
              {history.length === 0 ? (
                <tr>
                  <td colSpan="5" className="text-center text-muted py-4">
                    No RTGS settlements yet (payment-service on 8084 not built yet).
                  </td>
                </tr>
              ) : (
                history.map((p) => (
                  <tr key={p.txnId}>
                    <td className="fw-bold">{p.txnId}</td>
                    <td><span className="badge bg-dark">{p.corpId}</span></td>
                    <td className="fw-semibold">₹{p.amountCr} Cr</td>
                    <td>
                      <span className={`badge ${p.status === 'SETTLED' ? 'bg-success' : 'bg-danger'}`}>
                        {p.status}
                      </span>
                    </td>
                    <td className="text-muted">{p.createdAt}</td>
                  </tr>
                ))
              )}
            </tbody>
          </table>
        </div>
      </div>
    </div>
  );
}
