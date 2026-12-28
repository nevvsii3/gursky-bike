# Rider input and authority

## Current prototype contract

The simulation accepts a normalized `BikeControlInput` value:

- `throttle`: forward/backward input in the range [-1, 1].
- `steering`: left/right input in the range [-1, 1].
- `braking`: brake state.

Non-finite floating-point values are rejected and finite values are clamped to the supported range. The neutral input is used whenever a bike has no rider.

`BikeEntity.updateControlInput` is an internal server-side seam for the future input receiver. It is not a public client-trust boundary: a network handler must verify that the sender is currently riding the target bike and owns/control-authorizes it before forwarding input.

## Planned packet validation

The networking implementation must:

1. Resolve the bike on the server; never accept client-supplied position or velocity as authoritative state.
2. Verify the sender is the bike's controlling passenger.
3. Reject stale, duplicated, out-of-order, or implausibly frequent input sequence numbers.
4. Clamp all axes and reject NaN/infinity before simulation.
5. Apply server-side speed, acceleration, braking, and steering limits from the handling profile.
6. Reset input on dismount, disconnect, death, or timeout.
7. Replicate authoritative snapshots and reconcile client prediction against them.

## Current limitations

Keyboard bindings, packets, mounting, dismounting, and client prediction are not implemented yet. This document describes the contract the next implementation stage must preserve.
