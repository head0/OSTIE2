# U1 on iPhone: before and after

iPhone 16e simulator, landscape, `before/` is `main` at `4544f01`, `after/` is this block. Same launch arguments for both.

| What changed | Why |
| --- | --- |
| Secondary text (section labels, the second line of a list, notes, hints, placeholders) is the role `muted` instead of the ink at 50 to 75 % | D-93: a role, not an opacity. Clearly brighter by day; about the same at night and in red night |
| Text sizes are the five of `docs/DESIGN.md`: panel lines, buttons and fields 18 → 16; titles 20 → 16; banner lines 17 → 15; second lines and notes 14 → 13 | Android's sizes, read from the core |
| Corners: panels, banners, pills, toast and search 12 → 6; buttons, tabs, fields 8 → 6 | Android's corners |
| Buttons, tabs and fields have the `raised` ground instead of the ink at 12 % | The role for it |
| Side panel 400 → 360 wide; back and close 48 → 52; tabs 44 → 48; in portrait a panel takes at most 72 % of the height (was 460 points) | Android's sizes |
| Icons of the map buttons and of the wheel sit in a box of 26 | Android's icon size |
| *Delete* and the paste errors use the role `error` (lighter, pinker than `#E5484D`) | The role for it |
| My position: a disc of radius 7 with a ring of 2 (was 9 and 3) | Android's size on the map |
