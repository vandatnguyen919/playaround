import { useEffect, useState } from 'react'
import { checkUsername } from '../api/profile.ts'
import { usernameShape } from './profileForm.ts'

// ME-03 while the member types (US-24): one call 650 ms after the last key,
// as the design waits, and only for a well-formed name that is not their own.
// A failed check says nothing; Save still gets the server's answer.

export type UsernameCheck =
  | { state: 'idle' }
  | { state: 'checking'; user: string }
  | { state: 'free'; user: string }
  | { state: 'taken'; user: string }

const WAIT_MS = 650

export function useUsernameCheck(user: string, current: string | undefined): UsernameCheck {
  const [result, setResult] = useState<UsernameCheck>({ state: 'idle' })
  const wanted = current !== undefined && user !== current && usernameShape(user) === 'ok'

  useEffect(() => {
    if (!wanted) {
      return
    }
    // Until the answer comes, the render below says "checking": the last
    // result is for another name.
    const controller = new AbortController()
    const timer = window.setTimeout(() => {
      checkUsername(user, controller.signal)
        .then((answer) => {
          if (!controller.signal.aborted) {
            setResult({ state: answer.available ? 'free' : 'taken', user })
          }
        })
        .catch(() => {
          if (!controller.signal.aborted) {
            setResult({ state: 'idle' })
          }
        })
    }, WAIT_MS)
    return () => {
      window.clearTimeout(timer)
      controller.abort()
    }
  }, [user, wanted])

  // A result for another name (typed meanwhile) is no answer for this one.
  if (!wanted || ('user' in result && result.user !== user)) {
    return wanted ? { state: 'checking', user } : { state: 'idle' }
  }
  return result
}
