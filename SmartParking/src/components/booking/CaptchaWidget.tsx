interface CaptchaWidgetProps {
  question: string;
  answer: string;
  onAnswerChange: (v: string) => void;
  onRefresh: () => void;
}

export default function CaptchaWidget({
  question,
  answer,
  onAnswerChange,
  onRefresh,
}: CaptchaWidgetProps) {
  return (
    <div className="mb-4 p-3 rounded-3 border bg-light">
      <div className="fw-semibold mb-2" style={{ fontSize: "0.85rem", color: "#334155" }}>
        Security Verification
      </div>
      <div className="d-flex align-items-center gap-3 mb-3">
        <span
          className="px-3 py-2 bg-dark text-white font-monospace fw-bold rounded-2 select-none"
          style={{ fontSize: "1.1rem", letterSpacing: "2px", userSelect: "none" }}
        >
          {question || "Loading..."}
        </span>
        <button
          type="button"
          className="btn btn-sm btn-outline-secondary"
          onClick={onRefresh}
          title="Refresh CAPTCHA"
        >
          <i className="bi bi-arrow-clockwise" />
        </button>
      </div>
      <input
        type="text"
        className="form-control"
        placeholder="Enter the result"
        value={answer}
        onChange={(e) => onAnswerChange(e.target.value)}
        required
      />
    </div>
  );
}
