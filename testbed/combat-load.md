# Server combat load · #822

Run the [stress server](../docs/performance.md#the-stress-test) from the project root.
An empty marker selects the combat test after the arena loads. Remove it for the usual phases.

```sh
mkdir -p testbed/run/stress
touch testbed/run/stress/combat-load
./gradlew :testbed:stressServer
rm testbed/run/stress/combat-load
```

Allow about 46 minutes. Read `testbed/run/stress/results/stress-last.tsv`.
Check the date in the table and the completion message in the log before using the results.

## What counts

The normal mixed fight checks the equipped weapon. Graph taps send numbered PRESS and RELEASE
through the play connection. Other weapons keep the legacy attack and hit reports. Both use
the same command counter as roll and guard. The commands row records the terminal result by
command, including the reason the server supplies. Only a new action on the owner's run packet
counts as a graph start. Repeated updates, joins, other actors and queued acknowledgments do
not count. Legacy starts use accepted swing replies. The old swings check counts attempts.

The combat test isolates stock iron sword lights. One player faces Aveline. In the crowd,
four pairs face four Avelines with six husks each. AI is disabled, knockback resistance is set
to one, and health and sword durability are restored. Clients send movement to hold 2.3 blocks
of spacing. Each taps every 12 ticks, together or at offsets 0, 1, 3, 4, 6, 7, 9 and 10.
The server decides timing and contact. Each window had these counts in both recorder modes.

| Case | Taps | Sword starts | PRESS REFUSED | RELEASE REFUSED | Damaged target ticks |
|---|---:|---:|---:|---:|---:|
| Duel | 100 | 75 | 25 | 25 | 75 |
| Synchronized | 800 | 600 | 200 | 200 | 725 |
| Staggered | 800 | 600 | 200 | 200 | 1025 |

Every other press and release received ACCEPTED. No other command route appeared in these
windows. N1 gave no finer reason for REFUSED. The last column counts entities below full
health when checked each tick. Several hits on one entity can share a tick.

## Baseline on 2026-12-30

Base `2db258f21` with row Q. Shared Linux machine, AMD Ryzen 7 6800H, 16 logical CPUs,
Java 25.0.5.1, 2 GiB heap. End-of-window system load ranged from 0.6 to 12.4.
One dedicated JVM, seed 216, view and simulation distances 10, normal testbed jars and
stress pack, no extra mods or trials. Five pairs per case after initial variation exceeded
10%. Each window warmed for 600 ticks and measured 1200 at 20 TPS. Pair order alternated,
starting with off then on. The core timer ran for both. On used T3 CombatTrace with capacity
65536 from warm-up through measurement. Trace export is excluded.

[All 30 windows](combat-load.tsv) give the full spread. Times below are milliseconds per
server tick including harness work. Each cell gives the median of five run statistics with
the minimum and maximum in parentheses. Memory is the harness's all-thread allocation in
KB per tick. Combat is the harness's instrumented Combat time.

| Case | T3 | Mean | Median | p95 | p99 | Worst | CPU mean | KB/tick | Combat mean |
|---|---|---|---|---|---|---|---|---|---|
| duel | off | 2.850 (2.558–3.279) | 2.648 (2.415–2.874) | 3.961 (3.540–6.589) | 5.242 (4.871–9.784) | 12.459 (7.169–21.540) | 2.813 (2.555–3.056) | 399.176 (383.817–485.433) | 0.054 (0.040–0.108) |
| duel | on | 2.854 (2.628–3.144) | 2.711 (2.386–2.980) | 4.421 (3.846–4.503) | 6.443 (5.180–7.092) | 16.465 (13.940–29.889) | 2.844 (2.556–3.080) | 401.932 (382.134–424.014) | 0.051 (0.043–0.090) |
| sync | off | 4.239 (2.533–7.043) | 3.814 (2.452–6.113) | 8.477 (4.185–12.964) | 12.599 (5.104–19.461) | 21.384 (6.900–38.643) | 4.043 (2.529–6.416) | 1355.911 (1338.997–1412.310) | 0.076 (0.050–0.269) |
| sync | on | 3.904 (2.409–6.244) | 3.681 (2.404–5.050) | 6.365 (3.801–13.700) | 8.173 (4.447–19.017) | 29.606 (5.584–67.351) | 3.855 (2.410–5.389) | 1354.022 (1339.887–1426.206) | 0.087 (0.046–0.156) |
| stagger | off | 4.008 (2.560–6.036) | 3.958 (2.439–5.514) | 5.871 (3.714–9.971) | 7.295 (4.212–14.714) | 11.567 (5.420–25.791) | 4.005 (2.559–5.654) | 1322.460 (1317.675–1336.735) | 0.100 (0.060–0.163) |
| stagger | on | 3.601 (2.923–6.425) | 3.474 (2.696–6.036) | 5.706 (4.026–10.372) | 7.292 (4.598–17.724) | 31.432 (17.111–50.249) | 3.557 (2.893–6.051) | 1327.099 (1318.861–1339.009) | 0.087 (0.069–0.166) |

For overhead, subtract off from on within each pair. Each column summarizes those five
differences separately. Percentages use the off run in each pair.

| Case | Mean tick change (ms) | Mean tick change (%) | Allocation change (KB/tick) |
|---|---|---|---|
| Duel | +0.030 (−0.206 to +0.294) | +1.2 (−6.7 to +11.2) | −8.2 (−61.4 to +22.0) |
| Synchronized | −0.124 (−1.402 to +0.930) | −4.9 (−19.9 to +17.5) | +5.3 (−6.3 to +53.2) |
| Staggered | +0.363 (−0.866 to +1.976) | +6.4 (−21.6 to +45.0) | +2.3 (−3.6 to +9.4) |

The paired changes span zero in every case. Both crowds had ticks above 50 ms with recording
on. Repeat on comparable hardware and match starts before judging a change. No client frames,
real transport, opponent AI or trace completeness were measured. A preliminary sweep used
1199 timed ticks per window and is excluded.
