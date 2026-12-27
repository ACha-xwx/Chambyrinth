# Chambyrinth UI Style

## V3 visual language

Use Fusion Pixel, dark blue panels and brass edges. Leave the meadow and workshop visible around panels. JavaFX controls handle focus and input. Canvas artwork supplies the custom frames, crystalline meters and badges. Use the shared rules in [chambyrinth.css](src/main/resources/ui/chambyrinth.css) for new controls. The V1 green panel palette and dashed focus outline are retired.

## Shared tokens

| Role | V3 value | Owner and use |
|---|---|---|
| Panel | `rgba(12, 24, 34, 0.94)` | `.game-panel` uses `#0C1822` at 94% opacity with a 2 px `#365280` border and a hard shadow |
| Card | `#0E1B29` | `.game-card` and the resting economy offer |
| Action | `#122334` | `.game-action` uses `#1C364E` on hover and `#0B1622` while pressed |
| Primary text | `#E2EEF8` | Standard action text, pause headings and economy labels |
| Brass | `#D6A03E` | `.game-primary` border over a `#1B483E` face with `#F6F0D4` text |
| Keyboard focus | `#FFE080` | `.game-action:focused` uses a solid 2px border. Keep the focus order consistent with the visual order. |
| Secondary text | `#9AB4AE` | WorkshopPanel muted copy. Other panels use their own contrast pairs below. |
| Disabled action | `#70859A` | Text on `#0D1722` at 78% control opacity. Include the reason when an action is unavailable. |

Use 4, 8, 12, 16 and 24 logical-pixel spacing. Prefer Fusion Pixel 24–32 for headings, 16–18 for section labels, 14–18 for body and actions, and 12–14 for supporting text. Keep shared controls square. Use native-sized icon crops and nearest-neighbor rendering. Preserve source-pack license files and attribution.

## Component exceptions

- **PauseMenu and EconomyPanel** use `#ADC5DA` for supporting copy. Pause uses a translucent dark veil and `#EABFCB` for confirmation context. Economy uses `#FFE080` for prices and focused rims, and brass for pending offers.
- **WorkshopPanel** uses `#EEF2E8` paper text and `#FFE080` for its local BRASS label. Its scoped CSS permits rounded pills, tabs and part cards. Part cards use `#13232A` with a `#324C56` rim. Keep these overrides inside the workshop. Its focused actions retain the shared gold border.
- **ChambyrinthApp** uses `#162720` behind the scene and `#58E6FF` for the training meter. Keep scene colors separate from panel surfaces.

## Combat HUD

| Component | State | Color and cue |
|---|---|---|
| CombatVitalsHud | Health | `#D83E62` heart cells with numeric health. Poison uses `#55D873`. |
| CombatVitalsHud | Rechargeable shield | Crystal facets use `#9EF4FF`, `#5ADEEF` and `#259CC0`. Partial fill shows recharge. |
| CombatLoadoutHud | Reflect shield | The standby badge uses `#70CCE0`. The raised face uses `#58E6FF`, hot face `#D83E62` and depleted face `#1C2E46`. Sniper replaces the shield readout with a scope prompt. |
| CombatLoadoutHud | Energy | Use the bolt icon, numeric amount, shot cost and crystal states below. The V1 violet `#BDA7F0` is retired. |

In `CombatLoadoutHud.drawEnergy`, read the first matching row. A normal meter has eight steps and an extended meter has ten.

| Priority | Crystal fill | Condition |
|---|---|---|
| 1 | `#FF7B92` pulsing toward `#FFE49A` | Outside the workshop, the next shot costs more than the remaining energy. Flash settings scale the pulse. |
| 2 | `#E07C2E` | Reserve at or below 25% of capacity |
| 3 | `#4BE0F6` | Extended capacity |
| 4 | `#F6BC50` | Normal capacity |

## Layout

FXGL uses a 1280x720 logical viewport. Anchor HUD content to a 16-24 pixel safe inset. Center modals within the available viewport and constrain their maximum size to leave at least 24 pixels around the panel. Let rows and columns size their contents. Wrap long descriptions and make overflow scroll within a panel instead of extending past the viewport.

At 1280x720 and 1920x1080, retain the same logical composition through FXGL's existing aspect-preserving resize behavior. Confirm that no text, icon or input target clips and that the HUD does not cover the player, boss health or room threats. Low-particle and low-flash settings must not remove information or state labels.

## Progressive disclosure

- Show the action, its price and the outcome together. Keep weapon switches, displaced items, permanent discards and loss of run progress visible before commitment. Give repeated buttons item-specific accessible names.
- Keep the selected part's effect in the detail pane. Make pool rules available through the workshop help button and book. Do not open a tooltip just because a screen chose its initial focus.
- Show keyboard guides when navigating with the keyboard and retire them on pointer input. Preserve form labels, status values, control focus and urgent combat warnings in every input mode.
- Fade new panels and changing details over 110 ms without moving controls. Keep equipment confirmations brief and clear stale messages on removal. Preserve the existing canvas art, title animation and combat timing.
