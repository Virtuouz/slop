# Two-client combat run on 7008b6eca

[Table](duel.tsv) · [How to run it](README.md#two-clients-on-delayed-links)

One run of [duel.shots](duel.shots) on 30 December 2026. Each line below
can replace the contents of that file for a shorter attempt. To repeat the
order of inputs, equipment changes and link settings, run the full file.
The two clients and dedicated server shared a machine. The loss model
delayed 121 of 2,399 reads in the 5% rows. Frame stalls also affected
input timing, even at 0% loss. These are observations from one take per
condition, too few to attribute differences to loss alone.

## Prediction defects to investigate

* `duel 300 10 5 sword` (row 21). Red showed high at 1,344 ms, then went
  back to middle at 1,991 ms. Blue and the server only started wrath and
  middle. Red's sweep estimated three contacts, Blue's one. Only wrath
  connected. Red corrected 0.5533 blocks in total.
* `duel 50 10 5 sword` (row 5). Red showed high for action 8, then
  changed to wrath. Blue and the server had wrath. Red estimated a middle
  contact at 852 ms and high at 2,062 ms that neither other side recorded.
  The third input itself was late at 1,864 ms.
* `duel 300 10 0 sword` (row 17). Red showed middle at 1,345 ms,
  then wrath at 1,652 ms for the same action. The server had wrath.
* `duel 300 10 5 roll` (row 23). Blue began the roll at 311 ms. Blue's
  inferred protection samples ran from 312 to 610 ms, the server's actual
  samples from 494 to 748 ms and Red's inference from 625 to 993 ms.
  Red estimated a hit at 387 ms. Neither Blue's sweep nor the server
  found one. Red corrected 0.7041 blocks.

## Checks against the server

* Both clients received all 18 sword contacts with matching action, blow,
  victim and damage flag. Four were prevented. Each of the six ultra openers
  proposed Blue and dealt damage observed by both clients.
* Red's sweep estimated a contact in all six dagger rolls, Blue's in none.
  The server found three contacts during protection (rows 3, 11 and 19).
  Blue saw all three perfect dodge grants. The other three were misses.
  The inferred spans use visible poses because clients lack the server's
  protection timer. Red receives no dodge grant.
* `duel 150 10 0 guard` (row 12) gave the only perfect block, at
  404 ms on the server, 496 ms on Red and 519 ms on Blue.
* Red corrected root travel in ten rows, 3.7176 blocks summed over the run.
  The largest row total was 0.7087 blocks in `duel 50 10 0 sword` (row 1).
  These are sums of step lengths. The largest single step was 0.15 blocks.
  Blue had no measured mend. Neither client took a vanilla position snap
  in the measurement windows.
