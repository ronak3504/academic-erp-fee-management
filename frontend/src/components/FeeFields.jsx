/** Category / description / amount inputs shared by the Add and Edit screens. */
export default function FeeFields({ values, errors, categories, onChange, disabled }) {
  const set = (k) => (e) => onChange({ ...values, [k]: e.target.value });
  return (
    <div className="row g-3">
      <div className="col-md-4">
        <label className="form-label" htmlFor="fee-category">Fee category <span className="text-danger">*</span></label>
        <select id="fee-category" className={`form-select ${errors.category ? 'is-invalid' : ''}`}
                value={values.category} onChange={set('category')} disabled={disabled}>
          <option value="">Select category…</option>
          {categories.map((c) => <option key={c.code} value={c.code}>{c.label}</option>)}
        </select>
        <div className="invalid-feedback">{errors.category}</div>
      </div>
      <div className="col-md-5">
        <label className="form-label" htmlFor="fee-description">Fee description <span className="text-danger">*</span></label>
        <input id="fee-description" className={`form-control ${errors.description ? 'is-invalid' : ''}`} maxLength={150}
               placeholder="e.g. Semester 2 Tuition Fee 2025-26" value={values.description} onChange={set('description')} disabled={disabled} />
        <div className="invalid-feedback">{errors.description}</div>
        <div className="form-text">{values.description.length}/150</div>
      </div>
      <div className="col-md-3">
        <label className="form-label" htmlFor="fee-amount">Amount (₹) <span className="text-danger">*</span></label>
        <div className="input-group has-validation">
          <span className="input-group-text">₹</span>
          <input id="fee-amount" type="number" inputMode="decimal" min="0.01" max="1000000" step="0.01"
                 className={`form-control ${errors.amount ? 'is-invalid' : ''}`} placeholder="0.00"
                 value={values.amount} onChange={set('amount')} disabled={disabled} />
          <div className="invalid-feedback">{errors.amount}</div>
        </div>
      </div>
    </div>
  );
}
