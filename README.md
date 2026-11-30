# Swift Stride

A NeoForge mod for Minecraft 1.21.1 that gives the player fast, responsive action-RPG movement inspired by the feel of Ys VIII. It uses only Minecraft's own assets.

## Features

- **Run and sprint**: the normal run turns instantly and stops almost at once. Sprint starts like vanilla (sprint key or double-tap forward); it is faster, carves its turns, brakes hard on U-turns and slides a little when you let go. Speed left over from a roll carries on if you keep going the same way and is scrubbed off quickly if you steer against it. Speed and Slowness effects still apply. Sneaking, swimming, ladders, flying and elytra keep vanilla movement.
- **Dodge roll**: a quick roll in the direction you are holding (or the way you face). Press dodge again near the end of a roll to chain straight into the next one. You can bend a roll toward where you hold, or brake it by holding against it. In the air it is a shorter roll, as many times as you like, and jumping out of a roll keeps its speed. You are invincible to attacks, projectiles and explosions for the first few ticks. Other players see you roll too.
- **Perfect dodge (Flash Move)**: dodge right as an attack is about to land and time slows for nearby enemies. They are nearly frozen, can't hit you, projectiles crawl, and your hits do bonus damage. It triggers when a hit would have landed during the timing window, or when you dodge while a projectile is on course, a bow is drawn at you, a creeper is about to blow, or an enemy is in melee reach.
- **Double jump**: jump again in mid-air, and steer the second jump in any direction. It resets fall damage. Falls are a little heavier than vanilla for a punchier jump arc. Off for players who can fly.
- **Step up and held jump**: you walk up one-block ledges like stairs instead of having to jump. A tap of jump is the usual hop; holding it keeps pushing you up, to about twice as high. Both can be turned off in the config.
- **Action camera**: an over-the-shoulder third-person camera. The mouse orbits it, you run relative to the camera, and the character turns to face where it runs; it swings in behind you as you run when you leave the mouse alone. Walls ease the camera in and out smoothly, and your character fades out if the camera gets pushed in close. Breaking, placing, using items and shooting all aim at what the crosshair shows. When the crosshair is on nothing in reach, a smart cursor (Terraria-style) picks the block along a line from you toward it, so placing builds bridges and stairs out toward where you look. Holding a block zooms the camera in for building.

## Controls

All keys can be rebound under Options > Controls > Key Binds > Swift Stride.

| Action | Default key |
| --- | --- |
| Dodge roll | Left Alt |
| Toggle action camera | F6 |
| Toggle camera auto-follow | F7 |
| Sprint | Vanilla sprint key, or double-tap forward |
| Double jump | Jump (Space) while in the air |

Pressing F5 also leaves the action camera.

## Configuration

Open Mods > Swift Stride > Config in game, or edit the files directly:

- `config/swiftstride-client.toml`: camera distance, shoulder offset (negative for the left shoulder), elevation, aim from crosshair, cursor mode (CROSSHAIR, SNAP, SMART), building zoom (OFF, HOLDING_BLOCK, AFTER_BUILDING), turn speed, aim dot, roll animation, screen effect.
- `<world>/serverconfig/swiftstride-server.toml`: run speed, acceleration, dodge timing, i-frames, perfect dodge window and strength, step up, held jump, double jump. On a server this is set by the server and synced to every player.

## For other mods

The `com.nitpicky.swiftstride.api` package lets another mod plug into the movement, camera and animation: `SwiftStrideApi.registerController` (moves that steer the player and own the attack key), `registerPoseProvider` (take over the cartoon animation, with `ActionPose`), `setTargetProvider` (a lock-on target for the camera), `onDodgeAnimation`, and `DodgeEvent` on the server. Combat lives in the separate [Combat Overhaul](https://github.com/Nitpicky/combat-overhaul-mod) mod, which uses this.

## Install

1. Install NeoForge for Minecraft 1.21.1.
2. Put `swiftstride-<version>.jar` in your `mods` folder. The mod is needed on both the client and the server.

## Building

The GitHub Actions workflow builds the jar on every push and uploads it as the `swiftstride-jar` artifact. To build locally you need Java 21:

```
./gradlew build
```

The jar is written to `build/libs/`. `./gradlew runClient` starts a test client.
