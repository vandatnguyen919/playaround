import { get, keylab, type Schemas } from './client.ts'

// ME-06 (US-01): the three onboarding answers. Each can be skipped (null).
// `answeredAt` is null until the member finished or skipped onboarding once,
// which is how the app shows it once per account.

export type Onboarding = Schemas['Onboarding']
export type OnboardingAnswers = Schemas['OnboardingAnswers']
export type Experience = NonNullable<Onboarding['experience']>
export type SoundProfile = NonNullable<Onboarding['soundProfile']>
export type OnboardingLayout = NonNullable<Onboarding['layout']>

export function getOnboarding(): Promise<OnboardingAnswers> {
  return get('/me/onboarding')
}

export async function saveOnboarding(answers: Onboarding): Promise<void> {
  await keylab.put('/me/onboarding', answers, { headers: { 'Content-Type': 'application/json' } })
}
