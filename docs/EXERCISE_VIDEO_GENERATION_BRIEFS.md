# INCITUS exercise video generation briefs

Status: all 17 source clips are **not generated yet**. This environment has no real-video
generation tool, so no MP4 is fabricated or included. `Picture/` contains the 17 original
1376×768 WebP references; each matches the app's drawable by name and content.

## Common production direction

Generate each brief below as its own 4–6 second, photorealistic live-action clip. Keep the same
adult athletic woman, neutral dark fitted training clothes, neutral trainers, one plain 10 kg
grip plate for weighted moves, and a clean softly lit warm-white studio with a light-gray floor.
Use a locked tripod at a front three-quarter view, eye-level, wide enough to keep the athlete's
entire body, hands, feet, and the full plate in frame throughout. Preserve realistic proportions,
natural movement, safe joint alignment, and a steady moderate pace. No cuts, camera movement,
zoom, text, logos, watermark, music, or sound. Begin and end at the same neutral pose so the
clip loops smoothly. Encode silent H.264 MP4, 16:9, 540p (720p if needed for clear movement),
24–30 fps. Save to `app/src/main/assets/videos/` with the exact filename shown. Use the matching
`Picture/name_<prefix>.webp` only as a pose/reference guide; depict continuous real movement.

## Individual clips

| # | File | Source reference | Motion brief | Status |
|---:|---|---|---|---|
| 1 | `exercise_jumping_jacks.mp4` | `Picture/name_jumping_jacks.webp` | Start standing tall, feet together and arms at sides. Jump both feet outward while raising arms in a smooth arc to clap overhead, then return together. Show 2–3 even, low-impact cycles with soft forefoot landings and knees tracking naturally. | Not generated |
| 2 | `exercise_plate_halo.mp4` | `Picture/name_plate_halo.webp` | Stand hip-width, brace the trunk, hold one plate with both hands. Guide it close around the head in a controlled halo, elbows bending naturally; complete one direction and reverse direction without arching the back or striking the head. | Not generated |
| 3 | `exercise_plate_diagonal_chop.mp4` | `Picture/name_plate_diagonal_chop.webp` | Hold the plate with both hands near the right shoulder. Rotate the torso and guide it diagonally across the body toward the left hip, then return under control. Show one complete right-to-left chop and a smooth return; keep knees soft and spine long. | Not generated |
| 4 | `exercise_squat_chest_press.mp4` | `Picture/name_squat_chest_press.webp` | Hold the plate close at chest height. Sit hips back into a comfortable squat with heels grounded, stand by driving through the feet, and press the plate straight forward at chest height as the hips and knees extend. Return the plate before the next squat. | Not generated |
| 5 | `exercise_high_knees.mp4` | `Picture/name_high_knees.webp` | Run in place at a steady pace, alternately lifting each knee toward hip height while the opposite arm swings forward. Keep torso upright, feet landing quietly beneath the hips, and show several clear alternating steps without drifting out of frame. | Not generated |
| 6 | `exercise_front_plate_raise.mp4` | `Picture/name_front_plate_raise.webp` | Stand tall holding the plate with both hands in front of the thighs. Raise it forward with a slight elbow bend to shoulder height, pause briefly without shrugging, then lower slowly to the start. Show one controlled raise and return. | Not generated |
| 7 | `exercise_goblet_squat.mp4` | `Picture/name_goblet_squat.webp` | Hold the plate vertically against the chest with both hands. Sit hips back and down into a stable squat while keeping chest lifted, knees aligned over toes, and heels down; rise smoothly to standing with the plate still close to the chest. | Not generated |
| 8 | `exercise_plate_thruster.mp4` | `Picture/name_plate_thruster.webp` | Hold the plate at upper chest. Flow from a stable squat into a strong stand and continue directly into a controlled overhead press, finishing with arms extended but elbows not forced; lower the plate back to chest and repeat once. Keep the movement linked and spine neutral. | Not generated |
| 9 | `exercise_skater_hops.mp4` | `Picture/name_skater_hops.webp` | Make small lateral bounds from one foot to the other, sweeping the free leg behind without crossing awkwardly. Land softly on one foot with the knee tracking over toes and hinge slightly at the hips; alternate sides for several clear hops while remaining centered in frame. | Not generated |
| 10 | `exercise_standing_plate_press.mp4` | `Picture/name_standing_plate_press.webp` | Stand balanced with the plate held close to the sternum. Press it horizontally straight forward to arm's length at chest height, then draw it back under control. Keep ribs stacked over hips and shoulders relaxed; show two smooth presses. | Not generated |
| 11 | `exercise_plate_shoulder_carry.mp4` | `Picture/name_plate_shoulder_carry.webp` | Hold the plate securely at one shoulder with both hands, then guide it overhead and down to the opposite shoulder in a controlled alternating transfer. Keep the plate close to the body, trunk upright, and elbows moving naturally; complete one transfer each way. | Not generated |
| 12 | `exercise_plate_pickup.mp4` | `Picture/name_plate_pickup.webp` | Start with the plate flat on the floor between the feet. Hinge at the hips and bend the knees to grasp it with both hands, keep the back neutral, stand using the legs and hips, then continue to a controlled overhead lift. Lower it by reversing the hinge and return it safely to the floor. | Not generated |
| 13 | `exercise_star_jumps.mp4` | `Picture/name_star_jumps.webp` | From a shallow athletic stance, jump and open arms and legs diagonally into a clear X shape, then land softly back in the same shallow stance. Show 2–3 controlled X-jumps with enough headroom and footroom at the jump peak. | Not generated |
| 14 | `exercise_plate_triceps_ext.mp4` | `Picture/name_plate_triceps_ext.webp` | Hold the plate securely with both hands behind the head, elbows pointing mostly upward. Extend the elbows to raise the plate overhead without flaring the ribs, then bend the elbows to lower it behind the head. Keep upper arms steady and show two controlled repetitions. | Not generated |
| 15 | `exercise_single_leg_rdl.mp4` | `Picture/name_single_leg_rdl.webp` | Hold the plate securely with both hands. Balance on the left leg, soften that knee, and hinge forward as the right leg reaches back; lower the plate toward shin/ankle height while keeping hips level and spine long. Return upright, then repeat on the right leg; make the side change clear and balanced. | Not generated |
| 16 | `exercise_reverse_lunge_twist.mp4` | `Picture/name_reverse_lunge_twist.webp` | Hold the plate close at chest height. Step one foot back into a stable reverse lunge and rotate the rib cage gently toward the front-leg side, keeping the knee aligned; return to standing and alternate sides. Show one clear repetition per side without twisting the knee. | Not generated |
| 17 | `exercise_plate_squat_jack_press.mp4` | `Picture/name_plate_squat_jack_press.webp` | Hold the plate at chest height. Perform a controlled squat, rise into a small feet-out jack hop while pressing the plate overhead, then land softly with knees aligned and bring the feet together as the plate returns to chest. Show two linked cycles, with the plate always secure. | Not generated |

Before adding any generated clip, review the movement for anatomical accuracy and verify that
the whole athlete and plate stay in view. Measure final APK size and run the full workout on a
device after the clips are added.
