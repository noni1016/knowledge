#!/usr/bin/env bash
# 앱이 떠 있는 상태(./gradlew bootRun)에서 실행: 전체 흐름을 한 번에 확인하는 스크립트.
#   bash scripts/demo.sh
set -euo pipefail
BASE=${BASE:-http://localhost:8080}

echo "1) POST: 녹화 등록 → DB 에 저장되고 Kafka 에 메시지가 써진다"
RES=$(curl -s -X POST "$BASE/api/recordings" -H 'Content-Type: application/json' -d '{
  "vehicleId": "robotaxi-001", "sensorType": "CAMERA",
  "durationSeconds": 60, "sizeBytes": 120000000,
  "storageUri": "s3://av-raw/2026-12-04/run-01/front.mp4"}')
echo "$RES"
ID=$(echo "$RES" | sed -E 's/.*"id":"([^"]+)".*/\1/')

echo; echo "2) GET: 방금 등록한 녹화 하나 조회 (DB 에서 읽어옴)"
curl -s "$BASE/api/recordings/$ID"; echo

echo; echo "3) GET: 전체 목록 조회"
curl -s "$BASE/api/recordings"; echo

echo; echo "4) Kafka 토픽에 써진 메시지 확인 (docker compose 로 Kafka 를 띄운 경우)"
docker exec recordinghub-kafka /opt/kafka/bin/kafka-console-consumer.sh \
  --bootstrap-server localhost:9092 --topic recording.registered \
  --from-beginning --formatter-property print.key=true --timeout-ms 5000 2>/dev/null || true
