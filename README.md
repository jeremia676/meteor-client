
<p align="center">
<img src="https://meteorclient.com/icon.png" alt="meteor-client-logo" width="15%"/>
</p>

<h1 align="center">Meteor</h1>
<p align="center">A Minecraft Fabric Utility Mod for anarchy servers.</p>

<div align="center">
    <a href="https://discord.gg/bBGQZvd"><img src="https://img.shields.io/discord/689197705683140636?logo=discord" alt="Discord"/></a>
    <br>
    <img src="https://img.shields.io/github/last-commit/MeteorDevelopment/meteor-client" alt="GitHub last commit"/>
    <img src="https://img.shields.io/github/commit-activity/w/MeteorDevelopment/meteor-client" alt="GitHub commit activity"/>
    <img src="https://img.shields.io/github/contributors/MeteorDevelopment/meteor-client" alt="GitHub contributors"/>
    <br>
    <img src="https://img.shields.io/github/languages/code-size/MeteorDevelopment/meteor-client" alt="GitHub code size in bytes"/>
    <img src="https://img.shields.io/endpoint?url=https://ghloc.vercel.app/api/MeteorDevelopment/meteor-client/badge?filter=.java$&label=lines%20of%20code&color=blue" alt="GitHub lines of code"/>
</div>

## Usage

### Building
- Clone this repository
- Run `./gradlew build`

### Installation
Follow the [guide](https://meteorclient.com/faq/installation) on the wiki.

## Cheat gate
Every module is classified as `LEGIT`, `BORDERLINE` or `CHEAT` in `systems/modules/ModuleTiers.java`. On servers the
cheat tier is hidden and gets disabled, so you cannot see or toggle `Flight`, `Reach`, `KillAura`, `Freecam`, ... while
playing with other people, everything else keeps working. Cheats come back on a server as soon as every player that is
online typed the keyword `cheat` in chat, so the whole server agrees on them. Keyword, time window and the gate itself
are configurable in `Config > Cheat Gate`. In singleplayer nothing is ever hidden.

## Server blacklist
Some servers scan the client (brand, plugin channels, sign translation keys) and kick anyone who runs a cheat client
anyway. On those servers the cheats are switched off instead of hidden, so nothing has to be hidden in the first place.

The list is public and lives in [jeremia676/server-blacklist](https://github.com/jeremia676/server-blacklist) — anyone
can add a server with a pull request, removing one is up to the owner:

- `ServerBlacklist` downloads `blacklist.json` at startup and hourly, and caches the last good copy in the client folder
  so it also works offline.
- The address you connect to is matched against the list by domain: lowercase, no port, no protocol, and an entry
  also covers every subdomain of it (`donutsmp.net` blocks `play.donutsmp.net`).
- On a match every `CHEAT` module is disabled and hidden, and **nothing is announced**: no chat message on join, no
  warning when you try to toggle one, and the `cheat` keyword does not unlock them. They stay off until you leave.
- `whitelist.json` in the same repository lists servers that always keep their cheats; it wins over the blacklist, so
  a server listed there is never disabled.
- Anyone can add a server on the page without a GitHub account, ten per day and IP; deletions and every whitelist
  entry stay with the owner.
- `Config > Server Blacklist` has the toggle and both urls (default
  `https://raw.githubusercontent.com/jeremia676/server-blacklist/main/blacklist.json` and
  `…/whitelist.json`).


## Contributions
We will review and help with all reasonable pull requests as long as the guidelines below are met.

- The license header must be applied to all java source code files.
- IDE or system-related files should be added to the `.gitignore`, never committed in pull requests.
- In general, check existing code to make sure your code matches relatively close to the code already in the project.
- Favour readability over compactness.
- If you need help, check out the [Google Java Style Guide](https://google.github.io/styleguide/javaguide.html) for a reference.

## Bugs and Suggestions
Bug reports and suggestions should be made in this repo's [issue tracker](https://github.com/MeteorDevelopment/meteor-client/issues) using the templates provided.  
Please provide as much information as you can to best help us understand your issue and give a better chance of it being resolved.

## Donations
All of our work is completely free and non-profit (donations pay only for hosting costs), therefore we are very grateful for all donations made to support us in running our community.  
Donations can be made via our [website](https://meteorclient.com/donate) and the minimum amount to get donor benefits is €5.  
You will be rewarded with a role on our Discord server and a customisable in-game cape.  
⚠️ _Make sure to create a Meteor account and link your Discord and Minecraft accounts to fully experience your rewards._ ⚠️

## Credits
[Cabaletta](https://github.com/cabaletta) and [WagYourTail](https://github.com/wagyourtail) for [Baritone](https://github.com/cabaletta/baritone)  
The [Fabric Team](https://github.com/FabricMC) for [Fabric](https://github.com/FabricMC/fabric-loader) and [Yarn](https://github.com/FabricMC/yarn)

## Licensing
This project is licensed under the [GNU General Public License v3.0](https://www.gnu.org/licenses/gpl-3.0.en.html). 

If you use **ANY** code from the source:
- You must disclose the source code of your modified work and the source code you took from this project. This means you are not allowed to use code from this project (even partially) in a closed-source and/or obfuscated application.
- You must state clearly and obviously to all end users that you are using code from this project.
- Your application must also be licensed under the same license.

*If you have any other questions, check our [FAQ](https://meteorclient.com/faq) or ask in our [Discord](https://meteorclient.com/discord) server.*
