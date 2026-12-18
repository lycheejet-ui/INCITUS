# Exercise demonstration videos

17 silent H.264 MP4 clips live in this directory using `exercise_<audioPrefix>.mp4`.
`Workout.DEFAULT_EXERCISES` is the source of truth for all 17 prefixes; `Exercise.videoAssetPath`
derives the file name from `audioPrefix` so no second mapping table is maintained.

Each clip is 720x720, 24 fps, 5-6 seconds, has no audio track, and loops seamlessly from the
same start/end pose. `ExerciseVideo` plays it with Media3 ExoPlayer (`REPEAT_MODE_ONE`, volume 0,
FIT) and keeps the corresponding `name_<audioPrefix>.webp` visible until the first frame renders.
Missing or undecodable files fall back to that same WebP without interrupting the workout.
