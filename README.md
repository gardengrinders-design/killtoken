# KillCoins

A Paper plugin for Unstable Practice.

- Killing a player gives coins (10 by default).
- A sidebar on the right of the screen shows your Coins, Kills, Deaths and K/D.
- `/stats` opens a menu with your stats. `/stats <player>` shows someone else's.
- `/leaderboard` (or `/lb`, `/top`) opens the top 10 killers.
- `/sidebar` turns the sidebar on or off for you.
- `/coins` shows your coins. Admins can use `/coins give|take|set <player> <amount>`.

Stats are saved in `plugins/KillCoins/data.yml`. Change coins per kill, the
same-victim cooldown and all the text in `plugins/KillCoins/config.yml`.

## Build the plugin (easiest way, no installs)

1. Make a free account at github.com and create a new repository.
2. Upload everything in this folder to it (including the hidden `.github` folder).
3. Open the **Actions** tab and wait for "Build plugin" to finish (about a minute).
4. Open the finished run and download **KillCoins**. Unzip it to get `KillCoins.jar`.

## Build it on your own computer

Install Java 21 and Maven, open a terminal in this folder and run `mvn package`.
The plugin is `target/KillCoins.jar`.

## Install

Put `KillCoins.jar` in your server's `plugins` folder and restart the server.

## Different Minecraft version?

Open `pom.xml` and change `1.21.4-R0.1-SNAPSHOT` to your version, for example
`1.21.1-R0.1-SNAPSHOT`. Also change `api-version` in
`src/main/resources/plugin.yml` if you are not on 1.21. Paper 1.20.5 and newer
need Java 21.

## Known limits

- The sidebar replaces other sidebars. If you already use a scoreboard or tab
  plugin (like TAB or FeatherBoard), turn one of them off or ask for a version
  that hooks into it.
- Kills only count when a player is the killer, not for mobs or falling.
