import { useEffect, useState, useRef } from "react"
import { Link } from "react-router-dom"
import { readSession, requestJson } from "./adminApi"
import { ENDPOINTS } from "../../api/endpoints"
import StepProgress from "../../components/StepProgress"
import { ThemeSwitcher } from "../../components/reusable"
import SecurityInfoPanel from "./account-reset/SecurityInfoPanel"
import SendOtpStep from "./account-reset/SendOtpStep"
import VerifyOtpStep from "./account-reset/VerifyOtpStep"
import NewPasswordStep from "./account-reset/NewPasswordStep"
import ResetSuccessStep from "./account-reset/ResetSuccessStep"

/* Types */
type ResetStep = "send" | "verify" | "password" | "success"

interface ProfileData {
  success: boolean
  email: string
  name: string
  message?: string
}

/* Component */
export default function AccountPasswordResetPage() {
  const session = readSession()
  const role = (session.role || session.staffRole || "").trim().toLowerCase()
  const homePath = role === "admin"
    ? "/admin/staff-management"
    : role === "manager" ? "/admin/dashboard" : "/staff/dashboard"

  /* State */
  const [currentStep, setCurrentStep] = useState<ResetStep>("send")
  const [accountEmail, setAccountEmail] = useState("")
  const [accountUsername, setAccountUsername] = useState("")
  const [resetToken, setResetToken] = useState("")
  const [devOtp, setDevOtp] = useState("")
  const [otp, setOtp] = useState("")
  const [passwords, setPasswords] = useState({ newPassword: "", confirmPassword: "" })
  const [alert, setAlert] = useState<{ message: string; type: "success" | "danger" | "warning" } | null>(null)
  const [loading, setLoading] = useState(false)
  const [isPageLoading, setIsPageLoading] = useState(true)
  const [resendSeconds, setResendSeconds] = useState(0)
  const timerRef = useRef<number | null>(null)

  /* Lifecycle */
  useEffect(() => {
    requestJson<ProfileData>(ENDPOINTS.me.profile)
      .then(data => {
        if (data.email) {
          setAccountEmail(data.email)
          setAccountUsername(data.name || "")
        } else {
          throw new Error("Email not found in profile.")
        }
      })
      .catch(err => {
        setAlert({
          message: err instanceof Error ? err.message : "Unable to load your registered email.",
          type: "danger"
        })
      })
      .finally(() => setIsPageLoading(false))

    return () => {
      if (timerRef.current) window.clearInterval(timerRef.current)
    }
  }, [])

  /* Timer */
  const startResendTimer = () => {
    if (timerRef.current) window.clearInterval(timerRef.current)
    setResendSeconds(60)
    timerRef.current = window.setInterval(() => {
      setResendSeconds(prev => {
        if (prev <= 1) {
          if (timerRef.current) window.clearInterval(timerRef.current)
          return 0
        }
        return prev - 1
      })
    }, 1000)
  }

  /* Handlers */
  const handleSendOtp = async (isResend = false) => {
    const username = accountUsername.trim()
    if (!username) {
      setAlert({ message: "Username is required.", type: "danger" })
      return
    }
    if (!accountEmail) return

    setAlert(null)
    setLoading(!isResend)

    try {
      const body = new URLSearchParams()
      body.append("email", accountEmail)
      body.append("name", username)

      const data = await requestJson<{ success: boolean; dev_otp?: string }>(ENDPOINTS.auth.staff.forgotPassword, {
        method: "POST",
        headers: { "Content-Type": "application/x-www-form-urlencoded" },
        body: body.toString()
      })

      setCurrentStep("verify")
      setDevOtp(data.dev_otp || "")
      startResendTimer()

      if (isResend) {
        setAlert({ message: "A new OTP has been sent.", type: "success" })
      }
    } catch (err) {
      setAlert({
        message: err instanceof Error ? err.message : "Unable to send OTP.",
        type: "danger"
      })
    } finally {
      setLoading(false)
    }
  }

  const handleVerifyOtp = async () => {
    setAlert(null)
    const cleanOtp = otp.replace(/\D/g, "")
    if (cleanOtp.length !== 6) {
      setAlert({ message: "Enter the complete 6-digit OTP.", type: "danger" })
      return
    }

    setLoading(true)
    try {
      const body = new URLSearchParams()
      body.append("email", accountEmail)
      body.append("otp", cleanOtp)

      const data = await requestJson<{ success: boolean; reset_token?: string }>(ENDPOINTS.auth.staff.verifyOtp, {
        method: "POST",
        headers: { "Content-Type": "application/x-www-form-urlencoded" },
        body: body.toString()
      })

      if (!data.reset_token) {
        throw new Error("The reset token was not returned. Please request another OTP.")
      }

      setResetToken(data.reset_token)
      if (timerRef.current) window.clearInterval(timerRef.current)
      setCurrentStep("password")
    } catch (err) {
      setAlert({
        message: err instanceof Error ? err.message : "OTP verification failed.",
        type: "danger"
      })
    } finally {
      setLoading(false)
    }
  }

  const handleResetPassword = async () => {
    setAlert(null)
    const { newPassword, confirmPassword } = passwords

    if (newPassword.length < 6) {
      setAlert({ message: "Password must contain at least 6 characters.", type: "danger" })
      return
    }
    if (newPassword !== confirmPassword) {
      setAlert({ message: "New password and confirmation do not match.", type: "danger" })
      return
    }

    setLoading(true)
    try {
      const body = new URLSearchParams()
      body.append("email", accountEmail)
      body.append("token", resetToken)
      body.append("newPassword", newPassword)

      await requestJson(ENDPOINTS.auth.staff.resetPassword, {
        method: "POST",
        headers: { "Content-Type": "application/x-www-form-urlencoded" },
        body: body.toString()
      })

      setResetToken("")
      setCurrentStep("success")
    } catch (err) {
      setAlert({
        message: err instanceof Error ? err.message : "Unable to update password.",
        type: "danger"
      })
    } finally {
      setLoading(false)
    }
  }

  /* Derived */
  const stepNumber = currentStep === "send" ? 1 : currentStep === "verify" ? 2 : currentStep === "password" ? 3 : 4

  const stepTitle =
    currentStep === "success" ? "Password updated" :
    currentStep === "password" ? "Create a new password" :
    currentStep === "verify" ? "Verify your email" :
    "Reset with OTP"

  const stepDescription = isPageLoading
    ? "Loading your account information..."
    : currentStep === "success" ? "Your account is ready to use with the new password." :
      currentStep === "password" ? "Email verified. Choose a new password for your signed-in account." :
      currentStep === "verify" ? "Enter the 6-digit OTP. The code expires after 10 seconds." :
      "Send a one-time verification code to the email registered with this account."

  /* Render */
  return (
    <div style={{
      minHeight: "100vh",
      fontFamily: "\"Inter\", sans-serif",
      color: "var(--sp-ink)",
      background: "transparent"
    }}>
      {/* Top Header */}
      <header className="d-flex align-items-center justify-content-between px-4 border-bottom" style={{ height: "72px", background: "color-mix(in srgb, var(--sp-surface) 90%, transparent)", borderColor: "var(--sp-line)", backdropFilter: "blur(12px)" }}>
        <Link to={homePath} className="d-flex align-items-center gap-2 fw-bold text-dark text-decoration-none">
          <div className="d-flex align-items-center justify-content-center rounded" style={{ width: "38px", height: "38px", background: "var(--sp-primary)", color: "var(--sp-on-primary)", boxShadow: "0 8px 20px rgba(var(--sp-primary-rgb), .24)" }}>
            <i className="bi bi-p-square-fill" />
          </div>
          <span className="d-none d-sm-inline">SmartParking Admin</span>
        </Link>
        <div className="d-flex align-items-center gap-3">
          <ThemeSwitcher compact />
          <Link to="/admin/profile" className="text-decoration-none fw-semibold" style={{ color: "var(--sp-muted)" }}>
            <i className="bi bi-arrow-left me-2" />Back to Account
          </Link>
        </div>
      </header>

      {/* Main Content Shell */}
      <main className="mx-auto" style={{
        width: "min(1080px, calc(100% - 32px))",
        margin: "clamp(32px, 6vw, 72px) auto",
        display: "grid",
        gridTemplateColumns: "repeat(auto-fit, minmax(300px, 1fr))",
        overflow: "hidden",
        border: "1px solid var(--sp-line)",
        borderRadius: "24px",
        background: "var(--sp-surface)",
        boxShadow: "var(--sp-shadow-lg)"
      }}>

        {/* Left Side: Security Info Panel */}
        <SecurityInfoPanel />

        {/* Right Side: Reset Flow */}
        <section className="p-5">
          <div className="fw-bold text-uppercase mb-2" style={{ color: "var(--sp-link)", fontSize: "12px", letterSpacing: ".11em" }}>
            Account security
          </div>
          <h2 className="fw-bold mb-2" style={{ fontSize: "clamp(24px, 3vw, 31px)" }}>
            {stepTitle}
          </h2>
          <p className="mb-4" style={{ color: "var(--sp-muted)", lineHeight: "1.55", minHeight: "48px" }}>
            {stepDescription}
          </p>

          {/* Progress Steps Indicator */}
          {currentStep !== "success" && (
            <StepProgress totalSteps={3} currentStep={stepNumber} variant="bars" />
          )}

          {alert && (
            <div className={`alert alert-${alert.type} mb-4`} role="alert">
              {alert.message}
            </div>
          )}

          {/* Step Views */}
          {currentStep === "send" && (
            <SendOtpStep
              accountEmail={accountEmail}
              accountUsername={accountUsername}
              loading={loading}
              alertMessage={alert?.message ?? null}
              onUsernameChange={setAccountUsername}
              onClearAlert={() => setAlert(null)}
              onSend={() => handleSendOtp(false)}
            />
          )}

          {currentStep === "verify" && (
            <VerifyOtpStep
              accountEmail={accountEmail}
              devOtp={devOtp}
              otp={otp}
              loading={loading}
              resendSeconds={resendSeconds}
              onOtpChange={setOtp}
              onVerify={handleVerifyOtp}
              onResend={() => handleSendOtp(true)}
            />
          )}

          {currentStep === "password" && (
            <NewPasswordStep
              loading={loading}
              newPassword={passwords.newPassword}
              confirmPassword={passwords.confirmPassword}
              onNewPasswordChange={v => setPasswords(prev => ({ ...prev, newPassword: v }))}
              onConfirmPasswordChange={v => setPasswords(prev => ({ ...prev, confirmPassword: v }))}
              onSubmit={handleResetPassword}
            />
          )}

          {currentStep === "success" && <ResetSuccessStep />}
        </section>
      </main>

      <style>{`
        @keyframes reveal {
          from { opacity: 0; transform: translateY(8px); }
          to { opacity: 1; transform: translateY(0); }
        }
      `}</style>
    </div>
  )
}
