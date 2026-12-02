import type { ReactNode } from 'react'

// The profile header from ComponentsProfile.dc.html: a square avatar with the
// initials on the chosen colour, the name, @handle and plan sticker, bio,
// location and joined date. `compact` is the phone and preview layout.

export type HeaderPerson = {
  displayName: string
  handle: string
  plan: 'free' | 'pro'
  bio: string
  location: string
  joined: string
  initials: string
  avatarColor: string
  /** A photo (US-25). `crop` frames a square of an image that is not cut yet, for the Edit profile preview. */
  avatar?: { src: string; crop?: { x: number; y: number; size: number; width: number; height: number } } | null
}

function avatarStyle(person: HeaderPerson) {
  const a = person.avatar
  if (!a) {
    return { background: person.avatarColor }
  }
  const c = a.crop
  return {
    backgroundColor: person.avatarColor,
    backgroundImage: `url("${a.src}")`,
    backgroundSize: c ? `${(c.width / c.size) * 100}% ${(c.height / c.size) * 100}%` : 'cover',
    backgroundPosition: c
      ? `${c.width === c.size ? 0 : (c.x / (c.width - c.size)) * 100}% ${c.height === c.size ? 0 : (c.y / (c.height - c.size)) * 100}%`
      : 'center',
  }
}

function PinIcon() {
  return (
    <svg width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="3" strokeLinecap="square" aria-hidden="true">
      <path d="M12 21s-7-6.2-7-11.5a7 7 0 0114 0C19 14.8 12 21 12 21z" />
      <circle cx="12" cy="9.5" r="2.2" />
    </svg>
  )
}

function CalendarIcon() {
  return (
    <svg width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="3" strokeLinecap="square" aria-hidden="true">
      <rect x="3.5" y="5" width="17" height="15" />
      <path d="M3.5 10h17M8 3v4M16 3v4" />
    </svg>
  )
}

export default function ProfileHeader({
  person,
  compact = false,
  headingLevel = 1,
  actions,
  badges,
}: {
  person: HeaderPerson
  compact?: boolean
  headingLevel?: 1 | 2 | 3
  actions?: ReactNode
  /** Stickers after the plan, such as Follows you or Private (US-17, US-18). */
  badges?: ReactNode
}) {
  const Heading = `h${headingLevel}` as 'h1' | 'h2' | 'h3'
  const avatar = (
    <span className="ph-avatar" aria-hidden="true" style={avatarStyle(person)}>
      {person.avatar ? null : person.initials}
    </span>
  )
  const nameBlock = (
    <>
      <Heading className="ph-name">{person.displayName}</Heading>
      <div className="ph-handle">
        <span className="mono">{person.handle}</span>
        <span className={person.plan === 'pro' ? 'sticker ph-plan pro' : 'sticker ph-plan'}>
          {person.plan === 'pro' ? '★ Pro' : 'Free'}
        </span>
        {badges}
      </div>
    </>
  )
  const details = (
    <>
      {person.bio && <p className="ph-bio">{person.bio}</p>}
      <div className="ph-meta mono">
        {person.location.trim() && (
          <span>
            {!compact && <PinIcon />}
            {person.location}
          </span>
        )}
        {person.joined && (
          <span>
            {!compact && <CalendarIcon />}
            {person.joined}
          </span>
        )}
      </div>
    </>
  )

  if (compact) {
    return (
      <div className="ph compact">
        <div className="ph-top">
          {avatar}
          <div className="ph-main">{nameBlock}</div>
        </div>
        {details}
        {actions && <div className="ph-actions">{actions}</div>}
      </div>
    )
  }
  return (
    <div className="ph">
      {avatar}
      <div className="ph-main">
        {nameBlock}
        {details}
      </div>
      {actions && <div className="ph-actions">{actions}</div>}
    </div>
  )
}
