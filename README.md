# HexFlow for NeoForge 26.3

**Unofficial port for Minecraft 26.3, NeoForge 26.3.0.98 through 26.3.0.102 and Java 25.** All credit for the original project goes to its original owners, authors and credited contributors. [Original project](https://github.com/YukkuriC/HexFlow) · [Pinned source and original notices](https://github.com/YukkuriC/HexFlow/tree/0c9cbc0ca1d86a570e016a9fcba7453eb59bc735)

Please do not open pull requests on this fork. Send proposed changes for the original project to its maintainers under their contribution rules. Report problems specific to the NeoForge 26.3 port in this fork’s issue tracker when enabled. See the original material below for its authors, artist, translation, and contributor credits and relative asset links. Recorded attribution: YukkuriC (2024)

## Build the port

From the root of a local checkout of the `neoforge-26.3` branch, use JDK 25 and the Gradle wrapper in `port/`. Guide conversion also uses Python 3. The first build needs network access for the wrapper, plugins and ordinary Gradle dependencies.

Set `HEXPORT_MAVEN` to a Maven directory containing the exact paths and SHA-256 values in the [build-input lock](port/dependency-lock.json). Use the pinned Hex Casting JAR and POM and any additional files listed for this project. The historical HexPort-produced artifacts are currently available through the local build-input kit. A fresh checkout needs access to those exact files before it can build.

```sh
cd port
./gradlew "-PhexLocalMaven=${HEXPORT_MAVEN:?Set HEXPORT_MAVEN to the extracted maven directory}" :jar
```

In Windows PowerShell, run `cd port` followed by `.\gradlew.bat "-PhexLocalMaven=$env:HEXPORT_MAVEN" :jar`. The gameplay JAR appears in `port/build/libs/` relative to the repository root. Copy that JAR and its required mods into a fresh NeoForge 26.3.0.98 through 26.3.0.102 profile’s `mods/` directory.

### Required runtime dependencies

- Hex Casting `[1.0.0]`
- Kotlin for Forge `[6.4.0,)`

### Optional runtime integrations

Hexparse

### Pinned local build and verification inputs

- `at.petrak.hexcasting:hexcasting:1.0.0+26.3.r34.e4eb6b46ee9b` (pinned-base)

## Notices

The original notice and upstream authoring files are retained at their original paths. The port build also carries the applicable project notice. The pinned upstream source remains at the repository root. The NeoForge 26.3 implementation, build, and guide inputs live in `port/`. [Port provenance](port/PORT-SOURCE.json)


## Original upstream documentation

# HexFlow

[![Curseforge](https://badges.moddingx.org/curseforge/versions/1192840) ![CurseForge](https://badges.moddingx.org/curseforge/downloads/1192840)](https://www.curseforge.com/minecraft/mc-mods/hexflow)  
[![Modrinth](https://badges.moddingx.org/modrinth/versions/MRC1BQpK) ![Modrinth](https://badges.moddingx.org/modrinth/downloads/MRC1BQpK)](https://modrinth.com/mod/hexflow)

Adds several new patterns for better control of spell executions.

[<img src="https://github.com/SamsTheNerd/HexGloop/blob/73ea39b3becd/externalassets/hexdoc-badgecozy.svg?raw=true" alt="A badge for hexdoc in the style of Devins Badges" width=180>](https://yukkuric.github.io/HexFlow)
[<img src="https://github.com/SamsTheNerd/HexGloop/blob/73ea39b3becd/externalassets/addon-badge-cozy.svg?raw=true" alt="A badge for addons.hexxy.media in the style of Devins Badges" width=160>](https://addons.hexxy.media)

## Features

_read HexBook for more details_

- LOTS of thoth
    - pure thoth
    - pure reduce
    - iterate inside cuboid
    - iterate on straight line
    - (great spell) floodfill BFS by block type
    - sort iotas by:
        - ascending computed key
        - a comparator that determines which iota comes first
- with non-Thoth loops
    - yet another infinite-loop(evaluatable) pattern
    - FSM looper
- build_nested(list,num)
- nested_modify(list,list,any)
- noob num evaluator
- mass rotate(num,list)
- weak escape being persistent in nested parens
- pattern to copy arbitrary many elements in stack at once
- call_stack(program[, arg_count])

## Build inputs from public sources

To prepare the locked dependencies from public sources, use the [Hex Casting bootstrap](https://github.com/Dustin-Wleczyk/HexMod/blob/neoforge-26.3/port/README.md#build-from-source) with this port and its producer checkouts. Pass its Maven directory to the documented wrapper command.
