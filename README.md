# Nightwork

A mod for Minecraft 26.1.2 with NeoForge. Sleep makes the night pass fast. The furnaces and the crops do the work of the
night, and the monsters can still attack.

## Functions

- **Fast night**: when the players sleep, the clock runs fast to the morning. A full night takes 40 seconds.
- **Work of the night**: furnaces, campfires, brewing stands, crops, saplings and young animals get the time of the
  night. The mod does not run the full game faster.
- **Automatic farms**: hoppers, redstone and items on the ground run at the speed of the game. The mod grows a cane or a
  bamboo in steps, so an observer sees each step.
- **Danger**: monsters come to a player who sleeps in a place that they can reach. Sleep in a closed place.
- **Moon on the screen**: a half circle shows the position of the moon and the time to the morning.

The mod is necessary on the server. The client also needs it for the moon.

## Options

The file `nightwork-server.toml` has the length of the night, the speed of the game, the work of the night and the
number of monsters. The file `nightwork-client.toml` has the display of the moon. The screen of the mod in the mod list
also changes these options.

## Other mods

A mod or a data pack can give the time of the night to its own blocks. See
[`docs/design.md`](docs/design.md#connection-with-other-mods).

## Development

See [`CONTRIBUTING.md`](CONTRIBUTING.md).

## License

[MIT](LICENSE)
