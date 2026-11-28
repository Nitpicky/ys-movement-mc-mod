# Swift Stride

A NeoForge mod for Minecraft 1.21.1 that gives the player fast, responsive action-RPG movement inspired by the feel of Ys VIII. It uses only Minecraft's own assets.

## Features

- **Run**: a fast, slidey ground run with momentum. Turns carve and drift instead of snapping, you slide a little when you let go, and speed from a dodge or a fall carries on and bleeds off slowly. Speed and Slowness effects still apply. Sneaking, swimming, ladders, flying and elytra keep vanilla movement.
- **Dodge roll**: a quick roll in the direction you are holding (or the way you face). In the air it becomes a level dash (once per jump), and jumping out of a roll keeps its speed. You are invincible to attacks, projectiles and explosions for the first few ticks. Other players see you roll too.
- **Perfect dodge (Flash Move)**: dodge right as an attack is about to land and time slows for nearby enemies. They are nearly frozen, can't hit you, projectiles crawl, and your hits do bonus damage. It triggers when a hit would have landed during the timing window, or when you dodge while a projectile is on course, a bow is drawn at you, a creeper is about to blow, or an enemy is in melee reach.
- **Double jump**: jump again in mid-air, and steer the second jump in any direction. It resets fall damage. Off for players who can fly.
- **Action camera**: a third-person follow camera. The mouse orbits the camera, you run relative to the camera, and the character turns to face where it runs. When you attack, mine or use an item, the character turns to face the camera direction, and you hit what is at the centre of the screen.

## Controls

All keys can be rebound under Options > Controls > Key Binds > Swift Stride.

| Action | Default key |
| --- | --- |
| Dodge roll | Left Alt |
| Toggle action camera | F6 |
| Double jump | Jump (Space) while in the air |

Pressing F5 also leaves the action camera.

## Configuration

Open Mods > Swift Stride > Config in game, or edit the files directly:

- `config/swiftstride-client.toml`: camera distance, turn speed, aim dot, roll animation, screen effect.
- `<world>/serverconfig/swiftstride-server.toml`: run speed, acceleration, dodge timing, i-frames, perfect dodge window and strength, double jump. On a server this is set by the server and synced to every player.

## Install

1. Install NeoForge for Minecraft 1.21.1.
2. Put `swiftstride-<version>.jar` in your `mods` folder. The mod is needed on both the client and the server.

## Building

The GitHub Actions workflow builds the jar on every push and uploads it as the `swiftstride-jar` artifact. To build locally you need Java 21:

```
./gradlew build
```

The jar is written to `build/libs/`. `./gradlew runClient` starts a test client.
