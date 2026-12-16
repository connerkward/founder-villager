# CurseForge listing: Recruits: Founder Villager

Field values for the project and version forms (the upload script reads `publish.json`).

## Project
- Title: Recruits: Founder Villager
- Slug: `founder-villager`
- Categories: game-mechanics, adventure
- Environment: client_side required, server_side required
- License: MIT
- Source and issues: https://github.com/connerkward/founder-villager
- Icon: `publish/icon.png`

## Version form
- Version `0.1.0`; type: beta
- Loader NeoForge; game version 1.21.1
- Dependencies: Villager Recruits (required), Growing Villages (required)

## Description (markdown body)

Send a recruit out to start a new village.

**Recruits: Founder Villager** is an add-on for Villager Recruits. Hire a recruit the way you always do, then give them a **Founder's Charter** and a place to go. They walk out, set up camp, and hold it. With **Growing Villages** installed, the camp does not stay a camp.

## How it works
1. Craft a **Founder's Charter**: paper, a bell and any banner, shapeless.
2. **Sneak and use it on the ground** to mark the site. The site must be dry, have room to stand, and sit at least 96 blocks from any other camp or village.
3. **Use the charter on one of your recruits.** The charter is spent and the recruit sets out.
4. On arrival they lay down a starter camp: campfire, bed, barrel, crafting table, bell and a lantern post. Then they hold the spot.
5. Rename the charter in an anvil to name the camp.

## Growing Villages
The new camp is founded as a Growing Villages town (required) as a growing town and gets its first construction site straight away. Trade with its villagers, connect it to other villages, and it grows through palisade, watchtower, stone wall and market, one building at a time.

## Commands
Operators: `/foundervillager send <recruit> <pos> [name]` (the charter's order without the item), `/foundervillager status`.

## Config
`config/tradewind_founder_villager-common.toml`: `minSpacing`, `timeoutSeconds`, `ownerOnly`.

## Requirements
- Minecraft 1.21.1, NeoForge, Villager Recruits 1.15.2 or newer, Growing Villages.
- Install on both client and server.
- Growing Villages.

## Good to know
- Only recruits you own take the order (turn off with `ownerOnly`).
- A founder that cannot reach the site in ten minutes stays where it stopped.
- Nothing of Villager Recruits is copied or shipped.
