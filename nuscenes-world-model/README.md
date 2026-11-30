# nuscenes-world-model

`../fsd-world-model-toy/`에서 합성 데이터로 만들어본 멀티카메라 + 시계열 + 월드모델 파이프라인을,
실제 멀티카메라 주행 데이터셋인 **nuScenes**(v1.0-mini)로 다시 돌려보는 프로젝트. 모델 아키텍처는
거의 동일하고(6카메라로 확장), 바뀌는 건 데이터 쪽 — 실제 JPEG 이미지 + 실제 차량 CAN bus 신호
(steering/throttle)를 읽어서 학습에 쓴다.

## 노트북 순서

| 노트북 | 내용 | 실행 검증 |
|---|---|---|
| [`00_overview_and_data_access.ipynb`](./00_overview_and_data_access.ipynb) | toy 프로젝트와 달라지는 점, nuScenes 데이터 받는 법, 설치 확인 | 데이터 필요 (미실행) |
| [`01_explore_scenes_cameras_canbus.ipynb`](./01_explore_scenes_cameras_canbus.ipynb) | 6카메라 이미지 시각화, CAN bus `vehicle_monitor` 필드명 직접 확인 | 데이터 필요 (미실행) |
| [`02_sequence_dataset.ipynb`](./02_sequence_dataset.ipynb) | `NuscSequenceDataset` 구성, 씬 단위 train/val 분할 | 데이터 필요 (미실행) |
| [`03_model_and_smoke_test.ipynb`](./03_model_and_smoke_test.ipynb) | 모델 구조(6카메라) 더미 텐서로 forward/backward 검증 | ✅ 실행 완료 |
| [`04_train_and_rollout.ipynb`](./04_train_and_rollout.ipynb) | 실제 학습 루프 + imagination 롤아웃 | 데이터 필요 (미실행) |

`nusc_wm.py`는 모든 노트북이 공유하는 코드(데이터셋/모델)를 모아둔 모듈. toy 프로젝트의
`wm_toy.py`와 구조는 거의 같고, `NUM_CAMS`가 3→6으로 바뀐 것과 CAN bus 정렬 로직
(`align_can_to_timestamps`, `discover_can_fields`)이 추가된 게 차이.

## 데이터 준비 (직접 해야 함 — 자동화 불가)

nuScenes는 계정 등록 + 이용약관 동의가 필요해서 스크립트로 받을 수 없다.

1. https://www.nuscenes.org 가입
2. Download 페이지에서 **Full dataset (v1.0) → Mini** + **CAN bus expansion** 다운로드
3. 아래 구조로 압축 해제 (기본 경로는 `~/nuscenes_data`, 노트북 안에서 `DATAROOT` 변수로 바꿀 수 있음):

```
~/nuscenes_data/
├── maps/
├── samples/
├── sweeps/
├── v1.0-mini/
└── can_bus/
```

## 환경

```bash
pip install -r requirements.txt
```

- `nusc_wm.STEERING_FIELD_CANDIDATES` / `THROTTLE_FIELD_CANDIDATES`는 공개 문서 기준 추정값이다.
  `01` 노트북에서 실제 devkit이 돌려주는 CAN bus 필드명을 꼭 한 번 확인하고, 다르면 이 상수를
  고칠 것.
- 체크포인트는 `checkpoints/nusc_world_model.pt`에 저장된다.
- `checkpoints/`, `nuscenes_data/`, `__pycache__/`는 `.gitignore`에 넣어서 리포지토리에
  커밋되지 않도록 했다 (데이터셋 자체는 라이선스상으로도 커밋하면 안 됨).
- `00`, `01`, `02`, `04` 노트북은 실제 nuScenes 설치가 끝나야 실행되므로, 이 저장소에는 **아직
  실행 결과가 없는 상태**로 올라가 있다. `03`만 더미 텐서로 미리 검증되어 있다. 처음 돌릴 때
  에러가 나면(특히 CAN bus 필드명) README의 "환경" 섹션과 `01` 노트북을 먼저 확인할 것.
