import { useState, useRef, useEffect, useCallback } from 'react'
import { useLocation } from 'react-router-dom'
import styles from './ParkingAssistantChat.module.css'

/* ── Route Processing ───────────────────────── */

// Maps absolute URL paths into generalized contextual page identifiers
function resolvePageKey(pathname: string): string {
  const lower = pathname.toLowerCase()
  if (lower.includes('/customer/track')) return 'track'
  if (lower.includes('/customer/feedback')) return 'feedback'
  if (lower.includes('/customer/book')) return 'book'
  if (lower === '/' || lower.includes('/main-home') || lower.includes('/customer/index')) return 'main-home'
  return 'main-home'
}

/* ── String Formatting Helpers ───────────────────────── */

// Cleans up raw text received from the backend format into readable user text
function normalizeReply(value: string): string {
  return String(value || '')
    .replace(/\r\n?/g, '\n')
    .replace(/\\n/g, '\n')
    .replace(/\\r/g, '\n')
    .replace(/\\t/g, ' ')
    .replace(/\\"/g, '"')
    .replace(/\*\*([^*]+)\*\*/g, '$1')
    .replace(/\*\*/g, '')
    .replace(/^\s*#{1,6}\s+/gm, '')
    .replace(/^\s*[-*]\s+/gm, '• ')
    .replace(/\n[ \t]+/g, '\n')
    .replace(/\n{3,}/g, '\n\n')
    .trim()
}

interface ChatMessage {
  role: 'user' | 'assistant'
  text: string
}

/* ── Component ───────────────────────── */

export default function ParkingAssistantChat() {
  /* ── State Variables ───────────────────────── */
  
  // Extracts the active routing location to provide contextual help
  const location = useLocation()
  const pageKey = resolvePageKey(location.pathname)

  // Tracks the visibility state of the floating chat window
  // Updated when user clicks open or close buttons
  const [open, setOpen] = useState(false)
  
  // Holds the history of exchanged conversation text
  // Updated incrementally each time a user sends or receives a message
  const [messages, setMessages] = useState<ChatMessage[]>([])
  
  // Holds the current string typed into the text input area
  // Updated continuously on keystrokes
  const [input, setInput] = useState('')
  
  // Flag indicating an outgoing request is pending a response
  // Updated before and after a fetch call to disable multiple submits
  const [sending, setSending] = useState(false)
  
  // Flag remembering if the initial welcome prompt has been inserted
  // Set to true upon first interaction
  const [hasWelcomed, setHasWelcomed] = useState(false)

  /* ── Refs ───────────────────────── */
  const chatBoxRef = useRef<HTMLDivElement>(null)
  // Used to manage vertical scrolling within the conversation body
  const bodyRef = useRef<HTMLDivElement>(null)
  // Used to enforce auto-focus functionality on the text input element
  const inputRef = useRef<HTMLInputElement>(null)

  /* ── Effects ───────────────────────── */

  // Forces the chat window to scroll to the most recent message at the bottom
  // Triggers every time the messages array grows or shrinks
  useEffect(() => {
    if (bodyRef.current) {
      bodyRef.current.scrollTop = bodyRef.current.scrollHeight
    }
  }, [messages])

  // Handles Escape key press and outside clicks to close chat overlay gracefully
  useEffect(() => {
    if (!open) return

    const handleGlobalKeyDown = (e: KeyboardEvent) => {
      if (e.key === 'Escape') {
        setOpen(false)
      }
    }

    const handlePointerDown = (e: PointerEvent) => {
      if (chatBoxRef.current && !chatBoxRef.current.contains(e.target as Node)) {
        setOpen(false)
      }
    }

    window.addEventListener('keydown', handleGlobalKeyDown)
    document.addEventListener('pointerdown', handlePointerDown)
    return () => {
      window.removeEventListener('keydown', handleGlobalKeyDown)
      document.removeEventListener('pointerdown', handlePointerDown)
    }
  }, [open])

  /* ── Handlers ───────────────────────── */
  
  // Opens the chat overlay, optionally adding a greeting and focusing input
  const handleOpen = useCallback(() => {
    setOpen(true)
    if (!hasWelcomed) {
      setMessages([{ role: 'assistant', text: 'Hello. I am Parking Assistant. What would you like help with today?' }])
      setHasWelcomed(true)
    }
    // Ensures input is focused after DOM renders
    setTimeout(() => inputRef.current?.focus(), 50)
  }, [hasWelcomed])

  // Closes the chat overlay
  const handleClose = useCallback(() => {
    setOpen(false)
  }, [])

  // Dispatches user text to the assistant API and handles incoming responses
  const handleSend = useCallback(async () => {
    const trimmed = input.trim()
    if (!trimmed || sending) return

    const userMsg: ChatMessage = { role: 'user', text: trimmed }
    setMessages(prev => [...prev, userMsg])
    setInput('')
    setSending(true)

    try {
      const body = new URLSearchParams()
      body.append('message', trimmed)
      body.append('page', pageKey)

      const res = await fetch('/api/v1/assistant/chat', {
        method: 'POST',
        headers: { 'Content-Type': 'application/x-www-form-urlencoded; charset=UTF-8' },
        body: body.toString(),
      })

      const data = await res.json()
      if (!res.ok || !data.success) {
        throw new Error(data?.message || 'Unable to get an answer right now.')
      }

      const assistantMsg: ChatMessage = {
        role: 'assistant',
        text: data.reply || 'I could not find that information right now.',
      }
      setMessages(prev => [...prev, assistantMsg])
    } catch (err) {
      const assistantMsg: ChatMessage = {
        role: 'assistant',
        text: err instanceof Error ? err.message : 'Network error. Please try again.',
      }
      setMessages(prev => [...prev, assistantMsg])
    } finally {
      setSending(false)
      inputRef.current?.focus()
    }
  }, [input, sending, pageKey])

  // Captures enter key strokes to trigger message submission
  const handleKeyDown = useCallback(
    (e: React.KeyboardEvent) => {
      if (e.key === 'Enter') {
        e.preventDefault()
        handleSend()
      }
    },
    [handleSend],
  )

  /* ── Render ───────────────────────── */

  return (
    <>
      {/* Floating launcher button displayed when the chat panel is minimized */}
      <button
        type="button"
        className={`${styles.launchBtn} ${open ? styles.launchBtnHidden : ''}`}
        aria-label="Open Parking Assistant chat"
        aria-hidden={open}
        tabIndex={open ? -1 : 0}
        onClick={handleOpen}
      >
        <i className="bi bi-chat-dots-fill" />
      </button>

      {/* Main chat interface panel wrapper toggling open and hidden styles */}
      <section
        ref={chatBoxRef}
        className={`${styles.chatBox} ${open ? styles.chatBoxOpen : styles.chatBoxHidden}`}
        aria-hidden={!open}
      >
        {/* Top header containing branding and dismiss controls */}
        <div className={styles.chatHead}>
          <div className={styles.chatTitle}>
            <i className="bi bi-stars" /> Parking Assistant
          </div>
          <button
            type="button"
            className={styles.chatClose}
            aria-label="Close chat"
            tabIndex={open ? 0 : -1}
            onClick={handleClose}
          >
            <i className="bi bi-x-lg" />
          </button>
        </div>

        {/* Scrollable middle container rendering message history blocks */}
        <div className={styles.chatBody} ref={bodyRef} aria-live="polite">
          {messages.map((msg, i) => (
            <div
              key={i}
              className={`${styles.msg} ${msg.role === 'user' ? styles.msgUser : styles.msgAssistant}`}
            >
              {msg.role === 'assistant' ? normalizeReply(msg.text) : msg.text}
            </div>
          ))}
        </div>

        {/* Bottom container for the input box and submission action */}
        <div className={styles.chatFoot}>
          <input
            ref={inputRef}
            type="text"
            className={styles.chatInput}
            placeholder="Ask about booking, tracking, pricing..."
            value={input}
            onChange={e => setInput(e.target.value)}
            onKeyDown={handleKeyDown}
            disabled={sending}
            tabIndex={open ? 0 : -1}
          />
          <button
            type="button"
            className={styles.chatSend}
            onClick={handleSend}
            disabled={sending || !input.trim()}
            tabIndex={open ? 0 : -1}
          >
            Send
          </button>
        </div>
      </section>
    </>
  )
}
