import React, { useState } from 'react';
import { apiRequest, SERVICE_URLS } from '../api';

export default function RedisLabPanel({ onNotify }) {
  const [subTab, setSubTab] = useState('concurrency');
  const [corpId, setCorpId] = useState('CORP-001');
  const [lastResult, setLastResult] = useState(null);

  const runAction = async (label, url, method = 'POST', onEvaluate) => {
    const start = performance.now();
    try {
      const res = await apiRequest(url, method ? { method } : undefined);
      const ms = Math.round(performance.now() - start);
      setLastResult({ label, elapsedMs: ms, data: res });
      const { type, text } = onEvaluate(res, ms);
      onNotify(type, text);
    } catch (err) {
      const ms = Math.round(performance.now() - start);
      onNotify('danger', `[${label} | ${ms} ms] ${err.message}`);
    }
  };

  return (
    <div>
      <div className="d-flex flex-wrap justify-content-between align-items-center gap-3 mb-4">
        <ul className="nav nav-pills lab-subnav gap-1">
          <li className="nav-item">
            <button className={`nav-link ${subTab === 'concurrency' ? 'active' : ''}`} onClick={() => setSubTab('concurrency')}>
              1. Lock vs Lua
            </button>
          </li>
          <li className="nav-item">
            <button className={`nav-link ${subTab === 'cache' ? 'active' : ''}`} onClick={() => setSubTab('cache')}>
              2. Cache &amp; Stampede
            </button>
          </li>
          <li className="nav-item">
            <button className={`nav-link ${subTab === 'fencing' ? 'active' : ''}`} onClick={() => setSubTab('fencing')}>
              3. Fencing Tokens
            </button>
          </li>
          <li className="nav-item">
            <button className={`nav-link ${subTab === 'ratelimit' ? 'active' : ''}`} onClick={() => setSubTab('ratelimit')}>
              4. Rate Limiter
            </button>
          </li>
        </ul>

        <div className="d-flex align-items-center gap-2">
          <span className="small text-muted fw-semibold">Target Corp:</span>
          <input
            className="form-control form-control-sm"
            style={{ width: '130px' }}
            value={corpId}
            onChange={(e) => setCorpId(e.target.value.toUpperCase())}
          />
        </div>
      </div>

      {subTab === 'concurrency' && (
        <div className="row g-4">
          <div className="col-md-6">
            <div className="card card-clean h-100">
              <div className="card-header fw-bold">Distributed Lock (SET NX PX + Lua Unlock)</div>
              <div className="card-body">
                <p className="text-muted small">
                  Acquires a Redis lock with 5s TTL, commits Postgres transaction, then unlocks atomically via Lua.
                </p>
                <div className="d-flex gap-2">
                  <button
                    className="btn btn-sm btn-danger"
                    onClick={() =>
                      runAction('LOCK RACE', `${SERVICE_URLS.limit}/api/limits/${corpId}/race?amount=100&threads=10`, 'POST', (res, ms) => ({
                        type: res.oversold ? 'danger' : 'success',
                        text: `[LOCK | ${ms} ms] ${res.message}`
                      }))
                    }
                  >
                    Race 10x100 Cr (Lock)
                  </button>
                  <button
                    className="btn btn-sm btn-outline-dark"
                    onClick={() =>
                      runAction('RESET', `${SERVICE_URLS.limit}/api/limits/reset`, 'POST', (_, ms) => ({
                        type: 'success',
                        text: `[RESET | ${ms} ms] Postgres limits reset.`
                      }))
                    }
                  >
                    Reset DB
                  </button>
                </div>
              </div>
            </div>
          </div>

          <div className="col-md-6">
            <div className="card card-clean h-100">
              <div className="card-header fw-bold">Lock-Free Atomic Lua Script (DECRBY)</div>
              <div className="card-body">
                <p className="text-muted small">
                  Executes check + deduct inside Redis single-threaded Lua script with zero lock contention.
                </p>
                <div className="d-flex gap-2">
                  <button
                    className="btn btn-sm btn-warning fw-semibold"
                    onClick={() =>
                      runAction('LUA RACE', `${SERVICE_URLS.limit}/api/limits/${corpId}/race-lua?amount=100&threads=10`, 'POST', (res, ms) => ({
                        type: res.oversold ? 'danger' : 'success',
                        text: `[LUA | ${ms} ms] ${res.message}`
                      }))
                    }
                  >
                    Race 10x100 Cr (Lua)
                  </button>
                  <button
                    className="btn btn-sm btn-outline-dark"
                    onClick={() =>
                      runAction('RESET LUA', `${SERVICE_URLS.limit}/api/limits/reset-lua`, 'POST', (_, ms) => ({
                        type: 'success',
                        text: `[RESET DB+REDIS | ${ms} ms] DB and Redis reset.`
                      }))
                    }
                  >
                    Reset DB + Redis
                  </button>
                </div>
              </div>
            </div>
          </div>
        </div>
      )}

      {subTab === 'cache' && (
        <div className="card card-clean">
          <div className="card-header fw-bold">Cache-Aside, Stampede &amp; Penetration Lab</div>
          <div className="card-body">
            <p className="text-muted small mb-3">
              Test Cache Hit/Miss, 50 concurrent threads on expired cache (Mutex protection), and 20 fake ID reads (Null caching).
            </p>
            <div className="d-flex flex-wrap gap-2">
              <button
                className="btn btn-sm btn-primary"
                onClick={() =>
                  runAction('CACHE READ', `${SERVICE_URLS.limit}/api/limits/${corpId}/cached`, null, (res, ms) => ({
                    type: 'success',
                    text: `[${res.source} | ${ms} ms] ${corpId} -> ₹${res.availableLimitCr ?? 'N/A'} Cr`
                  }))
                }
              >
                1. Read Cached ({corpId})
              </button>
              <button
                className="btn btn-sm btn-warning"
                onClick={() =>
                  runAction('STAMPEDE', `${SERVICE_URLS.limit}/api/limits/${corpId}/stampede-test?threads=50`, 'POST', (res, ms) => ({
                    type: res.dbHits > 1 ? 'danger' : 'success',
                    text: `[STAMPEDE | ${ms} ms] ${res.message}`
                  }))
                }
              >
                2. Simulate Stampede (50 Reads)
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
                3. Simulate Penetration (20x FAKE-999)
              </button>
            </div>
          </div>
        </div>
      )}

      {subTab === 'fencing' && (
        <div className="card card-clean">
          <div className="card-header fw-bold">Lock Expiry + GC Pause Bug (Fencing Tokens)</div>
          <div className="card-body">
            <p className="text-muted small mb-3">
              Thread A holds a 2s lock and pauses 3s (GC pause). Thread B acquires the expired lock. Storage rejects Thread A only when Fencing Tokens are enabled.
            </p>
            <div className="d-flex flex-wrap gap-2">
              <button
                className="btn btn-sm btn-outline-danger"
                onClick={() =>
                  runAction('GC PAUSE NO FENCE', `${SERVICE_URLS.limit}/api/limits/${corpId}/gc-pause-test?useFence=false`, 'POST', (res, ms) => ({
                    type: res.corrupted ? 'danger' : 'success',
                    text: `[NO FENCE | ${ms} ms] ${res.message}`
                  }))
                }
              >
                1. Simulate GC Pause Bug (No Fencing)
              </button>
              <button
                className="btn btn-sm btn-success"
                onClick={() =>
                  runAction('GC PAUSE FENCED', `${SERVICE_URLS.limit}/api/limits/${corpId}/gc-pause-test?useFence=true`, 'POST', (res, ms) => ({
                    type: res.corrupted ? 'danger' : 'success',
                    text: `[WITH FENCE | ${ms} ms] ${res.message}`
                  }))
                }
              >
                2. Simulate GC Pause (With Fencing Token)
              </button>
            </div>
          </div>
        </div>
      )}

      {subTab === 'ratelimit' && (
        <div className="card card-clean">
          <div className="card-header fw-bold">Sliding Window Rate Limiter (ZSET + Lua on Port 8083)</div>
          <div className="card-body">
            <p className="text-muted small mb-3">
              Fires 10 concurrent disbursement requests for <strong>{corpId}</strong>. Sliding window allows max 3 requests / 10 seconds and rejects the rest with 429.
            </p>
            <button
              className="btn btn-sm btn-danger"
              onClick={() =>
                runAction('BURST 10x100', `${SERVICE_URLS.disbursement}/api/disbursements/burst?corpId=${corpId}&amount=100&count=10`, 'POST', (_, ms) => ({
                  type: 'success',
                  text: `[RATE LIMIT BURST | ${ms} ms] Fired 10 requests for ${corpId}. Check Disbursement Orders tab!`
                }))
              }
            >
              Burst 10x100 Cr ({corpId})
            </button>
          </div>
        </div>
      )}

      {lastResult && (
        <div className="card card-clean mt-4">
          <div className="card-header d-flex justify-content-between align-items-center py-2">
            <span className="small fw-bold text-muted">Last Execution Output — {lastResult.label}</span>
            <span className="badge bg-dark">{lastResult.elapsedMs} ms</span>
          </div>
          <div className="card-body py-2">
            <pre className="mb-0 small">{JSON.stringify(lastResult.data, null, 2)}</pre>
          </div>
        </div>
      )}
    </div>
  );
}
