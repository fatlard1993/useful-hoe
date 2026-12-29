# Useful Hoe

<a href="https://fatlard1993.github.io/ender-index/mod/github/fatlard1993/useful-hoe"><img src="https://fatlard1993.github.io/ender-index/badge.svg" alt="Get it on ender index"></a>

The hoe works a patch, not a block: till it, plant it, bone-meal it and harvest it, a click each, with seeds or bone meal in your off hand.

![Three square patches worked into a meadow, one hoe click each: a patch tilled to farmland, a patch sown with wheat seedlings, and a patch of ripe wheat](screenshots/hoe-patches.jpg)

## How to use

1. **Tilling**: Right-click on grass/dirt with a hoe to till the area
2. **Planting**: Hold seeds in your off-hand and right-click farmland
3. **Bonemealing**: Hold bone meal in your off-hand and right-click crops
4. **Harvesting**: Right-click farmland with mature crops to harvest and replant

Actions happen one stage at a time in priority order: **Till > Plant > Bonemeal > Harvest**

Hold **Sneak** to use vanilla single-block behavior.

- **Sweet berry harvesting**: Pick berries without breaking the bush
- **Vertical crop harvesting**: sugar cane, bamboo, cactus and kelp harvest everything above the base
- **Fortune support**: Fortune enchantment on hoe increases crop drops
- **Reach enchantment**: New enchantment to increase hoe area (5 levels), from the enchanting table, librarian trades and loot chests

## Learn more

- [The area](docs/area.md): the preview colours, the area each Reach level works, and what a sweep costs the hoe.
- [Rain and whole-plant crops](docs/crops.md): how rain brings a crop on, and the modded crops taken whole.
- [With other mods](docs/other-mods.md): Dirt Slab, Hemp Craft, and the farmer's lessons with Village Quests.

## For server owners

Server-side, beside [Fabric API](https://modrinth.com/mod/fabric-api); works with vanilla clients on a server without Pandorical. [Pandorical](https://github.com/fatlard1993/pandorical) is optional, and brings the settings page and rain growth; with it on the server, every Java player needs it to join.

### Configuration

A config file is created at `config/useful-hoe.json` on first run. With Pandorical installed, the switches and the durability costs are also on the Useful Hoe page of the mod menu, for ops, and a change there takes effect at once; a change to the file needs a server restart.

| Field | Default | Description |
|-------|---------|-------------|
| `reach0` to `reach5` | See [table](docs/area.md#area-sizes-by-reach-level) | Area `[width, depth]` per Reach enchantment level (max 32) |
| `durabilityBaseCost` | `1` | Flat durability cost per area action |
| `durabilityPerBlock` | `1` | Additional durability cost per affected block |
| `particlePreviewEnabled` | `true` | Show colored particle preview when holding a hoe |
| `particleTickInterval` | `4` | Ticks between particle updates (higher = less frequent). Each dot lasts between 4 and 20 ticks, so above 4 the outline flickers |
| `tillEnabled` | `true` | Enable area tilling |
| `plantEnabled` | `true` | Enable area planting |
| `bonemealEnabled` | `true` | Enable area bonemealing |
| `harvestEnabled` | `true` | Enable area harvesting |

### Rain growth

This is one of Pandorical's rules of the world, so it needs Pandorical on the server; Useful Hoe asks for it on, and an op can switch it off, or set its number of extra rolls (`rainGrowthTicks`, up to 8), on Pandorical's page of the mod menu. What counts is the block tag `#pandorical:rain_grown`, which takes in `#useful-hoe:rain_grown`, so a mod that ships a tag file for either keeps working.

### Whole-plant crops

What counts is the block tag `#useful-hoe:harvested_whole`, which nothing vanilla is in; a mod adds its own by shipping a tag file, again with no dependency on this one. Whether one is ready is asked of the block itself, by the one question vanilla lets any block answer about its own growth: a crop that bone meal would still bring on is left standing, and one it would not is taken.

### Development

Installing is in [DEVELOPMENT.md](DEVELOPMENT.md).

### License

MIT, see [LICENSE](LICENSE).
