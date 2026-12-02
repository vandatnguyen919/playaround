import { useEffect, useState } from 'react'
import { Link, useLocation, useNavigate } from 'react-router'
import { getMe, type Me } from '../api/profile.ts'
import { toApiProblem } from '../api/problem.ts'
import Toast, { type Notice } from '../admin/Toast.tsx'
import ProfileHeader from './ProfileHeader.tsx'
import { joinedLabel } from './profileForm.ts'
import './profile.css'

// My profile. US-24 builds the header from ProfileDesktop and ProfileMobile,
// with Edit profile and the saved toast Save returns to; stats, sound
// signature, daily driver, badges and tabs arrive with US-16.

const SAVED: Notice = { kind: 'success', title: 'Profile saved', body: 'Your changes are live on your profile.' }

export default function MyProfilePage() {
  const location = useLocation()
  const navigate = useNavigate()
  const [me, setMe] = useState<Me | null>(null)
  const [error, setError] = useState<string | null>(null)
  const [notice, setNotice] = useState<Notice | null>(() =>
    (location.state as { saved?: boolean } | null)?.saved ? SAVED : null,
  )

  useEffect(() => {
    document.title = 'Your profile · KeyLab'
  }, [])

  // The toast shows once: a reload or Back does not bring it again.
  useEffect(() => {
    if ((location.state as { saved?: boolean } | null)?.saved) {
      navigate(location.pathname, { replace: true, state: null })
    }
  }, [location, navigate])

  useEffect(() => {
    getMe()
      .then(({ me: loaded }) => setMe(loaded))
      .catch((failure: unknown) => setError(toApiProblem(failure).userMessage))
  }, [])

  return (
    <div className="pf">
      <section className="mp-head" aria-label="Profile">
        {me ? (
          <ProfileHeader
            person={{
              displayName: me.displayName,
              handle: `@${me.username}`,
              plan: me.plan === 'pro' ? 'pro' : 'free',
              bio: me.bio ?? '',
              location: me.location ?? '',
              joined: joinedLabel(me.joinedAt),
              initials: me.initials ?? '?',
              avatarColor: me.avatarColor ?? '#FFD24D',
              avatar: me.avatarUrl ? { src: me.avatarUrl } : null,
            }}
            actions={
              <Link className="kc" to="/keylab/profile/edit">
                <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="3" strokeLinecap="square" aria-hidden="true">
                  <path d="M4 20h4L19 9l-4-4L4 16z" />
                </svg>
                Edit profile
              </Link>
            }
          />
        ) : error ? (
          <p className="ep-alert" role="alert">
            Your profile could not be loaded. {error}
          </p>
        ) : (
          <div className="ph" aria-busy="true" aria-label="Loading your profile">
            <div className="ep-skel" style={{ width: 128, height: 128 }} />
            <div className="ph-main">
              <div className="ep-skel" style={{ width: 280, height: 40 }} />
              <div className="ep-skel" style={{ width: 160, height: 18 }} />
              <div className="ep-skel" style={{ width: 360, maxWidth: '100%', height: 18 }} />
            </div>
          </div>
        )}
      </section>
      {notice && <Toast notice={notice} onDismiss={() => setNotice(null)} />}
    </div>
  )
}
