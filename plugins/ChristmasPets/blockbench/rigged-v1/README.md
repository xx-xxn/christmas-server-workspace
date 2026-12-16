# Christmas Pets — Rigged Blockbench Source v1

Paper 1.21.11 / ItemsAdder 4.0.18 target assets.

This package preserves the original cube geometry, face UV coordinates, and embedded PNG texture source for all five pets. It adds a Blockbench bone hierarchy and three animation clips per pet:
- `idle` (loop)
- `walk` (loop)
- `special` (once; manually triggered)

The five source projects are still Blockbench `free` format projects. Open each `.bbmodel` in the desktop Blockbench app, then use File → Convert Project → ItemsAdder Entity Model, save into the matching ItemsAdder content namespace folder, and export with the official ItemsAdder extension. The converted/exported result still requires inspection in Blockbench and in-game testing.

Animation pivots and grouping are an initial rigging pass based on the supplied cube layout. Review each rig in Blockbench before release. In particular, the original geometry has no authored joint hierarchy, so the new pivots are inferred from cube coordinates.

Do not treat this package as a finished ItemsAdder resource pack or production-ready plugin.
