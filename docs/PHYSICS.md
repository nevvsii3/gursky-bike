# Bike physics foundation

## Simulation model

Each bike is simulated as one rigid body with a single world-space velocity. Wheel rotation, suspension, rider pose, and trick animation will be presentation layers; they must not create independent competing movement simulations.

## Implemented prototype

The current prototype contains:

- Separate BMX and Dirt Jump handling profiles.
- Normalized throttle and steering input with finite-value validation and axis clamping.
- Forward acceleration based on bike yaw.
- Ground/air steering authority, with reduced air control.
- Braking that reduces horizontal speed without changing vertical velocity.
- A configurable horizontal speed cap.
- Ground/air drag and a simple gravity term.
- Axis-specific collision response based on attempted versus actual displacement, preserving the unblocked velocity component during glancing wall contacts.
- A server-side entity input seam; the future packet handler must validate rider ownership before passing controls to it.

## Handling profiles

The BMX profile is tuned for quicker steering and lower top speed. The Dirt Jump profile is tuned for higher speed and more stable steering. These are initial gameplay constants, not final balance values.

## Required next steps

- Connect a validated serverbound input packet to `BikeEntity.updateControlInput`.
- Add input timeout and reset handling for dismount/disconnect.
- Add deterministic unit tests for acceleration, braking, steering, speed clamping, and air control.
- Add server snapshot replication and client reconciliation.
- Replace placeholder gravity/drag with measured, versioned tuning values.
- Validate collision and landing behavior in an actual game instance, including sliding along walls and corner impacts.

Physics must remain independent of graphics quality and shader settings.
