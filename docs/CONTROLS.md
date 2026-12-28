# Rider controls

## Default key mappings

All eight mappings can be changed in Options → Controls → GURSKY_BIKE.

| Action | Default |
|---|---|
| Throttle | W |
| Reverse | S |
| Steer left | A |
| Steer right | D |
| Brake | Left Shift |
| Bunny hop | Space |
| Manual | C (hold) |
| Wheelie | V (hold) |

The client samples these mappings while riding a BMX or Dirt Jump bike and sends a control snapshot to the server every two client ticks. On dismount, it sends one neutral snapshot. Space sends a separate one-shot bunny-hop request; the server accepts it only from the bike's sole rider while grounded and applies a six-tick cooldown. BMX and Dirt Jump use different initial hop impulses. Hold C for a manual or V for a wheelie while moving on the ground; the server smooths the bike pitch and ignores both poses at very low speed or in the air.

## Server authority

The server accepts a control packet only when the sending player is the sole passenger of the bike they are currently riding. The packet contains no entity ID, position, or velocity. The server clamps finite throttle and steering axes to [-1, 1], rejects non-finite values, and resets stale input after 10 server ticks without a fresh packet. Steering changes the bike entity's yaw on the server, with reduced steering authority in the air; the entity's normal tracked movement replicates its position and rotation to nearby clients.

This is the first playable input path, not the finished vehicle controller. Input rate limiting, sequence numbers, client prediction, movement snapshots, and reconciliation remain future work.
