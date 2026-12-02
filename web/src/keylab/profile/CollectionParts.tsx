import { useEffect, useState, type FormEvent } from 'react'
import { addToCollection, createCollection, deleteCollection, itemOf, removeFromCollection, updateCollection, type CollectionTarget } from '../api/collections.ts'
import { getCollection, listUserCollections, type Collection } from '../api/people.ts'
import { getMe } from '../api/profile.ts'
import { toApiProblem } from '../api/problem.ts'
import { useHealth } from '../api/useHealth.ts'
import type { Notice } from '../admin/Toast.tsx'
import './collections.css'

// US-22: collections of builds and switches (ProfileDesktop, ProfileMobile).
// "Collect" on a build or switch card opens a list of the member's
// collections to tick; the owner's open collection gets rename, visibility
// and delete. The design shows New collection and the toast copy; the
// controls for renaming and deleting are not drawn, so they follow the
// page's small key-cap buttons.

function FolderIcon() {
  return (
    <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.6" strokeLinejoin="miter" aria-hidden="true">
      <path d="M3 6h7l2 2h9v11H3z" />
    </svg>
  )
}

/** The Collect button on a card; nothing for guests. */
export function CollectButton({ target, name, notify }: { target: CollectionTarget; name: string; notify?: (n: Notice) => void }) {
  const health = useHealth()
  const [open, setOpen] = useState(false)
  if (health.state !== 'ok' || !health.health.authenticated) return null
  return (
    <>
      <button type="button" className="kc sm" onClick={() => setOpen(true)} aria-label={`Add ${name} to a collection`} data-testid="collect">
        <FolderIcon />
        Collect
      </button>
      {open && <CollectDialog target={target} name={name} onClose={() => setOpen(false)} notify={notify} />}
    </>
  )
}

type Row = { c: Collection; item: string | null; busy: boolean }

function CollectDialog({ target, name, onClose, notify }: { target: CollectionTarget; name: string; onClose: () => void; notify?: (n: Notice) => void }) {
  const [rows, setRows] = useState<Row[] | null>(null)
  const [problem, setProblem] = useState<string | null>(null)
  const [newName, setNewName] = useState('')

  useEffect(() => {
    let live = true
    getMe()
      .then(({ me }) => listUserCollections(me.username, { page_size: 50 }))
      .then((page) => Promise.all(page.data.map((c) => getCollection(c.id))))
      .then((full) => live && setRows(full.map((c) => ({ c, item: itemOf(c, target), busy: false }))))
      .catch((e: unknown) => live && setProblem(toApiProblem(e).userMessage))
    return () => {
      live = false
    }
  }, [target])

  useEffect(() => {
    const onKey = (event: globalThis.KeyboardEvent) => {
      if (event.key === 'Escape') onClose()
    }
    window.addEventListener('keydown', onKey)
    return () => window.removeEventListener('keydown', onKey)
  }, [onClose])

  const set = (id: string, change: Partial<Row>) => setRows((now) => (now ?? []).map((r) => (r.c.id === id ? { ...r, ...change } : r)))

  const toggle = async (row: Row) => {
    set(row.c.id, { busy: true })
    try {
      if (row.item) {
        await removeFromCollection(row.c.id, row.item)
        set(row.c.id, { item: null, busy: false })
      } else {
        const c = await addToCollection(row.c.id, target)
        set(row.c.id, { c, item: itemOf(c, target), busy: false })
        notify?.({ kind: 'success', title: `Added to ${c.name}`, body: '' })
      }
    } catch (e) {
      set(row.c.id, { busy: false })
      setProblem(toApiProblem(e).userMessage)
    }
  }

  const create = async (event: FormEvent) => {
    event.preventDefault()
    const title = newName.trim()
    if (!title) return
    try {
      const made = await createCollection({ name: title })
      const c = await addToCollection(made.id, target)
      setRows((now) => [{ c, item: itemOf(c, target), busy: false }, ...(now ?? [])])
      setNewName('')
      notify?.({ kind: 'success', title: 'Collection created', body: `${name} is in ${c.name}.` })
    } catch (e) {
      setProblem(toApiProblem(e).userMessage)
    }
  }

  return (
    <div className="pv-dialog" role="dialog" aria-modal="true" aria-labelledby="collect-h" data-testid="collect-dialog">
      <button type="button" className="pv-dialog-back" aria-label="Close" onClick={onClose} tabIndex={-1} />
      <div className="card pv-dialog-body">
        <div className="pv-card-head">
          <h2 id="collect-h" className="h2">
            Add to a collection
          </h2>
          <button type="button" className="kc icon pv-dialog-x" aria-label="Close" onClick={onClose} autoFocus>
            <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="3" strokeLinecap="square" aria-hidden="true">
              <path d="M6 6l12 12M18 6L6 18" />
            </svg>
          </button>
        </div>
        <p className="sub">{name}</p>
        {problem && (
          <p className="sub" role="alert">
            {problem}
          </p>
        )}
        {rows === null && !problem && <span className="ep-skel cl-skel" />}
        {rows && rows.length === 0 && <p className="sub">No collections yet. Make one below.</p>}
        <ul className="cl-list">
          {(rows ?? []).map((r) => (
            <li key={r.c.id}>
              <label className="cl-row">
                <input type="checkbox" checked={r.item !== null} disabled={r.busy} onChange={() => void toggle(r)} />
                <span className="cl-name">{r.c.name}</span>
                <span className={r.c.visibility === 'private' ? 'sticker pv-vis' : 'sticker pv-vis pub'}>{r.c.visibility === 'private' ? 'Private' : 'Public'}</span>
              </label>
            </li>
          ))}
        </ul>
        <form className="cl-new" onSubmit={create}>
          <label className="sr-only" htmlFor="cl-new-name">
            New collection name
          </label>
          <input id="cl-new-name" className="cl-input" maxLength={60} placeholder="New collection, like “Office quiet”" value={newName} onChange={(e) => setNewName(e.target.value)} />
          <button type="submit" className="kc sm" disabled={!newName.trim()}>
            Create
          </button>
        </form>
      </div>
    </div>
  )
}

/** New collection on My profile: an untitled private one, opened at once. */
export function NewCollectionButton({ onMade, notify }: { onMade: (c: Collection) => void; notify: (n: Notice) => void }) {
  const [busy, setBusy] = useState(false)
  const make = async () => {
    setBusy(true)
    try {
      const c = await createCollection({ name: 'Untitled collection', visibility: 'private' })
      onMade(c)
      notify({ kind: 'success', title: 'Collection created', body: 'Rename it and add builds or switches from any card.' })
    } catch (e) {
      notify({ kind: 'error', title: 'That didn’t work', body: toApiProblem(e).userMessage })
    } finally {
      setBusy(false)
    }
  }
  return (
    <button type="button" className="newb pv-newcol" onClick={() => void make()} disabled={busy} data-testid="new-collection">
      <span className="plus">
        <svg width="30" height="30" viewBox="0 0 24 24" fill="none" stroke="#000" strokeWidth="3.2" strokeLinecap="square" aria-hidden="true">
          <path d="M12 4v16M4 12h16" />
        </svg>
      </span>
      <span className="newb-t">New collection</span>
    </button>
  )
}

/** Rename, describe, make public or private, or delete the open collection (its owner only). */
export function CollectionTools({
  c,
  onChange,
  onDeleted,
  notify,
}: {
  c: Collection
  onChange: (c: Collection) => void
  onDeleted: (id: string) => void
  notify: (n: Notice) => void
}) {
  const [editing, setEditing] = useState(false)
  const [name, setName] = useState(c.name)
  const [description, setDescription] = useState(c.description ?? '')
  const [confirming, setConfirming] = useState(false)
  const [busy, setBusy] = useState(false)

  const run = async (work: () => Promise<void>) => {
    setBusy(true)
    try {
      await work()
    } catch (e) {
      const problem = toApiProblem(e)
      notify({ kind: 'error', title: problem.status === 412 ? 'Changed somewhere else' : 'That didn’t work', body: problem.userMessage })
    } finally {
      setBusy(false)
    }
  }

  const save = (event: FormEvent) => {
    event.preventDefault()
    void run(async () => {
      onChange(await updateCollection(c, { name: name.trim(), description: description.trim() || null }))
      setEditing(false)
    })
  }
  const flip = () =>
    void run(async () => {
      const next = await updateCollection(c, { visibility: c.visibility === 'private' ? 'public' : 'private' })
      onChange(next)
      notify({ kind: 'success', title: next.visibility === 'public' ? 'Collection is public' : 'Collection is private', body: '' })
    })
  const remove = () =>
    void run(async () => {
      await deleteCollection(c.id)
      onDeleted(c.id)
      notify({ kind: 'info', title: `Deleted ${c.name}`, body: '' })
    })

  if (editing) {
    return (
      <form className="cl-edit" onSubmit={save}>
        <label className="lbl" htmlFor="cl-name">
          Name
        </label>
        <input id="cl-name" className="cl-input" maxLength={60} value={name} onChange={(e) => setName(e.target.value)} autoFocus />
        <label className="lbl" htmlFor="cl-desc">
          Description
        </label>
        <input id="cl-desc" className="cl-input" maxLength={160} value={description} onChange={(e) => setDescription(e.target.value)} />
        <div className="cl-tools">
          <button type="submit" className="kc sm primary" disabled={busy || !name.trim()}>
            Save
          </button>
          <button type="button" className="kc sm" onClick={() => setEditing(false)}>
            Cancel
          </button>
        </div>
      </form>
    )
  }
  return (
    <div className="cl-tools">
      <button
        type="button"
        className="kc sm"
        onClick={() => {
          setName(c.name)
          setDescription(c.description ?? '')
          setEditing(true)
        }}
      >
        Rename
      </button>
      <button type="button" className="kc sm" onClick={flip} disabled={busy}>
        {c.visibility === 'private' ? 'Make public' : 'Make private'}
      </button>
      {confirming ? (
        <>
          <button type="button" className="kc sm coral" onClick={remove} disabled={busy} data-testid="delete-collection">
            Delete for good
          </button>
          <button type="button" className="kc sm" onClick={() => setConfirming(false)}>
            Keep it
          </button>
        </>
      ) : (
        <button type="button" className="kc sm" onClick={() => setConfirming(true)}>
          Delete
        </button>
      )}
    </div>
  )
}
