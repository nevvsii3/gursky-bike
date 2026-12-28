# Rider input and authority

## Current server protocol

The common networking layer registers `gursky_bike:bike_control` as a serverbound play payload. Each payload carries:
- `throttle`: finite float, normalized to [-1, 1];
- `steering`: finite float, normalized to [-1, 1];
- `braking`: boolean.

The server accepts controls only when the sending player is the sole passenger of the exact bike they are currently riding. The payload contains no entity ID, so a client cannot nominate another player's bike. Non-finite axes are rejected and neutralize the current input. The bike returns to neutral input after 10 server ticks without a fresh control packet.

The shared simulation clamps finite axes to [-1, 1] and applies the bike's server-side handling profile.

## Remaining work

Keyboard bindings and the periodic client packet sender are not connected yet. This is the server-side receiving and validation foundation, not a complete playable keyboard control system. Input sequence numbers, explicit rate limiting, movement snapshots, reconciliation, and client prediction remain future work.

Input must also be reset on dismount, disconnect, death, or timeout. The server must never accept client-supplied position or velocity as authoritative state.
