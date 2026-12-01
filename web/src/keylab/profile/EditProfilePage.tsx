import { useCallback, useEffect, useMemo, useState, type ReactNode } from 'react'
import { Link, useNavigate } from 'react-router'
import { getMe, removeAvatar, updateProfile, uploadAvatar, type Me } from '../api/profile.ts'
import { listMyBuilds, type Build } from '../api/builds.ts'
import { usePartNames } from '../builder/usePartNames.ts'
import { toApiProblem } from '../api/problem.ts'
import Toast, { type Notice } from '../admin/Toast.tsx'
import ProfileHeader from './ProfileHeader.tsx'
import {
  BIO_MAX,
  charCount,
  cleanInput,
  errorSummary,
  FIELD_ORDER,
  fieldErrors,
  formOf,
  initialsOf,
  joinedLabel,
  LOC_MAX,
  NAME_MAX,
  patchOf,
  pinsOf,
  pinsPatchOf,
  POINTER_FIELDS,
  type Pins,
  type FormField,
  type ProfileForm,
} from './profileForm.ts'
import { useUsernameCheck } from './useUsernameCheck.ts'
import { DailyDriverCard, PublicTabsCard } from './PinsSections.tsx'
import AvatarCard, { type Shown } from './AvatarCard.tsx'
import { cropOf, MIN_PX, type View } from './avatarCrop.ts'
import './profile.css'

// Edit profile (US-24), from EditProfileDesktop and EditProfileMobile: name,
// username with a live check, bio, location and links, with a preview of the
// header, the avatar with its crop and colour (US-25), and the daily driver
// and public tabs (US-26). Save sends only what changed (ME-02, then the
// avatar through ME-04 or ME-05) and returns to My profile with the saved
// toast.

const PROFILE = '/keylab/profile'
const CANT_SAVE = 'Can’t save yet'
const FRAME = { desktop: 180, phone: 160 }
const NO_VIEW: View = { zoom: 100, ox: 0, oy: 0 }

/** The picked file's size, or null when the browser cannot read it as an image. */
function imageSize(src: string): Promise<{ width: number; height: number } | null> {
  return new Promise((resolve) => {
    const img = new Image()
    img.onload = () => resolve({ width: img.naturalWidth, height: img.naturalHeight })
    img.onerror = () => resolve(null)
    img.src = src
  })
}

type Loaded = { me: Me; etag: string; saved: ProfileForm; savedPins: Pins }

function ErrorLine({ id, message }: { id: string; message: string }) {
  return (
    <p className="err" id={id}>
      <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="3" strokeLinecap="square" aria-hidden="true">
        <path d="M12 5v9M12 18v1" />
      </svg>
      <span>{message}</span>
    </p>
  )
}

function Field({
  id,
  label,
  extra,
  message,
  children,
}: {
  id: string
  label: string
  extra?: ReactNode
  message: ReactNode
  children: ReactNode
}) {
  return (
    <div className="fg">
      {/* The counter sits beside the label, not in it, so the field's name is just the label. */}
      <div className="fg-label">
        <label htmlFor={id}>{label}</label>
        {extra}
      </div>
      {children}
      <div id={`${id}-msg`} aria-live="polite">
        {message}
      </div>
    </div>
  )
}

function Loading() {
  return (
    <div className="ep-cards" aria-busy="true" aria-label="Loading your profile">
      <div className="card ep-card">
        <div className="ep-skel" style={{ width: 160, height: 26 }} />
        <div className="ep-two">
          <div className="ep-skel" style={{ height: 48 }} />
          <div className="ep-skel" style={{ height: 48 }} />
        </div>
        <div className="ep-skel" style={{ height: 96 }} />
      </div>
    </div>
  )
}

export default function EditProfilePage() {
  const navigate = useNavigate()
  const [loaded, setLoaded] = useState<Loaded | null>(null)
  const [loadError, setLoadError] = useState<string | null>(null)
  const [form, setForm] = useState<ProfileForm | null>(null)
  const [touched, setTouched] = useState<Partial<Record<FormField, boolean>>>({})
  const [tried, setTried] = useState(false)
  const [serverErrors, setServerErrors] = useState<Partial<Record<FormField, string>>>({})
  const [saving, setSaving] = useState(false)
  const [notice, setNotice] = useState<Notice | null>(null)
  const [pins, setPins] = useState<Pins | null>(null)
  const [pinError, setPinError] = useState<string | null>(null)
  const [builds, setBuilds] = useState<Build[] | null>(null)
  const names = usePartNames(builds ?? [])
  const [phone] = useState(() => typeof window !== 'undefined' && window.matchMedia?.('(max-width: 767px)').matches)
  const [shown, setShown] = useState<Shown>(null)
  const [avatarFile, setAvatarFile] = useState<File | null>(null)
  const [dropAvatar, setDropAvatar] = useState(false)
  const [view, setView] = useState<View>(NO_VIEW)

  useEffect(() => {
    document.title = 'Edit profile · KeyLab'
  }, [])

  const load = useCallback(() => {
    getMe()
      .then(({ me, etag }) => {
        const saved = formOf(me)
        const savedPins = pinsOf(me)
        setLoaded({ me, etag, saved, savedPins })
        setForm(saved)
        setPins(savedPins)
        setShown(me.avatarUrl ? { src: me.avatarUrl, img: { width: MIN_PX, height: MIN_PX } } : null)
      })
      .catch((error: unknown) => setLoadError(toApiProblem(error).userMessage))
  }, [])

  useEffect(load, [load])

  // The daily driver tiles: every build of mine, private ones locked (US-26).
  useEffect(() => {
    listMyBuilds({ page_size: 100 })
      .then((page) => setBuilds(page.data))
      .catch(() => setBuilds([]))
  }, [])

  const check = useUsernameCheck(form?.user ?? '', loaded?.saved.user)

  const errors = useMemo(() => {
    if (!form) {
      return {}
    }
    const local = fieldErrors(form)
    const merged: Partial<Record<FormField, string>> = { ...serverErrors, ...local }
    if (!local.user && check.state === 'taken') {
      merged.user = `@${form.user} is taken. Try another.`
    }
    return merged
  }, [form, serverErrors, check])

  if (!form || !loaded || !pins) {
    return (
      <div className="pf">
        <Head />
        {loadError ? (
          <div className="ep-alert" role="alert">
            Your profile could not be loaded. {loadError}{' '}
            <button
              type="button"
              className="kc sm"
              onClick={() => {
                setLoadError(null)
                load()
              }}
            >
              Try again
            </button>
          </div>
        ) : (
          <Loading />
        )}
      </div>
    )
  }

  const checking = check.state === 'checking'
  const bad = FIELD_ORDER.filter((field) => errors[field])
  const show = (field: FormField) =>
    !!errors[field] && (tried || !!touched[field] || !!serverErrors[field] || (field === 'user' && check.state === 'taken'))
  const patchNow = () => ({ ...patchOf(loaded.saved, form), ...pinsPatchOf(loaded.savedPins, pins) })
  const dirty = Object.keys(patchNow()).length > 0 || avatarFile !== null || dropAvatar
  const frame = phone ? FRAME.phone : FRAME.desktop

  const set = (field: FormField) => (event: { target: { value: string } }) => {
    const value = cleanInput(field, event.target.value)
    setForm((before) => (before ? { ...before, [field]: value } : before))
    if (serverErrors[field]) {
      setServerErrors(({ [field]: _gone, ...rest }) => rest)
    }
  }
  const touch = (field: FormField) => () => setTouched((before) => (before[field] ? before : { ...before, [field]: true }))

  const save = async () => {
    if (checking || saving) {
      return
    }
    if (bad.length > 0) {
      setTried(true)
      setNotice({
        kind: 'error',
        title: CANT_SAVE,
        body: `Fix ${bad.length} ${bad.length > 1 ? 'fields' : 'field'} marked in red.`,
      })
      return
    }
    const patch = patchNow()
    if (Object.keys(patch).length === 0 && !avatarFile && !dropAvatar) {
      navigate(PROFILE)
      return
    }
    setSaving(true)
    setNotice(null)
    try {
      if (Object.keys(patch).length > 0) {
        await updateProfile(patch, loaded.etag)
      }
      // The avatar goes after ME-02: it moves the profile's version, which ME-02's If-Match names.
      if (avatarFile && shown) {
        await uploadAvatar(avatarFile, cropOf(shown.img, view, frame))
      } else if (dropAvatar) {
        await removeAvatar()
      }
      navigate(PROFILE, { state: { saved: true } })
    } catch (error) {
      const problem = toApiProblem(error)
      const byField: Partial<Record<FormField, string>> = {}
      for (const [pointer, message] of Object.entries(problem.fieldErrors)) {
        const field = POINTER_FIELDS[pointer]
        if (field) {
          byField[field] = message
        }
      }
      setSaving(false)
      const pinProblem = problem.fieldErrors.dailyDriverBuildId
      const photoProblem = problem.fieldErrors.uploadId ?? problem.fieldErrors.crop
      if (photoProblem) {
        setNotice({ kind: 'error', title: 'Couldn’t save your photo', body: photoProblem })
        return
      }
      if (pinProblem) {
        setPinError(pinProblem)
      }
      if (pinProblem && Object.keys(byField).length === 0) {
        setNotice({ kind: 'error', title: CANT_SAVE, body: pinProblem })
      } else if (Object.keys(byField).length > 0) {
        setServerErrors(byField)
        setTried(true)
        const count = Object.keys(byField).length
        setNotice({
          kind: 'error',
          title: CANT_SAVE,
          body: `Fix ${count} ${count > 1 ? 'fields' : 'field'} marked in red.`,
        })
      } else if (problem.status === 412) {
        setNotice({
          kind: 'error',
          title: 'Your profile changed elsewhere',
          body: 'Reload to see the latest version, then make your edits again.',
        })
      } else {
        setNotice({
          kind: 'error',
          title: 'Couldn’t save your profile',
          body: 'Check your connection and try again. Your edits are still here.',
        })
      }
    }
  }

  const statusText = checking
    ? 'Checking username…'
    : saving
      ? 'Saving…'
      : bad.length > 0 && tried
        ? `${bad.length} ${bad.length > 1 ? 'fields need' : 'field needs'} a fix`
        : dirty
          ? 'Unsaved changes'
          : 'No changes yet'

  const userOk = !show('user') && !errors.user
  const userOkText =
    form.user === loaded.saved.user
      ? 'This is your current username.'
      : checking
        ? `Checking if @${form.user} is free…`
        : check.state === 'free'
          ? `✓ @${form.user} is available.`
          : ''

  const bioLength = charCount(form.bio)
  const bioCountBg = bioLength >= 150 ? '#FFC9BE' : bioLength >= 130 ? '#FFD24D' : '#FFFFFF'

  const input = (field: FormField, id: string) => ({
    id,
    className: 'inp',
    value: form[field],
    onChange: set(field),
    onBlur: touch(field),
    'aria-invalid': show(field),
    'aria-describedby': `${id}-msg`,
  })

  const message = (field: FormField, id: string, hint?: string) =>
    show(field) ? <ErrorLine id={`${id}-err`} message={errors[field] ?? ''} /> : hint ? <p className="hint">{hint}</p> : null

  return (
    <div className="pf">
      <Head username={loaded.saved.user} />
      {tried && bad.length > 0 && (
        <div className="ep-alert" role="alert">
          {errorSummary(errors)}
        </div>
      )}

      <div className="ep-body">
        <div className="ep-cards">
          <AvatarCard
            phone={phone}
            shown={shown}
            view={view}
            initials={initialsOf(form.name)}
            color={pins.avatarColor}
            onView={setView}
            onColor={(hex) => setPins((before) => (before ? { ...before, avatarColor: hex } : before))}
            onRemove={() => {
              setShown(null)
              setAvatarFile(null)
              setView(NO_VIEW)
              setDropAvatar(!!loaded.me.avatarUrl)
            }}
            onPick={async (file) => {
              if (!/^image\/(png|jpeg)$/.test(file.type)) {
                setNotice({ kind: 'error', title: 'That file won’t work', body: 'Use a PNG or JPG image.' })
                return
              }
              const src = URL.createObjectURL(file)
              const size = await imageSize(src)
              if (!size) {
                setNotice({ kind: 'error', title: 'That file won’t work', body: 'Use a PNG or JPG image.' })
                return
              }
              if (size.width < MIN_PX || size.height < MIN_PX) {
                setNotice({
                  kind: 'error',
                  title: 'That photo is too small',
                  body: `It is ${size.width} × ${size.height} px. Use one at least ${MIN_PX} × ${MIN_PX} px.`,
                })
                return
              }
              setShown({ src, img: size })
              setAvatarFile(file)
              setDropAvatar(false)
              setView(NO_VIEW)
            }}
          />
          <section aria-labelledby="ba-h" className="card ep-card">
            <h2 id="ba-h" className="h2">
              About you
            </h2>
            <div className="ep-two">
              <Field id="f-name" label="Display name" message={message('name', 'f-name')}>
                <input {...input('name', 'f-name')} maxLength={NAME_MAX} autoComplete="nickname" />
              </Field>
              <Field
                id="f-user"
                label="Username"
                message={
                  show('user') ? (
                    <ErrorLine id="f-user-err" message={errors.user ?? ''} />
                  ) : userOk && userOkText ? (
                    <p className={checking ? 'hint' : 'ok'}>{userOkText}</p>
                  ) : null
                }
              >
                <div className="pre">
                  <span aria-hidden="true">@</span>
                  <input
                    {...input('user', 'f-user')}
                    maxLength={20}
                    autoComplete="username"
                    spellCheck={false}
                    autoCapitalize="none"
                  />
                </div>
              </Field>
            </div>
            <Field
              id="f-bio"
              label="Bio"
              extra={
                <span className="mono fg-count" aria-hidden="true" style={{ background: bioCountBg }}>
                  {bioLength}/{BIO_MAX}
                </span>
              }
              message={
                <p className="hint">
                  {bioLength >= 150 ? `${BIO_MAX - bioLength} characters left.` : 'A line or two about how you like your keyboards to sound.'}
                </p>
              }
            >
              <textarea
                id="f-bio"
                className="inp"
                rows={3}
                value={form.bio}
                onChange={set('bio')}
                aria-describedby="f-bio-msg"
              />
            </Field>
            <Field id="f-loc" label="Location" message={message('loc', 'f-loc', 'Optional. Shown under your name.')}>
              <input {...input('loc', 'f-loc')} maxLength={LOC_MAX} autoComplete="address-level2" placeholder="City, country" />
            </Field>
          </section>

          <section aria-labelledby="ln-h" className="card ep-card">
            <div className="ep-card-head">
              <h2 id="ln-h" className="h2">
                Links
              </h2>
              <p className="sub">All optional. They show as buttons on your profile.</p>
            </div>
            <div className="ep-two">
              <Field id="f-web" label="Website" message={message('web', 'f-web')}>
                <input {...input('web', 'f-web')} inputMode="url" autoComplete="url" placeholder="https://" />
              </Field>
              <Field id="f-yt" label="YouTube" message={message('yt', 'f-yt')}>
                <div className="pre">
                  <span aria-hidden="true">youtube.com/@</span>
                  <input {...input('yt', 'f-yt')} spellCheck={false} autoCapitalize="none" />
                </div>
              </Field>
              <Field id="f-ig" label="Instagram" message={message('ig', 'f-ig')}>
                <div className="pre">
                  <span aria-hidden="true">instagram.com/</span>
                  <input {...input('ig', 'f-ig')} spellCheck={false} autoCapitalize="none" />
                </div>
              </Field>
              <Field id="f-dc" label="Discord username" message={message('dc', 'f-dc')}>
                <input {...input('dc', 'f-dc')} spellCheck={false} autoCapitalize="none" />
              </Field>
            </div>
          </section>

          <DailyDriverCard
            builds={builds}
            names={names}
            pinned={pins.dailyDriver}
            error={pinError}
            onPin={(id) => {
              setPinError(null)
              setPins((before) => (before ? { ...before, dailyDriver: id } : before))
            }}
            onLocked={(build) =>
              setNotice({
                kind: 'info',
                title: `${build.name} is private`,
                body: 'Make it public in My builds to pin it as your daily driver.',
              })
            }
          />
          <PublicTabsCard
            tabs={pins.tabs}
            onChange={(key, on) =>
              setPins((before) => (before ? { ...before, tabs: { ...before.tabs, [key]: on } } : before))
            }
          />
        </div>

        <aside className="ep-preview" aria-labelledby="pv-h">
          <div className="card ep-preview-card">
            <h2 id="pv-h" className="lbl">
              Preview
            </h2>
            {/* Inert: the buttons show what visitors get, they do nothing here. */}
            <div className="ep-preview-frame" inert>
              <ProfileHeader
                compact
                headingLevel={3}
                person={{
                  displayName: form.name.trim() || 'Your name',
                  handle: `@${form.user || 'username'}`,
                  plan: loaded.me.plan === 'pro' ? 'pro' : 'free',
                  bio: form.bio,
                  location: form.loc,
                  joined: joinedLabel(loaded.me.joinedAt),
                  initials: initialsOf(form.name),
                  avatarColor: pins.avatarColor,
                  avatar: shown
                    ? avatarFile
                      ? { src: shown.src, crop: { ...cropOf(shown.img, view, frame), ...shown.img } }
                      : { src: shown.src }
                    : null,
                }}
                actions={
                  <>
                    <button type="button" className="kc ph-follow wide">
                      + Follow
                    </button>
                    <button type="button" className="kc coral">
                      ▶ Try their setup
                    </button>
                    <button type="button" className="kc icon" aria-label="More">
                      ···
                    </button>
                  </>
                }
              />
            </div>
            <p className="mono ep-preview-note">THIS IS HOW OTHER PEOPLE SEE YOUR HEADER</p>
          </div>
        </aside>
      </div>

      <div className="ep-bar">
        <p id="save-status" role="status" className="mono ep-status">
          {statusText}
        </p>
        <Link className="kc" to={PROFILE}>
          Cancel
        </Link>
        <button
          type="button"
          className="kc primary"
          aria-disabled={checking || saving}
          aria-describedby="save-status"
          onClick={save}
        >
          {checking ? 'Checking…' : saving ? 'Saving…' : 'Save changes'}
        </button>
      </div>

      {/* "Can't save yet" goes once every field is fixed. */}
      {notice && !(notice.title === CANT_SAVE && bad.length === 0) && (
        <Toast notice={notice} onDismiss={() => setNotice(null)} />
      )}
    </div>
  )
}

function Head({ username }: { username?: string }) {
  return (
    <div className="ep-head">
      <div className="ep-head-title">
        <Link className="tl ep-back-link" to={PROFILE}>
          ← Back to profile
        </Link>
        <div style={{ display: 'flex', alignItems: 'center', gap: 12 }}>
          <Link className="kc icon ep-back-icon" to={PROFILE} aria-label="Back to profile">
            <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="3" strokeLinecap="square" aria-hidden="true">
              <path d="M15 5l-7 7 7 7" />
            </svg>
          </Link>
          <h1 className="h1">Edit profile</h1>
        </div>
      </div>
      <p className="sub">
        Changes go live when you save. Your username is also your profile link: keylab.app/{username ?? 'username'}.
      </p>
    </div>
  )
}
