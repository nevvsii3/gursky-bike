# Architecture

## Source-set boundaries

- `src/main`: shared gameplay, data, registrations and server-safe logic.
- `src/client`: rendering, rider presentation, input, camera and HUD.
- `src/main/resources`: mod metadata, translations, data and shared assets.

Client-only Minecraft classes must never be referenced from common entrypoints.

## Planned modules

1. **bike** — bike types, parts, ownership and lifecycle.
2. **physics** — authoritative movement state, handling, collisions and balance.
3. **tricks** — trick state machine, scoring, combos and landing evaluation.
4. **network** — server validation, snapshots, reconciliation and permissions.
5. **garage** — storage, locks, ownership and saved bike configurations.
6. **workshop** — components, durability, repair and upgrades.
7. **competition** — sessions, event rules, leaderboards and rewards.
8. **crew** — teams, invitations and shared progression.
9. **client** — models, animation, IK, camera, HUD, effects and audio.
10. **api** — stable extension points and optional integration adapters.

## Multiplayer authority

The server owns persistent bike state and validates movement and trick results.
Clients may predict presentation and movement for responsiveness, but submitted
state is untrusted. Reconciliation must correct invalid or divergent state.

## Persistence

Dedicated servers are intended to use an external database. PostgreSQL is the
preferred initial backend candidate. Database failure must be explicit; the
mod must not silently switch to a different store and risk divergent data.
