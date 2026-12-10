package com.example.recordinghub.domain

/** 센서 종류. 정해진 값만 받도록 enum 으로 둔다. 목록에 없는 값이 들어오면 400 응답이 나간다. */
enum class SensorType {
    CAMERA,
    LIDAR,
    RADAR,
}
