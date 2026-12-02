import { useEffect, useState, type ReactNode } from 'react'
import { Link } from 'react-router'
import type { Build } from '../api/builds.ts'
import { getCollection, listUserActivity, listUserBuilds, listUserCollections, type ActivityItem, type Collection, type Page, listUserLikes } from '../api/people.ts'
import { toApiProblem } from '../api/problem.ts'
import { whenLabel } from '../builder/savedBuild.ts'
import { removeFromCollection } from '../api/collections.ts'
import type { Notice } from '../admin/Toast.tsx'
import { CollectionTools, NewCollectionButton } from './CollectionParts.tsx'

// The lists under a profile's tabs (US-17): builds (SOC-02), collections
// (SOC-04, SOC-05) and activity (SOC-06), read the first time their tab
// opens, with Load more for the next page. Shared by My profile and a
// public profile.

export type Listed<T> = { state: 'loading' } | { state: 'error'; message: string } | { state: 'ready'; data: T[]; next: string | null; more: boolean }

/** One list of a profile, read when `active` first turns true; `loadMore` reads the next page. */
export function useProfileList<T>(
  key: string,
  active: boolean,
  read: (token?: string) => Promise<Page<T>>,
): { list: Listed<T>; loadMore: () => void; replace: (fn: (data: T[]) => T[]) => void } {
  const [held, setHeld] = useState<{ key: string; list: Listed<T> } | null>(null)
  const list: Listed<T> = held?.key === key ? held.list : { state: 'loading' }
  const started = held?.key === key

  useEffect(() => {
    if (!active || started) return
    let live = true
    read().then(
      (page) => live && setHeld({ key, list: { state: 'ready', data: page.data, next: page.nextPageToken, more: false } }),
      (e: unknown) => live && setHeld({ key, list: { state: 'error', message: toApiProblem(e).userMessage } }),
    )
    return () => {
      live = false
    }
    // `read` is rebuilt every render; `key` names what it reads.
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [active, key, started])

  const loadMore = () => {
    if (list.state !== 'ready' || !list.next || list.more) return
    setHeld({ key, list: { ...list, more: true } })
    read(list.next).then(
      (page) => setHeld({ key, list: { state: 'ready', data: [...list.data, ...page.data], next: page.nextPageToken, more: false } }),
      () => setHeld({ key, list: { ...list, more: false } }),
    )
  }
  const replace = (fn: (data: T[]) => T[]) => {
    if (list.state === 'ready') setHeld({ key, list: { ...list, data: fn(list.data) } })
  }
  return { list, loadMore, replace }
}

export function useUserBuilds(username: string, active: boolean) {
  return useProfileList<Build>(`b:${username}`, active, (token) => listUserBuilds(username, { page_size: 24, page_token: token }))
}

/** SOC-03 (US-21): builds they liked, newest like first. */
export function useUserLikes(username: string, active: boolean) {
  return useProfileList<Build>(`l:${username}`, active, (token) => listUserLikes(username, { page_size: 24, page_token: token }))
}

export function useUserCollections(username: string, active: boolean) {
  return useProfileList<Collection>(`c:${username}`, active, (token) => listUserCollections(username, { page_size: 24, page_token: token }))
}

export function useUserActivity(username: string, active: boolean) {
  return useProfileList<ActivityItem>(`a:${username}`, active, (token) => listUserActivity(username, { page_size: 20, page_token: token }))
}

export function LoadMore({ list, onMore, label }: { list: Listed<unknown>; onMore: () => void; label: string }) {
  if (list.state !== 'ready' || !list.next) return null
  return (
    <button type="button" className="kc pv-more" onClick={onMore} disabled={list.more}>
      {list.more ? 'Loading…' : label}
    </button>
  )
}

export function ListProblem({ list }: { list: Listed<unknown> }) {
  if (list.state === 'loading') return <p className="sub" aria-busy="true">Loading…</p>
  if (list.state === 'error')
    return (
      <p className="err" role="alert">
        {list.message}
      </p>
    )
  return null
}

const FALLBACK_SWATCH = ['#FFD24D', '#99D6FF', '#C6F079', '#F16B53']

function swatches(c: Collection): string[] {
  const colors = (c.items ?? []).map((i) => (i.kind === 'switch' ? i.switch?.stemColor : i.build?.case?.color) ?? '')
  const real = colors.filter(Boolean)
  return real.length > 0 ? real.slice(0, 4) : FALLBACK_SWATCH.slice(0, 1)
}

function countLine(c: Collection): string {
  const items = c.items ?? []
  const n = c.itemCount ?? items.length
  return `${n} ${n === 1 ? 'item' : 'items'}`.toUpperCase()
}

/** The folders, and the picked one opened below with its builds and switches. */
export function CollectionsPanel({
  list,
  own,
  emptyText,
  extra,
  owner,
}: {
  list: Listed<Collection>
  own: boolean
  emptyText: string
  extra?: ReactNode
  /** On My profile (US-22): New collection, the open one's tools, and removing items. */
  owner?: { notify: (n: Notice) => void; replace: (fn: (data: Collection[]) => Collection[]) => void }
}) {
  const [picked, setPicked] = useState<string | null>(null)
  const [open, setOpen] = useState<Collection | null>(null)
  const data = list.state === 'ready' ? list.data : []
  const current = picked ?? data[0]?.id ?? null

  useEffect(() => {
    if (!current) return
    let live = true
    getCollection(current).then(
      (c) => live && setOpen(c),
      () => live && setOpen(null),
    )
    return () => {
      live = false
    }
  }, [current])

  return (
    <>
      <ListProblem list={list} />
      <div className="pv-folders">
        {data.map((c) => (
          <button key={c.id} type="button" className="folder" aria-pressed={c.id === current} onClick={() => setPicked(c.id === current ? '' : c.id)}>
            <span className="ftab" aria-hidden="true" />
            <span aria-hidden="true" className="folder-sw">
              {swatches(c).map((w, i) => (
                <span key={i} style={{ background: w }} />
              ))}
            </span>
            <span className="folder-name">{c.name}</span>
            <span className="folder-foot">
              <span className="mono">{countLine(c)}</span>
              <span className={c.visibility === 'private' ? 'sticker pv-vis' : 'sticker pv-vis pub'}>{c.visibility === 'private' ? 'Private' : 'Public'}</span>
            </span>
          </button>
        ))}
        {extra}
        {owner && list.state === 'ready' && (
          <NewCollectionButton
            notify={owner.notify}
            onMade={(c) => {
              owner.replace((d) => [c, ...d])
              setPicked(c.id)
              setOpen(c)
            }}
          />
        )}
      </div>
      {list.state === 'ready' && data.length === 0 && <p className="sub">{emptyText}</p>}
      {open && open.id === current && (
        <section aria-labelledby="col-h" className="card pv-col">
          <div className="pv-card-head">
            <h3 id="col-h" className="h2 pv-col-h">
              {open.name}
            </h3>
            <span className={open.visibility === 'private' ? 'sticker pv-vis' : 'sticker pv-vis pub'}>{open.visibility === 'private' ? 'Private' : 'Public'}</span>
            <span className="mono pv-dd-name">{countLine(open)}</span>
          </div>
          {open.description && <p className="sub">{open.description}</p>}
          {owner && (
            <CollectionTools
              key={`${open.id}:${open.version}`}
              c={open}
              notify={owner.notify}
              onChange={(c) => {
                setOpen(c)
                owner.replace((d) => d.map((x) => (x.id === c.id ? c : x)))
              }}
              onDeleted={(id) => {
                owner.replace((d) => d.filter((x) => x.id !== id))
                setOpen(null)
                setPicked('')
              }}
            />
          )}
          {(open.items ?? []).length === 0 && (
            <p className="sub">{own ? 'Empty for now. Add builds and switches from any card.' : 'Nothing in here yet.'}</p>
          )}
          <div className="pv-col-items">
            {(open.items ?? []).map((i) => {
              const tile =
              i.kind === 'build' && i.build ? (
                <Link key={i.id} className="tile pv-col-tile" to={`/keylab/b/${i.build.id}`}>
                  <span aria-hidden="true" className="pv-col-thumb" style={{ background: i.build.case?.color ?? '#99D6FF' }} />
                  <span className="pv-col-t">
                    <span className="pv-col-n">{i.build.name}</span>
                    <span className="mono pv-col-s">BUILD · {i.build.layout === 'tkl' ? 'TKL' : `${i.build.layout}%`}</span>
                  </span>
                </Link>
              ) : i.switch ? (
                <Link key={i.id} className="tile pv-col-tile" to={`/keylab/library/${i.switch.slug}`}>
                  <span aria-hidden="true" className="pv-col-thumb" style={{ background: i.switch.stemColor ?? '#FFD24D' }} />
                  <span className="pv-col-t">
                    <span className="pv-col-n">{i.switch.name}</span>
                    <span className="mono pv-col-s">SWITCH · {i.switch.type?.toUpperCase()}</span>
                  </span>
                </Link>
              ) : null
              if (!tile || !owner) return tile
              const label = i.build?.name ?? i.switch?.name ?? 'item'
              return (
                <span key={i.id} className="cl-item">
                  {tile}
                  <button
                    type="button"
                    className="kc icon sm cl-item-x"
                    aria-label={`Remove ${label} from ${open.name}`}
                    onClick={() =>
                      void removeFromCollection(open.id, i.id).then(
                        () => {
                          const next = { ...open, items: (open.items ?? []).filter((x) => x.id !== i.id), itemCount: Math.max(0, (open.itemCount ?? 1) - 1) }
                          setOpen(next)
                          owner.replace((d) => d.map((x) => (x.id === next.id ? { ...x, items: next.items, itemCount: next.itemCount } : x)))
                        },
                        (e: unknown) => owner.notify({ kind: 'error', title: 'That didn’t work', body: toApiProblem(e).userMessage }),
                      )
                    }
                  >
                    <svg width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="3.4" strokeLinecap="square" aria-hidden="true">
                      <path d="M6 6l12 12M18 6L6 18" />
                    </svg>
                  </button>
                </span>
              )
            })}
          </div>
        </section>
      )}
    </>
  )
}

const VERB: Record<string, string> = {
  published: 'published',
  tried: 'tried',
  followed: 'followed',
  liked: 'liked',
  badge: 'earned the badge',
  collection: 'added to a collection:',
}

const DOT: Record<string, string> = {
  published: '#FFD24D',
  tried: '#99D6FF',
  followed: '#C6F079',
  liked: '#F16B53',
  badge: '#2C2A5A',
  collection: '#FFF1C7',
}

export function ActivityPanel({ list, onMore, own }: { list: Listed<ActivityItem>; onMore: () => void; own: boolean }) {
  const data = list.state === 'ready' ? list.data : []
  return (
    <div className="pv-activity">
      <ListProblem list={list} />
      {list.state === 'ready' && data.length === 0 && (
        <div className="card pv-empty left">
          <h3 className="h2">Nothing here yet</h3>
          <p className="sub">Builds, follows and switches tried show up here as a timeline.</p>
        </div>
      )}
      <ol className="pv-tl">
        {data.map((a) => (
          <li key={a.id ?? `${a.kind}${a.at}`} className="pv-tl-row">
            <span aria-hidden="true" className="pv-tl-dot" style={{ background: DOT[a.kind] ?? '#FFD24D' }} />
            <span className="pv-tl-t">
              <span>
                <strong>{own ? 'You' : (a.actor?.displayName ?? a.actor?.username)}</strong> {VERB[a.kind] ?? a.kind}{' '}
                {a.target?.href ? (
                  <Link className="tl" to={a.target.href}>
                    {a.target.label}
                  </Link>
                ) : (
                  <strong>{a.target?.label}</strong>
                )}
              </span>
              <span className="mono pv-tl-time">{whenLabel(a.at)}</span>
            </span>
          </li>
        ))}
      </ol>
      <LoadMore list={list} onMore={onMore} label="Load older activity" />
    </div>
  )
}
