import type { Sample } from './onboarding.ts'

// The design's stand-in keystroke for each sound (MktOnboarding.dc.html):
// filtered noise for the click and a falling tone for the thump, a press then
// a softer release. Onboarding plays it before any switch is picked; the
// builder then plays the real recordings.

let ctx: AudioContext | null = null

export function playSample(s: Sample, strokes: 1 | 2 = 2): void {
  try {
    if (!ctx) {
      const AC = window.AudioContext ?? (window as unknown as { webkitAudioContext?: typeof AudioContext }).webkitAudioContext
      if (!AC) return
      ctx = new AC()
    }
    const audio = ctx
    if (audio.state === 'suspended') void audio.resume()
    const offsets = strokes === 2 ? [0, 0.16] : [0]
    offsets.forEach((off, k) => {
      const t = audio.currentTime + 0.01 + off
      const vol = s.vol * (k ? 0.42 : 1) * 0.8
      const n = Math.floor(audio.sampleRate * 0.08)
      const buf = audio.createBuffer(1, n, audio.sampleRate)
      const d = buf.getChannelData(0)
      for (let i = 0; i < n; i++) d[i] = (Math.random() * 2 - 1) * Math.pow(1 - i / n, 4)
      const src = audio.createBufferSource()
      src.buffer = buf
      const bp = audio.createBiquadFilter()
      bp.type = 'bandpass'
      bp.frequency.value = s.pitch * (k ? 1.5 : 1)
      bp.Q.value = 0.8 + s.bright * 3
      const g = audio.createGain()
      g.gain.setValueAtTime(vol, t)
      g.gain.exponentialRampToValueAtTime(0.0008, t + s.decay / 1000)
      src.connect(bp)
      bp.connect(g)
      g.connect(audio.destination)
      src.start(t)
      const o = audio.createOscillator()
      o.frequency.setValueAtTime(s.pitch * 0.32, t)
      o.frequency.exponentialRampToValueAtTime(Math.max(40, s.pitch * 0.18), t + 0.06)
      const og = audio.createGain()
      og.gain.setValueAtTime(vol * s.thump * 0.9, t)
      og.gain.exponentialRampToValueAtTime(0.0008, t + 0.08)
      o.connect(og)
      og.connect(audio.destination)
      o.start(t)
      o.stop(t + 0.09)
    })
  } catch {
    // No audio here: the page still works.
  }
}
