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
- Version `0.2.0`; type: beta
- Loader NeoForge; game version 1.21.1
- Dependencies: Villager Recruits (required), Growing Villages 0.1.1 or newer (required)

## Description (markdown body)

Send a recruit out to start a new village, and take some of your people with them.

**Recruits: Founder Villager** is an add-on for Villager Recruits and Growing Villages. Give a recruit a **Founder's Charter** and a place to go. They walk out, set up camp and hold it. The camp is a Growing Villages town, so it keeps growing after you leave.

## How it works
1. Craft a **Founder's Charter**: paper, a bell and any banner, shapeless.
2. **Sneak and use it on the ground** to mark the site. The site must be dry, have room to stand, and sit at least 96 blocks from any other camp or village.
3. **Use the charter on one of your recruits.** The first one is the founder.
4. **Use it on more recruits to sign them on as settlers**, up to 4 (`maxSettlers`). The chat line tells you what each will become.
5. **Use the charter in the air** (or on the founder again) to send them all. The charter is spent. Rename it in an anvil to name the camp.

## What the settlers do
- On arrival the founder lays down the camp: campfire, one bed for the founder and one for each settler who becomes a villager, a barrel, a composter (a villager workstation), a bell and a lantern post.
- A settler with **nothing to fight with** becomes an ordinary villager of the new town: it keeps its name, has no job at first, and takes one from the camp's workstations like any villager.
- A settler **carrying a weapon** stays a recruit and holds a post beside the camp. Plain Villager Recruits behaviour does the guarding.
- The founder stays a recruit and holds the camp.
- Growing Villages counts them: the town's beds, residents and guards show in `/growingvillages status`. Later villagers come from the beds the town builds as it grows.
- Settlers that do not arrive within ten minutes (`timeoutSeconds`) stay where they stopped.

## Commands
Operators: `/foundervillager send <recruit> <pos> [name [settlers]]` (the charter's order without the item), `/foundervillager status`.

## Config
`config/tradewind_founder_villager-common.toml`: `minSpacing`, `timeoutSeconds`, `ownerOnly`, `maxSettlers`.

## Requirements
- Minecraft 1.21.1, NeoForge, Villager Recruits 1.15.2 or newer, Growing Villages 0.1.1 or newer.
- Install on both client and server.

## Good to know
- Only recruits you own can be signed on (turn off with `ownerOnly`).
- A recruit that becomes a villager is replaced by the villager; its gear is not kept.
- Hiring a founder with money is not in this version; the charter is the way.
