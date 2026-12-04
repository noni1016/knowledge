#!/usr/bin/env bash
# 앱이 떠 있는 상태(./gradlew bootRun)에서 실행: 전체 흐름을 한 번에 확인하는 스크립트.
#   bash scripts/demo.sh
set -euo pipefail
BASE=${BASE:-http://localhost:8080}

echo "1) 정상 녹화 등록 (60초, 120MB 카메라)"
GOOD=$(curl -s -X POST "$BASE/api/recordings" -H 'Content-Type: application/json' -d '{
  "vehicleId": "robotaxi-001", "sensorType": "CAMERA",
  "durationSeconds": 60, "sizeBytes": 120000000,
  "storageUri": "s3://av-raw/2026-12-04/run-01/front.mp4"}')
echo "$GOOD"
GOOD_ID=$(echo "$GOOD" | sed -E 's/.*"id":"([^"]+)".*/\1/')

echo; echo "2) 불량 녹화 등록 (3초, 100바이트 라이다 -> 반려될 것)"
BAD=$(curl -s -X POST "$BASE/api/recordings" -H 'Content-Type: application/json' -d '{
  "vehicleId": "robotaxi-002", "sensorType": "LIDAR",
  "durationSeconds": 3, "sizeBytes": 100,
  "storageUri": "s3://av-raw/2026-12-04/run-02/top.bag"}')
echo "$BAD"
BAD_ID=$(echo "$BAD" | sed -E 's/.*"id":"([^"]+)".*/\1/')

echo; echo "   ...Kafka 컨슈머가 처리할 시간을 2초 줍니다"; sleep 2

echo; echo "3) 상태 다시 조회 (REGISTERED -> VALIDATED / REJECTED 로 바뀌었는지)"
curl -s "$BASE/api/recordings/$GOOD_ID"; echo
curl -s "$BASE/api/recordings/$BAD_ID"; echo

echo; echo "4) 감사 로그 (audit 컨슈머 그룹이 남긴 기록)"
curl -s "$BASE/api/audit-logs?limit=10"; echo
