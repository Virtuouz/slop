# Delayed sword cuts and roll protection

[Before](duel-917-before.tsv) · [After](duel-917-after.tsv) · [First report](duel.md) · [Harness](README.md#two-clients-on-delayed-links)

Two clients and a dedicated server ran all of [duel.shots](duel.shots) per
take. The baseline used 22bd1f676 with extra logging. The helper chose
different machines. The input schedule and link seeds match, but frame
stalls, actual press times and TCP read boundaries vary. These are single
observations per condition. The 5 fps films show only the first two seconds.
The table compares tick samples through 3,500 ms with ±10 ms jitter.

## What went wrong

* Row 17 reproduced the middle to wrath switch. The first confirmation came
  six client ticks after the local start. Prediction reset its start when the
  delay exceeded its estimate by three ticks. The second scheduled tap got
  no press receipt. The third reached the server 23 ticks after the opener.
  Red still linked to middle locally. The server started wrath again.
* In this baseline the late third tap from the original row 5 occurred in
  row 13 (1,851 ms). Red's graph clock still allowed high. The server's
  middle began at 2,640 and its next cut at 2,664, outside the link. Rows
  5 and 21 ran without the original switches. The original row 21 includes
  an entire extra local action. A delayed TCP read does not deliver the
  key twice. The server ignores old numbers. No Red receipt in this baseline
  showed a refusal. There is no evidence here of a duplicate press or a
  sprint, direction or landing branch causing these switches.
* Rows 4 and 15 repeated the same opener after a stall outlasted it.
  A late snapshot could start a finished step again. In row 23 the first
  correction aimed 0.5717 blocks back toward the start. Row 1 had a
  separate spacing error. Two ticks into middle Red stopped around Z 1.20
  while the server reached 1.4397. A client sees the opponent ease away
  after knockback. Spacing now uses the latest reported horizontal position
  while collision still uses the visible box.
* In an intermediate 24-row take the total fell to 2.3981 blocks, but row
  17 alone cost 0.9508. Red kept moving between Z 2.4918 and 2.5717.
  Once a step ends the server accepts nearby positions. Red now checks
  for the position and net displacement of an earlier correction.
  Two further takes exposed larger reversals in row 21 (1.6874 and
  1.6199 blocks summed). A matching link now compares the actual
  distance travelled, including any stop, instead of applying its full
  drawn step. The client also filters larger echoes after the server
  releases the step. Explicit server position corrections still apply.
* Row 23 originally inferred protection from two local poses. Here the
  baseline samples were 316–613 ms on Blue, 795–1,045 on the server
  and 1,202–1,235 inferred on Red. Red started the same pose twice.
  Now only the snapshot starts the observer pose. It carries the paid
  interval as inclusive server ticks. On the server the first eligible
  intercepted hit earns the dodge. The roller measures the cue's age
  from the accepted reply, independent of the camera.

## Decided for the owner

Use the existing raised weapon wind-up while predicting travel and key
windows. A command receipt cannot establish a cut. Only the server's active
visit starts one, even for the opener. This can cost a round trip plus
stalls. Both clients can catch up to a newer phase without playing an
older phase again. No new drawings or changes to server attack windows.

## Before → after

Wrong cuts compare Red's observed action and node with the server.
Repeats count additional starts of an otherwise matching cut. Phantom
contacts count extra confirmations on either client. Extra sweeps are
unmatched Red geometry estimates from the harness alone. Ultra uses target
proposals and has no graph contacts. Mend sums Red's correction lengths.
For rolls, span disagreements count clients with different server ticks.
The baseline had no such client field (`?`). A dash means no roll.

| Row | Case | RTT | Loss % | Wrong cuts | Phantom contacts | Extra sweeps | Mend (blocks) | Span disagreements | Repeats |
|---|---|---|---|---|---|---|---|---|---|
| 1 | sword | 50 | 0 | 0 → 0 | 0 → 0 | 1 → 0 | 0.4855 → 0 | - → - | 0 → 0 |
| 2 | ultra | 50 | 0 | 0 → 0 | 0 → 0 | 0 → 0 | 0 → 0 | - → - | 0 → 0 |
| 3 | roll | 50 | 0 | 0 → 0 | 0 → 0 | 0 → 0 | 0 → 0 | ? → 0 | 0 → 0 |
| 4 | guard | 50 | 0 | 0 → 0 | 0 → 0 | 0 → 0 | 0.4068 → 0 | - → - | 1 → 0 |
| 5 | sword | 50 | 5 | 0 → 0 | 0 → 0 | 0 → 0 | 0.5079 → 0.0155 | - → - | 0 → 0 |
| 6 | ultra | 50 | 5 | 0 → 0 | 0 → 0 | 0 → 0 | 0 → 0 | - → - | 0 → 0 |
| 7 | roll | 50 | 5 | 0 → 0 | 0 → 0 | 0 → 0 | 0 → 0 | ? → 0 | 0 → 0 |
| 8 | guard | 50 | 5 | 0 → 0 | 0 → 0 | 0 → 0 | 0 → 0 | - → - | 0 → 0 |
| 9 | sword | 150 | 0 | 0 → 0 | 0 → 0 | 0 → 1 | 0.4354 → 0.0077 | - → - | 0 → 0 |
| 10 | ultra | 150 | 0 | 0 → 0 | 0 → 0 | 0 → 0 | 0 → 0 | - → - | 0 → 0 |
| 11 | roll | 150 | 0 | 0 → 0 | 0 → 0 | 0 → 1 | 0 → 0 | ? → 0 | 0 → 0 |
| 12 | guard | 150 | 0 | 0 → 0 | 0 → 0 | 0 → 0 | 0 → 0 | - → - | 0 → 0 |
| 13 | sword | 150 | 5 | 1 → 0 | 0 → 0 | 1 → 0 | 0.5095 → 0.1715 | - → - | 0 → 0 |
| 14 | ultra | 150 | 5 | 0 → 0 | 0 → 0 | 0 → 0 | 0 → 0 | - → - | 0 → 0 |
| 15 | roll | 150 | 5 | 0 → 0 | 0 → 0 | 1 → 1 | 0.1357 → 0 | ? → 0 | 1 → 0 |
| 16 | guard | 150 | 5 | 0 → 0 | 0 → 0 | 0 → 0 | 0 → 0 | - → - | 0 → 0 |
| 17 | sword | 300 | 0 | 1 → 0 | 0 → 0 | 0 → 0 | 0.6318 → 0.5517 | - → - | 0 → 0 |
| 18 | ultra | 300 | 0 | 0 → 0 | 0 → 0 | 0 → 0 | 0 → 0 | - → - | 0 → 0 |
| 19 | roll | 300 | 0 | 0 → 0 | 0 → 0 | 0 → 1 | 0.1907 → 0 | ? → 0 | 0 → 0 |
| 20 | guard | 300 | 0 | 0 → 0 | 0 → 0 | 0 → 0 | 0.3171 → 0 | - → - | 0 → 0 |
| 21 | sword | 300 | 5 | 0 → 0 | 0 → 0 | 0 → 0 | 0.5567 → 0.228 | - → - | 0 → 0 |
| 22 | ultra | 300 | 5 | 0 → 0 | 0 → 0 | 0 → 0 | 0 → 0 | - → - | 0 → 0 |
| 23 | roll | 300 | 5 | 0 → 0 | 0 → 0 | 0 → 0 | 0.7358 → 0 | ? → 0 | 0 → 0 |
| 24 | guard | 300 | 5 | 0 → 0 | 0 → 0 | 0 → 0 | 0.3172 → 0 | - → - | 0 → 0 |

## Final take

Red's corrections summed to 0.9744 blocks across the rows, down from
5.2301 in the baseline. At 50 ms the sum fell from 1.4002 to 0.0155.
The largest remaining row was 17 at 0.5517. The largest single correction
was 0.1392. Blue had no measured corrections and neither client snapped.
Frame timing and loss vary too much to treat those reductions as guarantees.

Both views matched the server's sequence in every graph row. Both received
all 21 contacts in each take. Red had four unmatched sweep estimates after,
up from three before. None produced a client hit. All six ultra openers
proposed Blue. In row 21 the middle started at server tick 3045. Press 55
arrived at 3050 and got `outside_window`. Release 56 got `no_press`.
Both views stayed with wrath and middle. Red saw middle at 1,492 ms,
346 ms after the server started it.

All six intervals matched. Row 23 gives the clearest trade-off. Blue began
moving at 279 ms. The server hit at 449 ms before the paid roll. All three
recorded ticks 3261–3267 as protected. Red saw the pose at 1,075 ms.
Only rows 3 and 7 intercepted a hit and both grants reached Blue.
The other three rolls missed. Pose samples and the wall time of a grant
remain poor indicators of which tick a server hit was judged on.
