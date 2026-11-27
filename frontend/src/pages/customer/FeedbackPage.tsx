import { useState, useEffect, useCallback, useRef, type FormEvent, type DragEvent } from 'react'
import NavBar from '../../components/NavBar'
import { useAuth } from '../../hooks/useAuth'
import { apiUrl } from '../admin/adminApi'
import { ENDPOINTS } from '../../api/endpoints'
import styles from './FeedbackPage.module.css'

interface FeedbackResponse {
  success: boolean
  feedbackId?: number
  message?: string
}

interface AlertState {
  type: 'success' | 'danger' | 'warning'
  message: string
}

interface UploadLimits {
  maxSizeMb: number
  maxCount: number
}

const FEEDBACK_TYPES = [
  { value: 'Suggestion', label: 'Suggestion for Improvement' },
  { value: 'Wrong Fee', label: 'Fee / Pricing Discrepancy' },
  { value: 'Facility Condition', label: 'Cleanliness / Lighting / Maintenance' },
  { value: 'Other', label: 'Other Feedback' },
] as const

/**
 * Authenticated customer feedback submission page (no guest feedback mode).
 */
export default function CustomerFeedbackPage() {
  const { account, token } = useAuth()

  const [feedbackType, setFeedbackType] = useState('')
  const [content, setContent] = useState('')
  const [files, setFiles] = useState<File[]>([])
  const [submitting, setSubmitting] = useState(false)
  const [alert, setAlert] = useState<AlertState | null>(null)
  const [isDragging, setIsDragging] = useState(false)
  const [uploadLimits, setUploadLimits] = useState<UploadLimits>({ maxSizeMb: 10, maxCount: 5 })

  const fileInputRef = useRef<HTMLInputElement>(null)

  useEffect(() => {
    fetch(apiUrl(ENDPOINTS.public.config))
      .then((res) => res.json())
      .then((cfg: Record<string, string>) => {
        setUploadLimits({
          maxSizeMb: Number(cfg.FEEDBACK_ATTACHMENT_MAX_SIZE_MB) || 10,
          maxCount: Number(cfg.FEEDBACK_ATTACHMENT_MAX_COUNT) || 5,
        })
      })
      .catch(() => {})
  }, [])

  const handleFileSelect = useCallback(
    (selected: FileList | null) => {
      if (!selected) return
      const incoming = Array.from(selected).filter(
        (f) => f.type.startsWith('image/') || f.type.startsWith('video/'),
      )
      setFiles((prev) => [...prev, ...incoming].slice(0, uploadLimits.maxCount))
    },
    [uploadLimits.maxCount],
  )

  const removeFile = useCallback((index: number) => {
    setFiles((prev) => prev.filter((_, i) => i !== index))
  }, [])

  const onDragOver = useCallback((e: DragEvent) => {
    e.preventDefault()
    setIsDragging(true)
  }, [])

  const onDragLeave = useCallback((e: DragEvent) => {
    e.preventDefault()
    setIsDragging(false)
  }, [])

  const onDrop = useCallback(
    (e: DragEvent) => {
      e.preventDefault()
      setIsDragging(false)
      handleFileSelect(e.dataTransfer.files)
    },
    [handleFileSelect],
  )

  const handleSubmit = useCallback(
    async (e: FormEvent) => {
      e.preventDefault()
      setAlert(null)

      if (!feedbackType || content.trim().length < 10) {
        setAlert({
          type: 'warning',
          message: 'Please select a feedback type and write at least 10 characters.',
        })
        return
      }

      const maxSizeBytes = uploadLimits.maxSizeMb * 1024 * 1024
      const oversized = files.find((f) => f.size > maxSizeBytes)
      if (oversized) {
        setAlert({
          type: 'warning',
          message: `File "${oversized.name}" exceeds the ${uploadLimits.maxSizeMb} MB limit.`,
        })
        return
      }

      setSubmitting(true)
      try {
        const formData = new FormData()
        formData.append('feedbackType', feedbackType)
        formData.append('content', content.trim())
        files.forEach((file) => formData.append('attachments', file))

        const headers: Record<string, string> = {}
        if (token) headers.Authorization = `Bearer ${token}`

        const res = await fetch(apiUrl(ENDPOINTS.customer.feedback), {
          method: 'POST',
          headers,
          credentials: 'same-origin',
          body: formData,
        })

        const data: FeedbackResponse = await res.json()
        if (res.ok && data.success) {
          setFeedbackType('')
          setContent('')
          setFiles([])
          setAlert({
            type: 'success',
            message: `Your feedback has been submitted (ID #${data.feedbackId}). Our team will review it shortly.`,
          })
        } else {
          setAlert({
            type: 'danger',
            message: data.message || 'Something went wrong. Please try again.',
          })
        }
      } catch {
        setAlert({
          type: 'danger',
          message: 'Could not connect to the server. Please check your connection and try again.',
        })
      } finally {
        setSubmitting(false)
      }
    },
    [feedbackType, content, files, token, uploadLimits],
  )

  return (
    <div className={styles.page}>
      <NavBar />

      <div className={`sp-route-content ${styles.container}`}>
        <div className="text-center mb-4">
          <div className={styles.headingIcon}>💬</div>
          <h1 className="fw-bold mb-1" style={{ fontSize: '1.7rem', letterSpacing: '-0.02em' }}>
            Submit Feedback
          </h1>
          <p className="text-muted mx-auto" style={{ maxWidth: 380, fontSize: '0.88rem' }}>
            Share suggestions or report facility issues directly to the SmartParking administration team.
          </p>
        </div>

        {alert && (
          <div className={`alert alert-${alert.type} mb-4`} role="alert" style={{ borderRadius: 12, fontSize: '0.88rem' }}>
            {alert.message}
          </div>
        )}

        {account && (
          <div className={styles.authInfoCard}>
            <span className="fw-semibold">👤 Submitting as:</span>{' '}
            {account.name || 'Customer'}
            <br />
            <small className="text-muted">{account.email || ''}</small>
          </div>
        )}

        <div className={styles.feedbackCard}>
          <form onSubmit={handleSubmit} noValidate>
            <div className="mb-3">
              <label className="form-label fw-semibold" htmlFor="feedbackType" style={{ fontSize: '0.8rem' }}>
                Feedback Type <span className="text-danger">*</span>
              </label>
              <select
                id="feedbackType"
                className="form-select"
                value={feedbackType}
                onChange={(e) => setFeedbackType(e.target.value)}
                required
              >
                <option value="" disabled>Select the type of feedback...</option>
                {FEEDBACK_TYPES.map((ft) => (
                  <option key={ft.value} value={ft.value}>{ft.label}</option>
                ))}
              </select>
            </div>

            <div className="mb-3">
              <label className="form-label fw-semibold" htmlFor="content" style={{ fontSize: '0.8rem' }}>
                Describe Your Feedback <span className="text-danger">*</span>
              </label>
              <textarea
                id="content"
                className="form-control"
                rows={5}
                placeholder="Please describe what happened in as much detail as possible (min 10 characters)..."
                value={content}
                onChange={(e) => setContent(e.target.value)}
                required
              />
            </div>

            <div className="mb-4">
              <label className="form-label fw-semibold" style={{ fontSize: '0.8rem' }}>
                📎 Attachments <span className="text-muted fw-normal">(optional, max {uploadLimits.maxCount} files, {uploadLimits.maxSizeMb} MB each)</span>
              </label>
              <div
                className={`${styles.uploadZone} ${isDragging ? styles.uploadZoneDragging : ''}`}
                onDragOver={onDragOver}
                onDragLeave={onDragLeave}
                onDrop={onDrop}
                onClick={() => fileInputRef.current?.click()}
              >
                <div className={styles.uploadZoneContent}>
                  <span style={{ fontSize: '1.2rem' }}>📁</span>
                  <span className="d-block mt-1" style={{ fontSize: '0.8rem' }}>Click or drag files here</span>
                  <small className="text-muted">Images and videos only</small>
                </div>
              </div>
              <input
                ref={fileInputRef}
                type="file"
                multiple
                accept="image/*,video/*"
                style={{ display: 'none' }}
                onChange={(e) => handleFileSelect(e.target.files)}
              />

              {files.length > 0 && (
                <div className={styles.previewGrid}>
                  {files.map((file, idx) => (
                    <div key={`${file.name}-${idx}`} className={styles.previewItem}>
                      {file.type.startsWith('image/') ? (
                        <img src={URL.createObjectURL(file)} alt={file.name} className={styles.previewImage} />
                      ) : (
                        <div className={styles.previewVideo}>🎬</div>
                      )}
                      <button
                        type="button"
                        className={styles.removeBtn}
                        onClick={() => removeFile(idx)}
                        aria-label="Remove file"
                      >
                        ×
                      </button>
                      <small className="d-block text-truncate" style={{ maxWidth: 120, fontSize: '0.7rem' }}>
                        {file.name}
                      </small>
                    </div>
                  ))}
                </div>
              )}
            </div>

            <div className="d-flex justify-content-between align-items-center">
              <span className="text-muted" style={{ fontSize: '0.78rem' }}>
                <span className="text-danger">*</span> Required fields
              </span>
              <button type="submit" className={styles.btnSubmit} disabled={submitting}>
                <i className="bi bi-send-fill" />
                {submitting ? 'Submitting...' : 'Submit Feedback'}
              </button>
            </div>
          </form>
        </div>
      </div>
    </div>
  )
}
