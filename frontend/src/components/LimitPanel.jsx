import React, { useEffect, useState } from 'react';
import { apiRequest, SERVICE_URLS } from '../api';

export default function LimitPanel({ onNotify }) {
  const [limits, setLimits] = useState([]);
  const [mode, setMode] = useState('lock'); // 'lock' | 'lua'
  const [scenarioTab, setScenarioTab] = useState('cache'); // 'cache' | 'fencing'
  const [targetCorp, setTargetCorp] = useState('CORP-001');
  const [lastOutput, setLastOutput] = useState(null);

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

  const runAction = async (label, url, method, evaluate) => {
    const start = performance.now();
    try {
      const res = await apiRequest(url, method ? { method } : undefined);
      const ms = Math.round(performance.now() - start);
      setLastOutput({ label, elapsedMs: ms, data: res });
      const { type, text } = evaluate(res, ms);
      onNotify(type, text);
      loadLimits();
    } catch (err) {
      const ms = Math.round(performance.now() - start);
      onNotify('danger', `[${label} | ${ms} ms] ${err.message}`);
      loadLimits();
    }
  };

  const deduct = (corpId, amount) => {
    const ep = mode === 'lua' ? 'deduct-lua' : 'deduct';
    runAction(mode.toUpperCase(), `${SERVICE_URLS.limit}/api/limits/${corpId}/${ep}?amount=${amount}`, 'POST', (res, ms) => ({
      type: 'success',
      text: `[${mode.toUpperCase()} | ${ms} ms] Deducted ₹${amount} Cr from ${corpId}. Available: ₹${res.availableLimitCr} Cr`
    }));
  };

  const triggerRace = (corpId) => {
    const ep = mode === 'lua' ? 'race-lua' : 'race';
    runAction(`${mode.toUpperCase()} RACE`, `${SERVICE_URLS.limit}/api/limits/${corpId}/${ep}?amount=100&threads=10`, 'POST', (res, ms) => ({
      type: res.oversold ? 'danger' : 'success',
      text: `[${mode.toUpperCase()} | ${ms} ms] ${res.message}`
    }));
  };

  const resetAll = () => {
    const ep = mode === 'lua' ? 'reset-lua' : 'reset';
    runAction('RESET', `${SERVICE_URLS.limit}/api/limits/${ep}`, 'POST', (_, ms) => ({
      type: 'success',
      text: `[RESET | ${ms} ms] Limits reset (${mode === 'lua' ? 'Postgres + Redis' : 'Postgres'}).`
    }));
  };

  const totalAvail = limits.reduce((s, l) => s + (l.availableLimitCr || 0), 0);

  return (
    <div className="d-flex flex-column gap-4">
      <div className="row g-3">
        <div className="col-md-4">
          <div className="card card-clean p-3">
            <div className="text-muted small">Active Credit Facilities</div>
            <div className="fs-3 fw-bold">{limits.length}</div>
          </div>
        </div>
        <div className="col-md-4">
          <div className="card card-clean p-3">
            <div className="text-muted small">Total Available Limit</div>
            <div className="fs-3 fw-bold text-primary">₹{totalAvail} Cr</div>
          </div>
        </div>
        <div className="col-md-4">
          <div className="card card-clean p-3">
            <div className="text-muted small">Protection Engine</div>
            <div className="fs-5 fw-semibold text-primary mt-1">
              {mode === 'lua' ? 'Redis Atomic Lua' : 'Redis Distributed Lock'}
            </div>
          </div>
        </div>
      </div>

      <div className="card card-clean">
        <div className="card-header d-flex flex-wrap justify-content-between align-items-center gap-2">
          <div className="d-flex align-items-center gap-3">
            <span className="fw-bold">Corporate Credit Facilities (limit_db)</span>
            <div className="lab-subnav">
              <button
                type="button"
                className={`nav-link py-1 px-3 ${mode === 'lock' ? 'active' : ''}`}
                onClick={() => setMode('lock')}
              >
                Distributed Lock
              </button>
              <button
                type="button"
                className={`nav-link py-1 px-3 ${mode === 'lua' ? 'active' : ''}`}
                onClick={() => setMode('lua')}
              >
                Atomic Lua
              </button>
            </div>
          </div>
          <div className="d-flex gap-2">
            <button className="btn btn-sm btn-outline-secondary" onClick={loadLimits}>
              <i className="bi bi-arrow-clockwise me-1"></i>Refresh
            </button>
            <button className="btn btn-sm btn-outline-dark" onClick={resetAll}>
              {mode === 'lua' ? 'Reset DB + Redis' : 'Reset All'}
            </button>
          </div>
        </div>
        <div className="card-body p-0">
          <table className="table table-hover mb-0">
            <thead>
              <tr>
                <th>Corp ID</th>
                <th>Company</th>
                <th>Sanctioned</th>
                <th>Available</th>
                <th>Utilization</th>
                <th>Actions</th>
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
                      <td className={l.availableLimitCr <= 0 ? 'text-danger fw-bold' : 'text-primary fw-bold'}>
                        ₹{l.availableLimitCr} Cr
                      </td>
                      <td style={{ width: 140 }}>
                        <div className="progress" style={{ height: 7 }}>
                          <div
                            className={`progress-bar ${pct >= 80 ? 'bg-danger' : ''}`}
                            style={{ width: `${Math.min(100, Math.max(0, pct))}%` }}
                          />
                        </div>
                        <small className="text-muted">{pct}% used</small>
                      </td>
                      <td className="d-flex gap-2">
                        <button className="btn btn-sm btn-outline-secondary" onClick={() => deduct(l.corpId, 100)}>
                          -100 Cr
                        </button>
                        <button
                          className={`btn btn-sm ${mode === 'lua' ? 'btn-primary' : 'btn-danger'}`}
                          onClick={() => triggerRace(l.corpId)}
                        >
                          Race 10x100 Cr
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

      <div className="card card-clean">
        <div className="card-header d-flex flex-wrap justify-content-between align-items-center gap-2">
          <div className="lab-subnav">
            <button
              type="button"
              className={`nav-link py-1 px-3 ${scenarioTab === 'cache' ? 'active' : ''}`}
              onClick={() => setScenarioTab('cache')}
            >
              Cache &amp; Stampede Scenarios
            </button>
            <button
              type="button"
              className={`nav-link py-1 px-3 ${scenarioTab === 'fencing' ? 'active' : ''}`}
              onClick={() => setScenarioTab('fencing')}
            >
              GC Pause &amp; Fencing Token
            </button>
          </div>
          <div className="d-flex align-items-center gap-2">
            <span className="small text-muted">Target Corp:</span>
            <input
              className="form-control form-control-sm"
              style={{ width: '120px' }}
              value={targetCorp}
              onChange={(e) => setTargetCorp(e.target.value.toUpperCase())}
            />
          </div>
        </div>

        <div className="card-body">
          {scenarioTab === 'cache' ? (
            <div className="d-flex flex-wrap gap-2">
              <button
                className="btn btn-sm btn-primary"
                onClick={() =>
                  runAction('CACHE READ', `${SERVICE_URLS.limit}/api/limits/${targetCorp}/cached`, null, (res, ms) => ({
                    type: 'success',
                    text: `[${res.source} | ${ms} ms] ${targetCorp} -> ₹${res.availableLimitCr ?? 'N/A'} Cr`
                  }))
                }
              >
                Read Cached ({targetCorp})
              </button>
              <button
                className="btn btn-sm btn-warning"
                onClick={() =>
                  runAction('STAMPEDE', `${SERVICE_URLS.limit}/api/limits/${targetCorp}/stampede-test?threads=50`, 'POST', (res, ms) => ({
                    type: res.dbHits > 1 ? 'danger' : 'success',
                    text: `[STAMPEDE | ${ms} ms] ${res.message}`
                  }))
                }
              >
                Simulate Stampede (50 Reads)
              </button>
              <button
                className="btn btn-sm btn-danger"
                onClick={() =>
                  runAction('PENETRATION', `${SERVICE_URLS.limit}/api/limits/FAKE-999/penetration-test?requests=20`, 'POST', (res, ms) => ({
                    type: res.dbHits > 1 ? 'danger' : 'success',
                    text: `[PENETRATION | ${ms} ms] ${res.message}`
                  }))
                }
              >
                Simulate Penetration (20x FAKE-999)
              </button>
            </div>
          ) : (
            <div className="d-flex flex-wrap gap-2 align-items-center">
              <button
                className="btn btn-sm btn-outline-danger"
                onClick={() =>
                  runAction('NO FENCE', `${SERVICE_URLS.limit}/api/limits/${targetCorp}/gc-pause-test?useFence=false`, 'POST', (res, ms) => ({
                    type: res.corrupted ? 'danger' : 'success',
                    text: `[NO FENCE | ${ms} ms] ${res.message}`
                  }))
                }
              >
                Simulate GC Pause Bug (No Fencing)
              </button>
              <button
                className="btn btn-sm btn-primary"
                onClick={() =>
                  runAction('WITH FENCE', `${SERVICE_URLS.limit}/api/limits/${targetCorp}/gc-pause-test?useFence=true`, 'POST', (res, ms) => ({
                    type: res.corrupted ? 'danger' : 'success',
                    text: `[WITH FENCE | ${ms} ms] ${res.message}`
                  }))
                }
              >
                Simulate GC Pause (With Fencing Token)
              </button>
            </div>
          )}

          {lastOutput && (
            <div className="mt-3 p-3 bg-light border rounded-4 small">
              <div className="d-flex justify-content-between mb-1">
                <strong>{lastOutput.label}</strong>
                <span className="text-muted">{lastOutput.elapsedMs} ms</span>
              </div>
              <pre className="mb-0">{JSON.stringify(lastOutput.data, null, 2)}</pre>
            </div>
          )}
        </div>
      </div>
    </div>
  );
}
