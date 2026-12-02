import type { Build } from '../api/builds.ts'

/** The build after the heart is toggled: liked flips and the count follows (US-21). */
export function toggledLike(build: Build): Build {
  const liked = !build.liked
  const count = Math.max(0, (build.likeCount ?? 0) + (liked ? 1 : -1))
  return { ...build, liked, likeCount: count }
}
