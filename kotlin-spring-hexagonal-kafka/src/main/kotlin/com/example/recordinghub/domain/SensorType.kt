package com.example.recordinghub.domain

/**
 * 센서 종류. 센서마다 "정상이라면 최소 이 정도 데이터는 나와야 한다"는 기준이 다르다.
 * (숫자는 학습용으로 대충 잡은 값이다.)
 */
enum class SensorType(val minBytesPerSecond: Long) {
    CAMERA(minBytesPerSecond = 1_000_000),   // 대략 1 MB/s 이상
    LIDAR(minBytesPerSecond = 500_000),      // 대략 0.5 MB/s 이상
    RADAR(minBytesPerSecond = 10_000),       // 대략 10 KB/s 이상
}
