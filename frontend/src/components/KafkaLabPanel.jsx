import React, { useState } from 'react';
import { apiRequest, SERVICE_URLS } from '../api';

export default function KafkaLabPanel({ onNotify }) {
  const [bulkCount, setBulkCount] = useState(30);

  const triggerBulkOnboard = async () => {
    const start = performance.now();
    try {
      const res = await apiRequest(`${SERVICE_URLS.onboarding}/api/users/bulk?count=${bulkCount}`, {
        method: 'POST'
      });
      const ms = Math.round(performance.now() - start);
      onNotify('success', `[KAFKA BURST | ${ms} ms] ${res.message || `Queued ${bulkCount} events!`}`);
    } catch (err) {
      onNotify('danger', `Bulk onboard failed: ${err.message}`);
    }
  };

  return (
    <div className="row g-4">
      <div className="col-md-6">
        <div className="card card-clean h-100">
          <div className="card-header fw-bold">
            <i className="bi bi-layers text-primary me-2"></i>
            Scenario 1 &amp; 2: Producer Burst &amp; Consumer Lag
          </div>
          <div className="card-body">
            <p className="text-muted small">
              Publishes bulk corporate onboarding events to topic <code>corporate-onboarded</code> (3 partitions, keyed by <code>corpId</code>). Watch Consumer Lag &amp; Rebalancing in Kafka UI.
            </p>
            <div className="d-flex align-items-center gap-2 mb-3">
              <label className="small fw-semibold mb-0">Event Count:</label>
              <input
                type="number"
                className="form-control form-control-sm"
                style={{ width: '90px' }}
                min="1"
                max="200"
                value={bulkCount}
                onChange={(e) => setBulkCount(e.target.value)}
              />
              <button className="btn btn-sm btn-warning fw-semibold" onClick={triggerBulkOnboard}>
                <i className="bi bi-lightning-fill me-1"></i>Fire {bulkCount} Events
              </button>
            </div>
            <a
              href="http://localhost:8090/ui/clusters/corploan-local/all-topics/corporate-onboarded"
              target="_blank"
              rel="noreferrer"
              className="btn btn-sm btn-outline-dark"
            >
              <i className="bi bi-box-arrow-up-right me-1"></i>Open Kafka UI (Topic &amp; Consumers)
            </a>
          </div>
        </div>
      </div>

      <div className="col-md-6">
        <div className="card card-clean h-100">
          <div className="card-header fw-bold">
            <i className="bi bi-signpost-split text-success me-2"></i>
            Upcoming Scenarios (3–11)
          </div>
          <div className="card-body small text-muted">
            <ul className="mb-0 ps-3">
              <li><strong>Scenario 3:</strong> Manual Offset Commit &amp; Idempotent Consumer</li>
              <li><strong>Scenario 4:</strong> Poison Pill, Backoff Retries &amp; Dead Letter Queue (.DLT)</li>
              <li><strong>Scenario 5–6:</strong> Transactional Outbox &amp; Saga Rollback</li>
              <li><strong>Scenario 7–11:</strong> Tuning, Schema Registry, Prometheus/Grafana, SASL/ACL, 3-Broker DR</li>
            </ul>
          </div>
        </div>
      </div>
    </div>
  );
}
