# ChristmasPets ItemsAdder conversion staging

Target: Paper 1.21.11 / ItemsAdder 4.0.18.

The repaired Blockbench source files are staged separately from the final ItemsAdder export. They are not deployable entity models yet.

## Official conversion workflow

For each of rudolph, snowman, penguin, santa and nutcracker:

1. Open the corresponding repaired `.bbmodel` in desktop Blockbench (4.1.5 or newer).
2. Back up the source file.
3. Use File -> Convert Project -> `ItemsAdder Entity Model`.
4. Set namespace `christmas_pets` and retain the matching entity ID.
5. Save the converted `.iaentitymodel` into `ItemsAdder/contents/christmas_pets/`.
6. Open the ItemsAdder tab and press Export.
7. Keep the extension-generated model folder and entity YAML. Verify the generated `model_folder` path and generated entity ID against the draft in `contents/christmas_pets/configs/entities/christmas_pets.yml`.
8. Inspect animation types. ItemsAdder recognizes `idle` and `walk` as entity-state animations. `special` is an authored custom clip and needs explicit API playback validation.

Official references:
- https://wiki.itemsadder.com/adding-content/entities/advanced-method/
- https://wiki.itemsadder.com/adding-content/entities/animations/

## Staging package

A source-only ZIP is provided in the conversation as `ChristmasPets_ItemsAdder_Source_Pack_v1.zip`. It contains the five repaired BBModels and a draft entity config. It does not contain extension-exported entity model assets.

## Release gate

Do not run `/iazip` or install on the production server until:
- all five projects have been converted and exported by the official extension;
- generated entity YAML and model folders are inspected;
- the Java plugin compiles against the actual ItemsAdder 4.0.18 API;
- Paper 1.21.11 isolated-server spawn, idle/walk/special, ownership, recall, chunk unload, relog and restart tests pass.
