# GURSKY_BIKE

A standalone Fabric mod that brings BMX and dirt-jump riding to Minecraft.

## Project status

**Early development — foundation stage.**

GURSKY_BIKE is planned as a complete bicycle gameplay system: rideable BMX and dirt-jump bikes, trick mechanics, semi-realistic handling, customization, damage and repair, skatepark infrastructure, progression, and multiplayer support.

The project does not require CharonMod or any other content mod.

## Target platform

- Minecraft Java Edition 26.4.1
- Fabric Loader 0.20.1+
- Fabric API 0.170.1+26.4.1
- Java 25
- Fabric Loom 1.19
- Gradle 9.8.0

## Build

Install JDK 25 and Gradle 9.8.0, then run:

```sh
gradle build
```

The Gradle wrapper will be added with the build-tooling setup.

## Documentation

- [Architecture](docs/ARCHITECTURE.md)
- [Development roadmap](docs/ROADMAP.md)

## Development principles

- Server-authoritative validation for multiplayer gameplay.
- Client prediction with server reconciliation; never trust client physics blindly.
- Gameplay simulation must not depend on graphics quality.
- Optional integrations must never be hard dependencies.
- Keep gameplay systems modular and testable.

Not an official Minecraft product. Not approved by or associated with Mojang or Microsoft.
