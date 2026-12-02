# KitPreview

KitPreview adds a browsable, read-only catalog for EssentialsX and CMI kits on Bukkit, CraftBukkit, Spigot, Paper, Purpur, and Folia. It detects enabled providers automatically and reads their current kits when a player opens the catalog. DeluxeMenus can also open the catalog or any individual preview.

## Installation

1. Run a Bukkit-compatible server with the Java version it requires. Minecraft 1.8.8 runs on Java 8, and Paper 26.x requires Java 25. Check the [Paper Java version table](https://docs.papermc.io/paper/getting-started/).
2. Put the KitPreview JAR in `plugins/` and start the server. No extra runtime library downloads are required.
3. Run `/kp` in game. Use `/kp admin` to manage previews and kit contents.

Install a kit provider that supports your server. Official EssentialsX builds currently exclude Folia. CMI requires CMILib and a CMI build compatible with your server. [EssentialsX releases](https://github.com/EssentialsX/Essentials/releases) · [CMI documentation](https://www.zrips.net/cmi/)

Both providers can run together on compatible servers. Each kit has a qualified ID such as `essentials:starter` or `cmi:starter`. The catalog shows both entries if they share the same name.

KitPreview targets the Bukkit API from Minecraft 1.8.8 onward. Server and provider releases determine which features are available. See the compatibility checks below for combinations exercised in game.

## Commands and permissions

| Command | Description | Permission |
| --- | --- | --- |
| `/kp` | Open the kit catalog | `kitpreview.use` |
| `/kp open <kit>` | Open a preview. Use `provider:name` when the name matches multiple kits. | `kitpreview.use` |
| `/kp admin` | Open the management catalog, including hidden and disabled kits | `kitpreview.admin` |
| `/kp reload` | Reload the configuration, preview overrides and selected language file | `kitpreview.admin` |

`/kitpreview` is the main command, with `/kp` as a shorter alias. Use `/kitpreview:kitpreview` when another plugin registers the same command name. Reload also works from the server console.

`/kp open` suggests short kit names when one kit provider is enabled. With multiple providers, the suggestions include the provider prefix.

`kitpreview.use` defaults to everyone. Players see enabled kits if they have `essentials.kits.<name>`, `cmi.kit.<name>`, or `cmi.kit.<name>.preview` for the corresponding provider. Grant `kitpreview.view.all` to show every enabled, visible kit. This permission defaults to operators, as do `kitpreview.admin` and `kitpreview.edit.contents`. Kit previews never claim kits, run reward commands, or move the displayed items into player inventories.

## Configure the menus

`plugins/KitPreview/config.yml` controls the catalog and default preview titles, icon material, footer material, slot order, and layout. Use `&` color codes. Preview titles support `{kit}` and `{provider}`.

| Layout | Placement |
| --- | --- |
| `GRID` | Items fill `menu.grid-slots` in the order given and continue on the next page when needed. |
| `INVENTORY` | The first page shows storage in slots 0–26, hotbar in 27–35, armor in 36–39, and offhand in 40. Slots 41–53 can be filled in the EssentialsX editor for the preview. EssentialsX gives those items using its regular inventory placement. Items without positions fill available storage and continue on additional pages. |

`menu.catalog-slots` accepts slots 0–44, and `menu.grid-slots` accepts slots 0–53. An empty list uses every available cell in order. Catalogs and settings menus use `menu.footer` for their bottom row. Use `AIR` to leave their empty footer cells unfilled.

Player previews show a **Back** compass in the bottom center (50th cell, Bukkit slot 49). It returns to the kit catalog by default. Multi-page previews display page arrows in the bottom row. In an admin preview, Shift-right-click any kit cell with an empty cursor to open navigation controls.

Set `menu.back-command` in `config.yml` to run a command as the player when they click the compass. For example, use `'kitmenu'` with the registered command from the DeluxeMenus example. A leading slash is optional. To override the command for one kit, open `/kp admin`, select the kit, and left-click **Back command**. Right-click to inherit the global setting. In `previews.yml`, a per-kit `back-command: ''` explicitly opens the built-in catalog.

`plugins/KitPreview/previews.yml` can override a kit's display name, preview window title, catalog card, icon material, layout, and visibility. Keys use the provider ID and original kit name.

```yaml
essentials:
  starter:
    name: '&aStarter'
    title: '&8Preview &7| &f{kit}'
    catalog-name: '&6Starter Pack'
    provider-label: 'Adventure kits'
    catalog-lore:
      - '&7From {provider}'
      - '{preview_hint}'
    icon-material: IRON_SWORD
    layout: INVENTORY
    hidden: false
```

In `/kp admin`, select a kit to switch its layout, toggle visibility, or copy the item in your main hand as the catalog icon. Right-click the layout or icon control to restore its default. The preview button opens the configured layout, including for kits hidden from regular players. GUI changes are saved to `previews.yml`.

Open **Catalog card** in the kit's management screen to preview the player-facing card and edit its name, icon, lore, and provider label. In the lore editor, left-click a line to edit it, right-click to remove it, or use **Hide all lore** to clear the description. The default lore comes back when you reset it. Removing the provider line hides it from players while preserving the kit's command ID.

Set `menu.catalog-item-name`, `menu.catalog-item-lore`, and `menu.provider-labels` in `config.yml` to change the defaults for all cards. In `previews.yml`, an empty list (`catalog-lore: []`) hides the lore for that kit. Omitting the key inherits the default. Use `{kit}` for the display name, `{id}` for the qualified kit ID, `{provider}` for the displayed provider label, `{provider_id}` for the original provider ID, and `{preview_hint}` for the translated click hint. Run `/kp reload` after changing either file by hand.

## Edit kit contents

In `/kp admin`, select a kit and choose **Edit kit contents**. This also requires `kitpreview.edit.contents`. EssentialsX contents editing requires EssentialsX 2.22.0 or later, which understands the slot positions written by the editor.

- **EssentialsX** supports `kits.yml` and separate files in `kits/`. Left-click a kit item to pick it up. Drag it to an empty slot or click an occupied slot to swap the items. Right-click a kit cell while carrying the selected item to cancel the move. Pick up an item from your inventory and drop it into a kit slot to copy it. Left-click copies the full stack, and right-click copies one item. Dropping onto an occupied kit slot replaces it. Saving moved or copied slot positions automatically switches that kit's preview layout to `INVENTORY` so players see the saved slots (you can switch back to `GRID` in the kit's management menu at any time).
- Right-click a kit item with an empty cursor to open its settings. Enter the name or lore in the anvil, then use the green button to apply it. Servers without the native anvil API prompt for the same text in chat. Use `&` color codes in either field. Right-click the name or lore control to clear that field. The barrier removes the item from the draft.
- Item copies and metadata edits use the EssentialsX item format available on the server. When only the text format is available, edits are accepted if EssentialsX can read back the complete item.
- Shift-right-click a kit cell to open the editor controls. Use the emerald to save the draft, the chest to resume, or the compass to discard it and return to the kit menu. The same menu holds the page arrows. Opening it with a kit item selected cancels the selection and keeps the draft. Closing the editor or its controls discards unsaved edits. Saving preserves the cooldown and command and money entries. Changes are refused if the kit is defined in multiple files or its item list changed since the editor opened.
- **CMI** opens the native kit editor under the player's account. It also requires `cmi.command.kiteditor`. Select the kit in CMI to edit its items, armor, or other CMI settings. See [CMI kit editor documentation](https://www.zrips.net/cmi/kits/).

## Language

Set `language: en` or `language: tr` in `plugins/KitPreview/config.yml` and run `/kp reload`. Customize the text in `plugins/KitPreview/lang/en.yml` and `plugins/KitPreview/lang/tr.yml`. Missing keys use the bundled translation for the selected language, then English. Leave the menu titles blank in `config.yml` to use the language file's titles.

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

With JDK 8+ and Maven installed, run `mvn clean verify`. The installable JAR is `target/kitpreview-0.1.12.jar`. Tagged builds are also available from [GitHub Releases](https://github.com/requlogia-com/KitPreview/releases).

## Compatibility checks

The following combinations were exercised with a connected player. The EssentialsX checks included the catalog, admin menu, slot editing, saved previews, and reload unless otherwise stated.

| Server | Minecraft | Provider or check |
| --- | --- | --- |
| CraftBukkit, Spigot | 1.8.8 | EssentialsX 2.22.0 on Java 8, including item copies and chat text input |
| Paper | 1.9.4, 1.10.2, 1.11.2, 1.12.2, 1.13.2, 1.14.4, 1.15.2, 1.18.2, 1.19.4, 1.20.6, 1.21.4, 1.21.11 | EssentialsX 2.22.0 |
| Paper | 1.16.5, 1.17.1 | Catalog and preview with EssentialsX 2.20.1. EssentialsX 2.22.0 encountered a missing Adventure class on these Paper builds. |
| Paper, Purpur | 26.1.2 | EssentialsX 2.22.0 on Java 25 |
| Paper | 26.2, 26.3 | EssentialsX 2.22.1 development build on Java 25 |
| Purpur | 26.3 | EssentialsX 2.22.1 development build on Java 25 |
| Folia | 26.1.2, 26.3 | Player catalog, admin menu, and reload with no kit provider |

The Minecraft 26.2 and 26.3 checks used ViaVersion and ViaBackwards for the test client. KitPreview itself does not require either plugin. CMI and CMILib were unavailable for a live integration check.

KitPreview source is available under the [MIT License](LICENSE).

