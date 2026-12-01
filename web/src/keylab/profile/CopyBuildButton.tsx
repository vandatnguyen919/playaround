import { useState } from 'react'
import { useNavigate } from 'react-router'
import { copyBuild, type Build } from '../api/builds.ts'
import { toApiProblem } from '../api/problem.ts'
import { useHealth } from '../api/useHealth.ts'
import type { Notice } from '../admin/Toast.tsx'
import { saveBuild } from '../builder/buildState.ts'
import { builderStateOf, shortSpec, type PartNames } from '../builder/savedBuild.ts'

// US-15: copy someone's public build into my builds (BLD-06), then open the
// copy in the builder to remix it. Members only; no design draws it, so it
// is one of the card's small key-cap buttons.

function CopyIcon() {
  return (
    <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.6" aria-hidden="true">
      <path d="M8 8h12v12H8z" />
      <path d="M4 16V4h12" />
    </svg>
  )
}

export function CopyBuildButton({ build, names, notify, big = false }: { build: Build; names: PartNames; notify?: (n: Notice) => void; big?: boolean }) {
  const health = useHealth()
  const navigate = useNavigate()
  const [busy, setBusy] = useState(false)
  if (health.state !== 'ok' || !health.health.authenticated || build.visibility !== 'public') return null

  const copy = async () => {
    setBusy(true)
    try {
      const mine = await copyBuild(build.id)
      saveBuild(builderStateOf(mine, names.mods, true, shortSpec(mine, names)))
      navigate('/keylab')
    } catch (e) {
      setBusy(false)
      notify?.({ kind: 'error', title: 'That didn’t work', body: toApiProblem(e).userMessage })
    }
  }
  return (
    <button type="button" className={big ? 'kc' : 'kc sm'} onClick={() => void copy()} disabled={busy} aria-label={`Copy ${build.name} to my builds`} data-testid="copy-build">
      <CopyIcon />
      {busy ? 'Copying…' : 'Copy to my builds'}
    </button>
  )
}
