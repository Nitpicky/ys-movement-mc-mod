# Swift Stride

A NeoForge mod for Minecraft 1.21.1 that gives the player fast, responsive action-RPG movement inspired by the feel of Ys VIII. It uses only Minecraft's own assets.

## Features

- **Run and sprint**: the normal run turns instantly and stops almost at once. Sprint starts like vanilla (sprint key or double-tap forward); it is faster, carves its turns, brakes hard on U-turns and slides a little when you let go. Speed left over from a roll carries on if you keep going the same way and is scrubbed off quickly if you steer against it. Speed and Slowness effects still apply. Sneaking, swimming, ladders, flying and elytra keep vanilla movement.
- **Dodge roll**: a quick roll in the direction you are holding (or the way you face). Press dodge again near the end of a roll to chain straight into the next one. You can bend a roll toward where you hold, or brake it by holding against it. In the air it is a shorter roll, as many times as you like, and jumping out of a roll keeps its speed. You are invincible to attacks, projectiles and explosions for the first few ticks. Other players see you roll too.
- **Perfect dodge (Flash Move)**: dodge right as an attack is about to land and time slows for nearby enemies. They are nearly frozen, can't hit you, projectiles crawl, and your hits do bonus damage. It triggers when a hit would have landed during the timing window, or when you dodge while a projectile is on course, a bow is drawn at you, a creeper is about to blow, or an enemy is in melee reach.
- **Double jump**: jump again in mid-air, and steer the second jump in any direction. It resets fall damage. Falls are a little heavier than vanilla for a punchier jump arc. Off for players who can fly.
- **Sword combo**: with a sword in your main hand and the action camera on, attack plays a 4-hit combo: a slash, a backhand, an overhead chop and a spinning finisher. Each swing carries you forward and locks your movement until it ends. Press again during a swing to chain the next one. Slashes hit everything in an arc in front of you; the finisher hits all around. Dodge cancels a swing at any time. Swings in the air hang you in place for a moment.
- **Lock-on**: press the lock-on key to lock the nearest enemy in front of the camera; press it again to let go. The camera keeps the target in view, you face it when standing still, and sword swings go at it. A red marker spins over the target. The lock drops if the target dies, gets far away, or stays out of sight for two seconds.
- **Spear** (new item, crafted like a sword with an iron ingot on two sticks diagonally, also in the Combat tab): with the action camera on, attack does three thrusts; a fourth attack vaults you onto the target (lock-on target, or the nearest mob ahead within 6 blocks) and kicks you far up and back. You hang there for a moment: attack to dive back onto the target, or you fall. Once a dive lands, attack before you slip off the target to be knocked back up into another short hang, then attack again to dive. Each loop is a tick quicker than the last, up to a top speed; miss a press and you fall. (Testing build: every spear hit deals 1 damage.) Under a ceiling or near a wall the kick-off stays low and close, so it works in caves. No fall damage from the aerial part. Dodge lets go at any time.
- **Action camera**: a third-person follow camera. The camera sits above and behind you and swings in behind you as you run when you leave the mouse alone. The mouse orbits it, you run relative to the camera, and the character turns to face where it runs. Walls ease the camera in and out smoothly, and your character fades out if the camera gets pushed in close. When you attack, mine or use an item, the character turns to face the camera direction, and you hit what is at the centre of the screen.

## Controls

All keys can be rebound under Options > Controls > Key Binds > Swift Stride.

| Action | Default key |
| --- | --- |
| Dodge roll | Left Alt |
| Toggle action camera | F6 |
| Toggle camera auto-follow | F7 |
| Sprint | Vanilla sprint key, or double-tap forward |
| Double jump | Jump (Space) while in the air |
| Sword combo | Attack (left click) with a sword, action camera on |
| Lock on / release | R |
| Spear loop | Attack (left click) with the spear, action camera on |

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
