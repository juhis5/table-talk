// compileSdk 36 is the Play Store target requirement from 2026-08-31; minSdk 29 keeps MediaCodec's
// Opus encoder available as a fallback (docs/research/HARNESS.md section 5).
internal const val COMPILE_SDK = 36
internal const val MIN_SDK = 29
