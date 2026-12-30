title: Slop Graves
for: server

`/slop reload` reads it again.

- `enabled`: Whether deaths make graves. Off, your things drop as usual. Graves that stand already stay.
- `minutes`: How long a new grave stands. Only the time its owner plays counts.
- `open_to_all`: Whether everybody can open every grave, or only its owner.
- `save_mark`: How good the gear in a grave has to be for it to be saved instead of dropping its contents. 1 is a full set of crafted diamond, lower saves more graves.
- `merchant.minutes`: How long the one who sells saved graves back waits for a player, in the time they play. With 0 nobody comes by themselves.
- `merchant.calm_seconds`: How long nobody near may have fought before anybody comes.
- `merchant.price`: How many emeralds a saved grave with crafted diamond gear costs. With 0 all are given back for nothing.
- `merchant.price_growth`: How much more better gear costs. With 2, gear that is twice as good costs four times as much. With 0 every grave costs the same.
- `merchant.highest_price`: The most emeralds a grave can cost.
