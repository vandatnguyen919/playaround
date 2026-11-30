import { useEffect, useRef } from 'react'
import { useLocation, useNavigate } from 'react-router'
import { getOnboarding } from '../api/onboarding.ts'
import { loadGuestBuilds } from '../builder/guestBuilds.ts'

/**
 * US-01: a member who has not finished or skipped onboarding is sent to it,
 * once per account (ME-06's `answeredAt`), when they open the builder's home
 * (where the app lands); a link to a page of its own opens that page. Builds
 * kept as a guest are imported first (US-13): onboarding shows next visit.
 */
export function useOnboardingGate(signedIn: boolean): void {
  const navigate = useNavigate()
  const { pathname } = useLocation()
  const atHome = pathname === '/keylab' || pathname === '/keylab/'
  const checked = useRef(false)

  useEffect(() => {
    if (!signedIn || !atHome || checked.current || loadGuestBuilds()) return
    checked.current = true
    getOnboarding().then(
      (answers) => {
        if (!answers.answeredAt) navigate('/keylab/onboarding', { replace: true })
      },
      () => {
        // Not known: let the member build; it is asked again next visit.
      },
    )
  }, [signedIn, atHome, navigate])
}
