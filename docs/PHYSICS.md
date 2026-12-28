# Bike physics

## Current prototype

The first physics slice is intentionally small and server-safe.

- BMX and Dirt Jump handling profiles are separate immutable values.
- Environmental forces are calculated in shared code.
- The entity applies movement on the common side.
- Horizontal speed clamping is available as a shared helper for the upcoming
  rider-input stage.

## Current force order

1. The entity moves using its current velocity.
2. The physics helper applies gravity while airborne.
3. Downward velocity is cleared when grounded.
4. Horizontal drag is selected from the handling profile.
5. Vertical damping is applied.

## Not implemented yet

- Rider input and server-validated control packets.
- Acceleration, braking and steering integration.
- Bunny-hop impulses and trick-specific angular state.
- Surface-dependent traction and collision response.
- Landing quality, falls and bike damage.

Graphics settings must never alter these simulation values. When multiplayer
input arrives, the server will own the accepted simulation state and clients
will only predict movement for responsiveness.
