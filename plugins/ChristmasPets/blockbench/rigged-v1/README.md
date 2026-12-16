# Christmas Pets — Rigging pass v1

Paper 1.21.11 / Java 21 / ItemsAdder 4.0.18 target.

## Rigging pass completed locally

A Blockbench source package has been prepared for the five supplied models. The original `elements` and `textures` JSON arrays are byte-for-byte structurally unchanged from the uploaded sources; this preserves cube geometry, face UVs, and embedded PNG texture data.

Added a legacy Blockbench bone hierarchy and three clips per model:
- `idle` — looping idle motion
- `walk` — looping locomotion
- `special` — one-shot gesture, invoked manually

Rig groups:
- Rudolph: root, body, head, four individual legs
- Snowman: root, base, torso, head, two twig arms
- Penguin: root, body, head, two feet, two flippers
- Santa: root, body, head, two arms, two boots
- Nutcracker: root, body, head, two arms, two legs

The generated archive is delivered in the project conversation as `ChristmasPets_Rigged_Blockbench_v1.zip`. The archive has five .bbmodel files and this README. Its binary has not yet been committed to this GitHub branch; do not mistake this specification file for the models themselves.

## Required Blockbench / ItemsAdder conversion

The source projects retain Blockbench `free` format metadata. In desktop Blockbench:
1. Open each `.bbmodel`.
2. Inspect pivots and animation playback.
3. Use File → Convert Project → `ItemsAdder Entity Model`.
4. Save each converted project under the `christmas_pets` namespace content folder.
5. Export using the official ItemsAdder Blockbench extension.
6. Verify the generated model folders and animation names before enabling the entity YAML.

ItemsAdder documentation: https://wiki.itemsadder.com/adding-content/entities/ and https://wiki.itemsadder.com/adding-content/entities/animations/

## Verification boundary

The archive JSON was parsed successfully. Original element and texture arrays were compared against the uploaded source and are unchanged. The new group pivots are inferred from the original cube positions and need visual review in Blockbench. The official ItemsAdder conversion, resource-pack generation, Maven build, Paper server startup, and in-game animation/follow tests have not yet been run. This is not a production release.
