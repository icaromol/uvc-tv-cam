package dev.icaromol.uvctvcam

data class Config(
    val port: Int = 8080,
    val width: Int = 1280,
    val height: Int = 720,
    val fps: Int = 10,
)
