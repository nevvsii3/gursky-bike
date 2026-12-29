# Rider controls

## Default key mappings

All eleven mappings can be changed in Options → Controls → GURSKY_BIKE.

| Action | Default |
|---|---|
| Throttle | W |
| Reverse | S |
| Steer left | A |
| Steer right | D |
| Brake | Left Control |
| Bunny hop | Space |
| Manual | C (hold) |
| Wheelie | V (hold) |
| 180 spin | R (press in air) |
| 360 spin | T (press in air) |
| Cycle HUD corner | F7 (while riding) |

The client samples these mappings while riding a BMX or Dirt Jump bike and sends a control snapshot to the server every client tick. On dismount, it sends one neutral snapshot. Space sends a one-shot bunny-hop request (and is also recognized through Minecraft's normal Jump key mapping); the server accepts it only from the bike's sole rider on the ground or within a three-tick coyote window, and applies a six-tick cooldown. BMX and Dirt Jump use different initial hop impulses. Hold C for a manual or V for a wheelie while moving on the ground; Manual takes priority if both are held. Press R for a 180 or T for a 360 while airborne and moving; hold A to rotate left, otherwise the spin defaults right. The server validates rider ownership, speed, airborne state, supported angle/direction, and a 12-tick cooldown, then applies the rotation over eight ticks. A completed 180 awards up to 100 points and a 360 up to 250; harder vertical impacts reduce the award, and a rough landing can score zero. The server sends the rider a compact status snapshot every five ticks. The HUD displays total score, the latest trick award, the active trick combo multiplier, and the balance reserve; its labels are localized in English and Russian. Holding Manual or Wheelie consumes a balance reserve; steering input helps recover it, and releasing the trick lets it refill. If the reserve drops too low, the bike returns toward a neutral pitch. The reserve is server-authoritative and its current percentage is shown in the rider HUD. Scored tricks build one combo chain when the next trick is performed within 100 game ticks: each continuation adds 0.25x, up to 3x. A clean 180 awards up to 100 points, a 360 up to 250, and a bunny hop up to 40 depending on landing impact. Holding Manual or Wheelie for at least 10 ticks awards 10 points per full 10-tick segment, capped at 60, when the rider exits the trick with balance remaining. A failed/rough trick landing or an expired window resets the chain. The HUD shows the latest trick award and the shared combo multiplier. Press F7 while riding to cycle the HUD through the four screen corners; the selected position is saved in `config/gursky_bike_hud.properties`.

## Server authority

The server accepts a control packet only when the sending player is the sole passenger of the bike they are currently riding. The packet contains no entity ID, position, or velocity. The server clamps finite throttle and steering axes to [-1, 1], rejects non-finite values, and resets stale input after 10 server ticks without a fresh packet. Steering changes the bike entity's yaw on the server, with reduced steering authority in the air; the entity's normal tracked movement replicates its position and rotation to nearby clients.

This is the first playable input path, not the finished vehicle controller. Input rate limiting, sequence numbers, client prediction, movement snapshots, and reconciliation remain future work.
