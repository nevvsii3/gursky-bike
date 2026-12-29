# Roadmap

Progress is tracked against the complete project scope, not the number of commits.

## Stage 0 — project foundation

- [x] Initialize Fabric project for Minecraft 26.4.1.
- [x] Add common and client entrypoints.
- [x] Establish source-set boundaries and project principles.
- [x] Register server-safe BMX and Dirt Jump entity types.
- [x] Add separate BMX and Dirt Jump handling profiles.
- [x] Add normalized rider input model with finite-value validation and axis clamping.
- [x] Implement acceleration, braking, steering, speed clamping, and ground/air drag helpers.
- [x] Connect the shared simulation to the bike entity.
- [x] Pass a CI build for the rider-physics prototype (commit 0888b99).
- [x] Pass a CI build for the latest client controls and networking changes.
- [ ] Verify a local in-game development session.

## Stage 1 — playable bike prototype

- [x] Register spawn items for BMX and Dirt Jump.
- [x] Implement server-side item-driven spawning with collision checks and survival consumption.
- [x] Implement single-rider mounting and dismounting.
- [x] Register serverbound control payloads and validate sole-rider ownership.
- [x] Reset stale rider input after 10 server ticks without a fresh control packet.
- [x] Add configurable client key mappings and periodic control packet sending.
- [x] Add basic collision response and keep bike physics server-authoritative.
- [ ] Verify movement synchronization and collision behavior in a local multiplayer session.
- [x] Add the first procedural in-world BMX and Dirt Jump render models with wheel, steering, crank, lean, and trick-pitch animation.
- [ ] Add full rider body presentation/IK and verify the models in an actual game session.

## Stage 2 — riding and tricks

- [x] Server-validated bunny hop request with rider ownership, grounded-state check, and cooldown.
- [x] Server-driven manual and wheelie balance poses with speed/ground gating and smoothed pitch.
- [x] Server-authoritative airborne 180/360 rotations with rider validation and cooldown.
- [x] Basic server-side spin and bunny-hop landing scores with impact-based landing quality.
- [x] Basic server-side Manual/Wheelie hold scoring gated by remaining balance.
- [x] Basic server-side balance reserve for sustained manuals and wheelies, with steering recovery.
- [x] Unified server-side trick combo across bunny hops, Manual, Wheelie, and 180/360 spins, with a timed window and capped multiplier.
- [x] Initial rider HUD for server-synchronized score, spin combo, and balance reserve.
- [x] Include bunny hops, Manual, Wheelie, and 180/360 spins in one server-authoritative combo scoring chain.
- [x] Show overall bike and average component condition in the rider HUD.
- [x] Add a live horizontal-speed readout and 0–60 km/h HUD meter alongside score, combo, balance, and condition.
- [ ] Expand HUD customization and presentation.
- [x] Add persistent four-corner HUD placement, a rider keybind to cycle positions, and keep bottom anchors clear of the vanilla hotbar.
- [ ] Advanced trick state machine, landing quality, and score tuning.
- [x] Initial server-authoritative fall loop: hard landings and fast horizontal collisions eject the rider, apply a fall impulse, reset the active trick combo, and temporarily block remounting.

## Stage 3 — customization and workshop

- [x] Define replaceable component types (frame, fork, wheels, brakes, drivetrain) and deterministic per-part wear/repair/handling calculations.
- [x] Persist component condition on each bike and apply crash wear to individual parts.
- [x] Apply component wear to drivetrain speed/acceleration, wheel steering, brake power, and fork/frame air control.
- [x] Add stock, sport, and pro component grades with deterministic speed, acceleration, braking, steering, air-control, and durability modifiers; persist installed grades per bike.
- [x] Add player-facing Sport and Pro upgrade items for all five components; install upgrades by interacting with a bike and consume the item outside creative mode.
- [ ] Modular bike parts and visual configurations.
- [x] Initial impact-based bike condition and crash damage; broken bikes cannot be mounted.
- [x] Persist bike condition through entity save data; rider input and in-progress tricks remain transient.
- [x] Add a repair kit item that restores 40 condition points (capped at 100) and is consumed outside creative mode.
- [x] Add dedicated repair kits for frame, fork, wheels, brakes, and drivetrain; each restores 40 condition points and is consumed outside creative mode.
- [x] Add five component replacement items that restore a worn frame, fork, wheel set, brake set, or drivetrain to pristine condition.
- [x] Add deterministic pristine, worn, damaged, and critical condition bands for the bike and each replaceable component; expose stage getters for future rendering.
- [x] Add renderer-ready per-component visual damage channels for deformation, wheel wobble, surface wear, and grime.
- [x] Define immutable, renderer-independent BMX and Dirt Jump geometry layouts for frame tubes, fork, cockpit, drivetrain, seat, and wheel dimensions.
- [x] Generate renderer-independent triangle meshes for frame tubes, rounded tires, hubs, and wheel spokes from the bike geometry layouts.
- [x] Register BMX and Dirt Jump entity renderers in Minecraft 26.4's built-in client renderer registry.
- [x] Submit procedural chassis, fork/cockpit, drivetrain, tire, hub, and spoke meshes through the 26.4 custom-geometry render pipeline.
- [x] Connect wheel, crank, steering, lean, and Manual/Wheelie pitch animation channels to the entity renderer.
- [x] Verify renderer compilation in GitHub Actions (Build #338).
- [ ] Verify in-game orientation and lighting.
- [x] Interpolate rider wheel, crank, steering, lean, and pitch presentation between client ticks using render partial ticks.
- [x] Feed component damage profiles into the bike renderer for frame/fork wear tint, fork deformation offset, and wheel wobble.
- [x] Add separately shaded alloy rim rings and procedural chain runs to the wheel/drivetrain meshes.
- [x] Add procedural chainring webbing and separate brake rotor meshes to the wheel assemblies.
- [x] Add rear driver sprocket details and separate brake caliper geometry to the wheel assemblies.
- [x] Render black composite platform pedals as a separate crank-driven mesh and verify both pedal bodies remain centered on their crank-arm ends.
- [ ] Expand damage rendering with per-part scratches, dents, and more convincing geometry deformation.
- [ ] Garage storage, ownership locks, and configurable limits.

## Stage 4 — multiplayer and activities

- [ ] Server validation and reconciliation hardening.
- [ ] Riding spots, competitions, and crew features.
- [ ] Server configuration and administration tools.

## Stage 5 — content and extensibility

- [ ] Rider IK, advanced animation, camera, and full HUD customization.
- [x] Generate original chain, freehub, and tire-roll OGG cues during the build and trigger them from riding state.
- [ ] Add surface-specific effects and tire marks.
- [ ] Public API, optional adapters, and full documentation.
