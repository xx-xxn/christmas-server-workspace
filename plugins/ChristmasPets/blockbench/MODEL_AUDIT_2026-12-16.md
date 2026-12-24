# ChristmasPets Blockbench source audit — 2026-12-16

Source: `plugins/ChristmasPets/blockbench/rigged-v1` / supplied `ChristmasPets_Rigged_Blockbench_v2.zip`.
This report describes the supplied source files only; it does not claim that ItemsAdder conversion/export has run.

| Pet ID | Elements | Outliner bone groups | Texture objects | Animations |
|---|---:|---:|---:|---|
| rudolph | 21 | 7 | 1 embedded | idle (loop, 2s), walk (loop, 1s), special (once, 1s) |
| snowman | 14 | 5 | 1 embedded | idle (loop, 2s), walk (loop, 1s), special (once, 1s) |
| penguin | 11 | 7 | 1 embedded | idle (loop, 2s), walk (loop, 1s), special (once, 1s) |
| santa | 19 | 7 | 1 embedded | idle (loop, 2s), walk (loop, 1s), special (once, 1s) |
| nutcracker | 20 | 7 | 1 embedded | idle (loop, 2s), walk (loop, 1s), special (once, 1s) |

Checks performed:
- All five projects are Blockbench `free` format, not ItemsAdder Entity Model format.
- Each contains exactly one embedded texture object.
- All three expected animation names exist in each model.
- Every animator UUID in the animations maps to an existing outliner group in the corresponding model.
- Group counts above are counts of outliner group nodes; they are not a claim that every group has an ItemsAdder bone configuration.

Required next step:
- Open each source in Blockbench Desktop and run the official ItemsAdder Entity Model conversion.
- Inspect/repair any conversion warnings, configure/export through the extension, and retain the generated `.iaentitymodel`, YAML, model JSON and texture assets.
- Run `tools/validate_itemsadder_export.py` against the resulting `ItemsAdder/contents/christmas_pets` folder.
- Only after all five export sets pass should `/iazip` and in-game validation be attempted.
