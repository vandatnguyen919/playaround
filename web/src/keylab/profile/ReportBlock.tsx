import { useEffect, useRef, useState, type FormEvent } from 'react'
import { block, report, unblock, type PublicProfile, type ReportReason } from '../api/people.ts'
import { toApiProblem } from '../api/problem.ts'
import type { Notice } from '../admin/Toast.tsx'
import './reportBlock.css'

// US-23: the overflow menu on someone's profile header (ComponentsProfile:
// "overflow with Report and Block"). Report asks for a reason, then shows the
// design's toast; Block ends any follow and the profile shows Unblock. The
// reason picker is not drawn, so it follows the page's dialog style.

const REASONS: { value: ReportReason; label: string }[] = [
  { value: 'spam', label: 'Spam' },
  { value: 'offensive', label: 'Offensive or hateful' },
  { value: 'impersonation', label: 'Pretending to be someone' },
  { value: 'other', label: 'Something else' },
]

export function ProfileMenu({ user, onUser, notify }: { user: PublicProfile; onUser: (u: PublicProfile) => void; notify: (n: Notice) => void }) {
  const [open, setOpen] = useState(false)
  const [reporting, setReporting] = useState(false)
  const box = useRef<HTMLDivElement>(null)
  const handle = `@${user.username}`

  useEffect(() => {
    if (!open) return
    const close = (event: MouseEvent) => {
      if (box.current && !box.current.contains(event.target as Node)) setOpen(false)
    }
    const key = (event: globalThis.KeyboardEvent) => {
      if (event.key === 'Escape') setOpen(false)
    }
    document.addEventListener('mousedown', close)
    window.addEventListener('keydown', key)
    return () => {
      document.removeEventListener('mousedown', close)
      window.removeEventListener('keydown', key)
    }
  }, [open])

  const toggleBlock = async () => {
    setOpen(false)
    try {
      if (user.blocked) {
        await unblock(user.username)
        onUser({ ...user, blocked: false })
        notify({ kind: 'info', title: `Unblocked ${handle}`, body: '' })
      } else {
        await block(user.username)
        const wasFollowing = user.followStatus === 'following'
        const followers = Math.max(0, (user.stats?.followers ?? 0) - (wasFollowing ? 1 : 0))
        onUser({
          ...user,
          blocked: true,
          following: false,
          followStatus: 'none',
          followsYou: false,
          stats: user.stats ? { ...user.stats, followers } : user.stats,
        })
        notify({ kind: 'info', title: `Blocked ${handle}`, body: 'They can’t see your profile or builds. Undo in Settings → Privacy.' })
      }
    } catch (e) {
      notify({ kind: 'error', title: 'That didn’t work', body: toApiProblem(e).userMessage })
    }
  }

  return (
    <div className="rb" ref={box}>
      <button
        type="button"
        className="kc icon"
        aria-label="More options"
        aria-haspopup="menu"
        aria-expanded={open}
        onClick={() => setOpen((o) => !o)}
        data-testid="profile-menu"
      >
        <svg width="16" height="16" viewBox="0 0 24 24" fill="currentColor" aria-hidden="true">
          <circle cx="5" cy="12" r="2.4" />
          <circle cx="12" cy="12" r="2.4" />
          <circle cx="19" cy="12" r="2.4" />
        </svg>
      </button>
      {open && (
        <div className="card rb-menu" role="menu">
          <button
            type="button"
            role="menuitem"
            className="rb-item"
            onClick={() => {
              setOpen(false)
              setReporting(true)
            }}
          >
            Report {handle}
          </button>
          <button type="button" role="menuitem" className="rb-item" onClick={() => void toggleBlock()} data-testid="block">
            {user.blocked ? `Unblock ${handle}` : `Block ${handle}`}
          </button>
        </div>
      )}
      {reporting && (
        <ReportDialog
          title={`Report ${handle}`}
          onClose={() => setReporting(false)}
          send={(reason, note) => report({ targetType: 'profile', targetId: user.username, reason, note })}
          onSent={() => notify({ kind: 'info', title: 'Thanks for the report', body: `Our team will review ${handle}. They won’t know it was you.` })}
        />
      )}
    </div>
  )
}

export function ReportDialog({
  title,
  onClose,
  send,
  onSent,
}: {
  title: string
  onClose: () => void
  send: (reason: ReportReason, note?: string) => Promise<void>
  onSent: () => void
}) {
  const [reason, setReason] = useState<ReportReason | null>(null)
  const [note, setNote] = useState('')
  const [busy, setBusy] = useState(false)
  const [problem, setProblem] = useState<string | null>(null)

  useEffect(() => {
    const key = (event: globalThis.KeyboardEvent) => {
      if (event.key === 'Escape') onClose()
    }
    window.addEventListener('keydown', key)
    return () => window.removeEventListener('keydown', key)
  }, [onClose])

  const submit = async (event: FormEvent) => {
    event.preventDefault()
    if (!reason) return
    setBusy(true)
    try {
      await send(reason, note.trim() || undefined)
      onClose()
      onSent()
    } catch (e) {
      setProblem(toApiProblem(e).userMessage)
      setBusy(false)
    }
  }

  return (
    <div className="pv-dialog" role="dialog" aria-modal="true" aria-labelledby="report-h" data-testid="report-dialog">
      <button type="button" className="pv-dialog-back" aria-label="Close" onClick={onClose} tabIndex={-1} />
      <form className="card pv-dialog-body" onSubmit={submit}>
        <div className="pv-card-head">
          <h2 id="report-h" className="h2">
            {title}
          </h2>
        </div>
        <fieldset className="rb-reasons">
          <legend className="lbl">Why are you reporting this?</legend>
          {REASONS.map((r) => (
            <label key={r.value} className="rb-reason">
              <input type="radio" name="reason" value={r.value} checked={reason === r.value} onChange={() => setReason(r.value)} />
              {r.label}
            </label>
          ))}
        </fieldset>
        <label className="lbl" htmlFor="report-note">
          Anything else we should know? (optional)
        </label>
        <textarea id="report-note" className="rb-note" maxLength={500} rows={3} value={note} onChange={(e) => setNote(e.target.value)} />
        {problem && (
          <p className="sub" role="alert">
            {problem}
          </p>
        )}
        <div className="rb-acts">
          <button type="submit" className="kc primary" disabled={!reason || busy}>
            Send report
          </button>
          <button type="button" className="kc" onClick={onClose}>
            Cancel
          </button>
        </div>
      </form>
    </div>
  )
}
