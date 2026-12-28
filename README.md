# GURSKY_BIKE

A standalone Fabric mod that brings BMX and dirt-jump riding to Minecraft.

## Project status

**Early development — foundation stage.**

GURSKY_BIKE is planned as a complete bicycle gameplay system: rideable BMX and dirt-jump bikes, trick mechanics, semi-realistic handling, customization, damage and repair, skatepark infrastructure, progression, and multiplayer support.

The project does not require CharonMod or any other content mod.

## Target platform

- Minecraft Java Edition 26.4.1
- Fabric Loader 0.20.1
- Fabric API 0.170.1+26.4.1
- Java 25
- Fabric Loom 1.20-SNAPSHOT
- Gradle 9.9.4

The toolchain above follows the current FabricMC example project for Minecraft 26.4.1. The earlier proposed Loom 1.19 / Gradle 9.8.0 pairing was not used because the matching upstream template specifies Loom 1.20-SNAPSHOT and Gradle 9.9.4.

## Build

Install JDK 25, Gradle 9.9.4, and FFmpeg with the libvorbis encoder, then run:

```sh
gradle build
```

The build generates the original chain, freehub, and tire-roll OGG effects into `build/` before packaging the mod. FFmpeg is only a build-time requirement; players do not need to install it.

The Gradle wrapper is not included in this initial scaffold yet.

## Documentation

- [Architecture](docs/ARCHITECTURE.md)
- [Bike physics](docs/PHYSICS.md)
- [Development roadmap](docs/ROADMAP.md)

## Development principles

- Server-authoritative validation for multiplayer gameplay.
- Client prediction with server reconciliation; never trust client physics blindly.
- Gameplay simulation must not depend on graphics quality.
- Optional integrations must never be hard dependencies.
- Keep gameplay systems modular and testable.
- Keep common code safe for dedicated servers; client rendering and input stay client-side.

Not an official Minecraft product. Not approved by or associated with Mojang or Microsoft.


The BMX and Dirt Jump spawn items use separate, variant-specific inventory icons.


### Latest handling/rendering correction

The client-side front fork and front wheel steering animation uses the same left/right convention as Minecraft entity yaw, so pressing A turns the visible fork left rather than right.


### Steering convention correction

The server-side yaw update and client-side fork animation use the same coordinate convention: with the bike facing +Z, A steers the front wheel toward +X; reverse travel reverses the yaw response. This prevents the chassis and fork from visually disagreeing about steering direction.


### Trick animation and asset checks

Manual and wheelie pitch now use the same nose-up sign in both the client presentation and server entity state. Gradle verification also decodes the dedicated BMX, Dirt Jump, and in-world bike textures so corrupt image files fail the build instead of silently shipping.


### Multiplayer bike presentation

For remote riders, the client estimates front-fork steering from the synchronized yaw change and travel direction, and reads the synchronized entity pitch for manual/wheelie presentation. This keeps other players' bike animations visible without trusting remote client key state.

## Handling and trick controls

The current handling profiles use Minecraft's 20-tick-per-second movement scale:
- BMX forward limit: 0.2778 blocks/tick (about 20 km/h).
- Dirt Jump forward limit: 0.3472 blocks/tick (about 25 km/h).
- Reverse is limited to 20% of the forward limit (about 4 km/h BMX / 5 km/h Dirt Jump).
- Ground steering rate is reduced to make direction changes less abrupt.

Default trick controls:
- C: hold Manual while moving on the ground.
- V: hold Wheelie while moving on the ground.
- B: Bunny hop.
- R: 180-degree spin; T: 360-degree spin. Spins can now initiate a small automatic hop when pressed on the ground, and can also be started in the air. A little forward speed is still required.
