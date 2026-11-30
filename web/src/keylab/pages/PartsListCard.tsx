import { useEffect, useState } from 'react'
import { getPartsList, partsListText, quantityLabel, type Build, type PartsListItem } from '../api/builds.ts'

// US-10: BuildsDesktop's and BuildsMobile's Parts list. The rows come from
// BLD-07 (case, plate, PCB, switches with spares, keycaps, stabilizers, mods);
// Copy list copies them as plain text. Shops are a placeholder until a story
// adds them.

type State = { key: string; items: PartsListItem[] | null; failed: boolean }

export default function PartsListCard({ build }: { build: Build }) {
  const key = `${build.id}:${build.version}`
  const [state, setState] = useState<State>({ key, items: null, failed: false })
  const [copied, setCopied] = useState<'yes' | 'no' | null>(null)

  useEffect(() => {
    let active = true
    getPartsList(build.id).then(
      (list) => active && setState({ key, items: list.items, failed: false }),
      () => active && setState({ key, items: null, failed: true }),
    )
    return () => {
      active = false
    }
  }, [build.id, key])

  useEffect(() => {
    if (!copied) return
    const t = window.setTimeout(() => setCopied(null), 1600)
    return () => window.clearTimeout(t)
  }, [copied])

  const current = state.key === key ? state : { key, items: null, failed: false }
  const items = current.items

  function copy() {
    if (!items || !navigator.clipboard) {
      setCopied('no')
      return
    }
    navigator.clipboard.writeText(partsListText(items)).then(
      () => setCopied('yes'),
      () => setCopied('no'),
    )
  }

  return (
    <section aria-labelledby="parts-h" className="bld-parts" data-testid="parts-list">
      <div className="bld-parts-head">
        <h2 id="parts-h" className="bld-parts-h">
          Parts list
        </h2>
        <button type="button" className="kc sm" onClick={copy} aria-disabled={!items} data-testid="copy-list">
          {copied === 'yes' ? 'Copied' : 'Copy list'}
        </button>
      </div>
      {current.failed ? (
        <p className="bld-parts-note" role="alert">
          The parts list could not be loaded. Reload to try again.
        </p>
      ) : !items ? (
        <p className="bld-parts-note">Loading the parts…</p>
      ) : (
        <ul className="bld-parts-list">
          {items.map((item, i) => (
            <li key={`${item.part}:${i}`} className="bld-part" data-testid="part-row">
              <span className="mono bld-part-q">{quantityLabel(item)}</span>
              <span className="bld-part-text">
                <span className="bld-part-name">{item.name}</span>
                <span className="mono bld-part-note">{item.note}</span>
              </span>
            </li>
          ))}
        </ul>
      )}
      {copied === 'no' && (
        <p className="bld-parts-note" role="alert">
          Copy did not work. Select the list and copy it.
        </p>
      )}
      <p className="bld-parts-shops">Prices and shops: coming soon</p>
    </section>
  )
}
