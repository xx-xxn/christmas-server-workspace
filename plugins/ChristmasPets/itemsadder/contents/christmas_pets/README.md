# ItemsAdder content: christmas_pets

이 폴더는 ItemsAdder 4.0.18용 콘텐츠 초안입니다.

- entity YAML은 `configs/entities/christmas_pets.yml`에 있습니다.
- Blockbench 원본을 ItemsAdder Entity Model로 변환하고 Export한 최종 모델 폴더를 `resourcepack/models/entity/<pet-id>/` 및 해당 텍스처 경로에 배치해야 합니다.
- 최종 Export가 완료되기 전에는 `/iazip`을 배포하지 마세요.
- 모델 변환과 애니메이션 이름은 `idle`, `walk`, `special`을 기준으로 맞춰야 합니다.


## Official conversion requirements

The source projects currently use Blockbench `free` format. They must be opened in the desktop Blockbench app and converted using the official ItemsAdder Entity Model extension before export. The extension's conversion path creates the bone-rig project format, applies project settings, fixes pivots, creates unique bone names and maps animation names. Do not imitate this by only changing the `meta.model_format` JSON value.

After conversion, save each `.iaentitymodel` in this namespace folder, set namespace to `christmas_pets`, and use the extension's Export action. Keep the generated YAML/model folder as the source of truth, then compare the entity IDs and model_folder paths against the plugin config.
