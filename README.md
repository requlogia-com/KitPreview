# KitPreview

KitPreview adds a browsable, read-only catalog for EssentialsX and CMI kits on Paper. It detects enabled providers automatically and reads their current kits when a player opens the catalog. The built-in menus use [Inventory Framework](https://github.com/stefvanschie/IF), and DeluxeMenus can open the catalog or any individual preview.

## Installation

1. Use Paper 1.21.11 with Java 21 and install [EssentialsX](https://github.com/EssentialsX/Essentials/releases) or [CMI and CMILib](https://www.zrips.net/cmi/).
2. Put the KitPreview JAR in `plugins/` and start the server.
3. Run `/kp` in game. Use `/kp admin` to manage previews and kit contents.

Both providers can run together. Each kit has a qualified ID such as `essentials:starter` or `cmi:starter`. The catalog shows both entries if they share the same name.

## Commands and permissions

| Command | Description | Permission |
| --- | --- | --- |
| `/kp` | Open the kit catalog | `kitpreview.use` |
| `/kp open <kit>` | Open a preview. Use `provider:name` when the name matches multiple kits. | `kitpreview.use` |
| `/kp admin` | Open the management catalog, including hidden and disabled kits | `kitpreview.admin` |
| `/kp reload` | Reload the configuration, preview overrides and selected language file | `kitpreview.admin` |

`/kitpreview` is the main command, with `/kp` as a shorter alias. Use `/kitpreview:kitpreview` when another plugin registers the same command name. Reload also works from the server console.

`kitpreview.use` defaults to everyone. Players see enabled kits if they have `essentials.kits.<name>`, `cmi.kit.<name>`, or `cmi.kit.<name>.preview` for the corresponding provider. Grant `kitpreview.view.all` to show every enabled, visible kit. This permission defaults to operators, as do `kitpreview.admin` and `kitpreview.edit.contents`. Kit previews never claim kits, run reward commands, or move the displayed items into player inventories.

## Configure the menus

`plugins/KitPreview/config.yml` controls the catalog and default preview titles, icon material, footer material, slot order, and layout. Use `&` color codes. Preview titles support `{kit}` and `{provider}`.

| Layout | Placement |
| --- | --- |
| `GRID` | Items fill `menu.grid-slots` in the order given and continue on the next page when needed. |
| `INVENTORY` | The first page shows storage in slots 0–26, hotbar in 27–35, armor in 36–39, and offhand in 40. Items without positions fill available storage and continue on additional pages. |

`menu.catalog-slots` and `menu.grid-slots` accept an ordered list of slots from 0 to 44. An empty list uses all 45 slots. The last row holds navigation. Use `AIR` as the footer material to leave empty footer slots unfilled.

`plugins/KitPreview/previews.yml` can override any kit's catalog name, title, icon material, layout, and visibility. Keys use the provider ID and original kit name shown in the catalog.

```yaml
essentials:
  starter:
    name: '&aStarter'
    title: '&8Preview &7| &f{kit}'
    icon-material: IRON_SWORD
    layout: INVENTORY
    hidden: false
```

In `/kp admin`, select a kit to switch its layout, toggle visibility, or copy the item in your main hand as the catalog icon. Right-click the layout or icon control to restore its default. The preview button opens the configured layout, including for kits hidden from regular players. GUI changes are saved to `previews.yml`.

## Edit kit contents

In `/kp admin`, select a kit and choose **Edit kit contents**. This also requires `kitpreview.edit.contents`.

- **EssentialsX** supports `kits.yml` and separate files in `kits/`. Left-click a kit item to pick it up. Drag it to an empty slot or click an occupied slot to swap the items. Pick up an item from your inventory and drop it into a kit slot to copy it. Left-click copies the full stack, and right-click copies one item. Dropping onto an occupied kit slot replaces it. Select the `INVENTORY` preview layout to show the saved kit positions to players.
- Right-click a kit item with an empty cursor to open its settings. Change its name or add a lore line in the anvil and apply it with the green button. Use `&` color codes in either field. Right-click the name or lore control to clear that field. The barrier removes the item from the draft.
- Use the emerald to save the EssentialsX draft. Closing the editor or returning to the kit menu discards unsaved edits. Saving preserves the cooldown and command and money entries. Changes are refused if the kit is defined in multiple files or its item list changed since the editor opened.
- **CMI** opens the native kit editor under the player's account. It also requires `cmi.command.kiteditor`. Select the kit in CMI to edit its items, armor, or other CMI settings. See [CMI kit editor documentation](https://www.zrips.net/cmi/kits/).

## Language

Set `language: en` or `language: tr` in `plugins/KitPreview/config.yml` and run `/kp reload`. Customize the text in `plugins/KitPreview/lang/en.yml` and `plugins/KitPreview/lang/tr.yml`. Missing keys use the bundled English text. Leave the menu titles blank in `config.yml` to use the language file's titles.

## DeluxeMenus

Add a player action to an existing DeluxeMenus item.

```yaml
left_click_commands:
  - '[player] kitpreview:kitpreview'
right_click_commands:
  - '[player] kitpreview:kitpreview open essentials:starter'
```

The [complete example](examples/deluxemenus/kitpreview.yml) can be copied to `plugins/DeluxeMenus/gui_menus/kitpreview.yml`. Add it under `gui_menus` in the DeluxeMenus configuration, then restart the server to register `/kitmenu`. Replace `essentials:starter` with one of your kit IDs. See [DeluxeMenus external menu documentation](https://wiki.helpch.at/helpchat-plugins/deluxemenus/external-menus).

```yaml
gui_menus:
  kitpreview:
    file: kitpreview.yml
```

## Build

With JDK 21 and Maven installed, run `mvn clean verify`. The installable JAR is `target/kitpreview-0.1.0-SNAPSHOT.jar`.

KitPreview source is available under the [MIT License](LICENSE). The bundled Inventory Framework license is included in the JAR.

