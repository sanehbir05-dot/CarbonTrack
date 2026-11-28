import type { Activity } from '../api/types'
import { categoryLabel, formatCo2e, formatNumber, formatPeriod, scopeLabel, unitLabel } from '../utils/format'
import Modal from './Modal'

/** Everything stored about one activity record, with the calculation spelled out. */
export default function ActivityDetail({ activity: a, onClose }: { activity: Activity; onClose: () => void }) {
  const rows: [string, string][] = [
    ['Record ID', `#${a.id}`],
    ['Facility', a.facilityName],
    ['Category', categoryLabel(a.category)],
    ['Scope', scopeLabel(a.scope)],
    ['Period', formatPeriod(a.year, a.month)],
    ['Entry source', a.source],
    ['Logged by', a.createdByName ?? '—'],
    ['Logged at', new Date(a.createdAt).toLocaleString()],
  ]
  return (
    <Modal title={`Record #${a.id}`} onClose={onClose}>
      <dl className="detail-list">
        {rows.map(([k, v]) => (
          <div key={k}>
            <dt className="small-note">{k}</dt>
            <dd>{v}</dd>
          </div>
        ))}
      </dl>
      <div className="panel" style={{ marginTop: 14 }}>
        <div className="small-note">Calculation</div>
        <p style={{ margin: '6px 0' }}>
          {formatNumber(a.quantity, 3)} {unitLabel(a.unit)} × {formatNumber(a.factorValue, 4)} kgCO₂e / {unitLabel(a.unit)} ={' '}
          <b>{formatCo2e(a.co2eKg)}</b>
        </p>
        <div className="small-note">
          Factor #{a.factorId} · {a.factorSource}. The factor is stored with the record, so later factor updates do not change it.
        </div>
      </div>
      <div className="modal-actions">
        <button className="pill-btn soft" onClick={onClose}>
          Close
        </button>
      </div>
    </Modal>
  )
}
