# Animatica Continuation

Animatica Continuation is an unofficial community continuation of Animatica for Fabric. It keeps support available for resource packs that use the MCPatcher/OptiFine [custom animated texture format](https://github.com/sp614x/optifine/blob/master/OptiFineDoc/doc/custom_animations.txt) without requiring OptiFine.

## Downloads

Get the mod from [Modrinth](https://modrinth.com/mod/animatica-continuation) or [GitHub Releases](https://github.com/EthanVisagie/Animatica-Continuation/releases). All current versions are betas.

| Minecraft | Latest version | Java | Fabric Loader | Download |
| --- | --- | --- | --- | --- |
| 26.1, 26.1.1, 26.1.2 | 0.6.2 beta | 25 or newer | 0.18.4 or newer | [Modrinth](https://modrinth.com/mod/animatica-continuation/version/epvwKYhN) / [GitHub](https://github.com/EthanVisagie/Animatica-Continuation/releases/tag/v0.6.2%2B26.1) |
| 1.21.11 | 0.6.2 beta | 21 or newer | 0.18.1 or newer | [Modrinth](https://modrinth.com/mod/animatica-continuation/version/uYcDzhp9) / [GitHub](https://github.com/EthanVisagie/Animatica-Continuation/releases/tag/v0.6.2%2B1.21.11) |

[Fabric API](https://modrinth.com/mod/fabric-api) is required. Animatica Continuation is a client-side mod, so servers do not need it.

## What It Supports

Animatica adds support for custom animated textures in resource packs, including:

- animated GUI textures
- animated entity textures
- animated block entity textures
- animated armor textures
- other MCPatcher/OptiFine animated textures

Animated blocks and animated items are already supported by vanilla Minecraft and do not need Animatica.

## What It Does Not Support

Animatica is only for animated textures. It does not add support for:

- fully custom GUIs
- custom entity models
- custom entity model part animations
- connected textures
- other unrelated MCPatcher or OptiFine resource pack features

Use a dedicated mod for those features, such as OptiGUI, CEM, or a connected textures mod.

## Installation

1. Install Fabric Loader for your Minecraft version.
2. Put Fabric API in your `mods` folder.
3. Put the Animatica Continuation jar for your Minecraft version in your `mods` folder.
4. Put compatible resource packs in your `resourcepacks` folder.
5. Enable the resource pack in-game.

## Older Packs on Minecraft 26.1

Minecraft 26.1 moved many textures. If a pack animates one of Minecraft's own textures at its old location, Animatica follows it to the new one.

If a pack ships its own copy of a moved texture, that animation will not show until the pack's author moves the texture. The game log names the pack and the new path.

## Reporting Issues

Open issues on this continuation repository when a supported animated texture pack fails to load, renders incorrectly, or causes a crash.

Include:

- Minecraft version
- Fabric Loader version
- Animatica Continuation version
- the affected resource pack
- `latest.log` or the crash report

## Building

Each Minecraft version has its own branch. Use [`26.1`](https://github.com/EthanVisagie/Animatica-Continuation/tree/26.1) with Java 25, or [`1.21.11`](https://github.com/EthanVisagie/Animatica-Continuation/tree/1.21.11) with Java 21.

```bash
./gradlew build
```

Built jars are written to `build/libs`.

## Credits

Animatica was originally created by FoundationGames. This continuation keeps the project available for newer environments while preserving the original scope of the mod.
