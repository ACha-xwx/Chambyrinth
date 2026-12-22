# Chambyrinth UI Style

## Direction

Use the existing Fusion Pixel font, square pixel-art geometry, forest greens and the warm brass accent already present in the game. Keep the meadow and workshop art visible around focused interface panels. Text, counters, inventory and controls remain native JavaFX elements so they stay legible and functional.

## Tokens

| Role | Value | Use |
|---|---|---|
| Deep green | `#142623` | Main panel surface |
| Forest green | `#243A34` | Cards, secondary controls |
| Brass | `#EDCE83` | Primary action, selection, currency |
| Ivory | `#EEF0DE` | Primary copy and values |
| Sage | `#A9BAAD` | Supporting copy |
| Focus cream | `#FFF8D4` | Keyboard focus outline |
| Health red | `#DD7668` | Health icon and bar, accompanied by a heart and value |
| Shield blue | `#75BCE0` | Shield icon and bar, accompanied by a shield and value |
| Energy violet | `#BDA7F0` | Energy icon and bar, accompanied by a bolt and value |

Use 4, 8, 12, 16 and 24 logical-pixel spacing. Interface headings use Fusion Pixel 24-32, section labels 16-18, body and action text 14-18, secondary copy 12-14. Use one-pixel square borders for cards and two-pixel state/focus outlines. Do not use rounded corners or blur filtering on pixel icons.

## Components

- One brass primary button per view. Secondary buttons use forest green. Disabled controls remain readable and include an explicit state.
- Hover brightens a control. Pressed darkens it. Keyboard focus uses a high-contrast dashed cream outline and follows the same action order as the visual layout.
- Modal panels use a deep-green surface over a dark translucent veil. Avoid nested frames. Cards use the forest-green surface with an accent only for rarity, selection or result quality.
- Keep section headings left-aligned and align values along shared edges. Use text labels alongside health, shield, energy and resource colors.
- Use native-sized icon crops and nearest-neighbor rendering. Preserve source-pack license files and attribution.

## Layout

FXGL uses a 1280x720 logical viewport. Anchor HUD content to a 16-24 pixel safe inset. Center modals within the available viewport and constrain their maximum size to leave at least 24 pixels around the panel. Let rows and columns size their contents. Wrap long descriptions and make overflow scroll within a panel instead of extending past the viewport.

At 1280x720 and 1920x1080, retain the same logical composition through FXGL's existing aspect-preserving resize behavior. Confirm that no text, icon or input target clips and that the HUD does not cover the player, boss health or room threats. Low-particle and low-flash settings must not remove information or state labels.

## Progressive disclosure

- Show the action, its price and the outcome together. Keep weapon switches, displaced items, permanent discards and loss of run progress visible before commitment. Give repeated buttons item-specific accessible names.
- Keep the selected part's effect in the detail pane. Make pool rules available through the workshop help button and book. Do not open a tooltip just because a screen chose its initial focus.
- Show keyboard guides when navigating with the keyboard and retire them on pointer input. Preserve form labels, status values, control focus and urgent combat warnings in every input mode.
- Fade new panels and changing details over 110 ms without moving controls. Keep equipment confirmations brief and clear stale messages on removal. Preserve the existing canvas art, title animation and combat timing.
