#if DEBUG
    import AVFAudio
    import OSLog
    import Shared

    /// Plays the microphone straight back, for the echo and lock-screen check on a real iPhone.
    ///
    /// Runs when a debug build is launched with the argument `-audio-loopback`.
    enum AudioLoopback {
        @MainActor
        static func runIfRequested() async {
            guard ProcessInfo.processInfo.arguments.contains("-audio-loopback") else { return }
            // A refusal shows up as the engine's error below.
            _ = await AVAudioApplication.requestRecordPermission()
            let engine = VoiceEngine()
            let capture = engine.makeCapture()
            let output = engine.makeOutput()
            defer {
                capture.stop()
                output.stop()
            }
            do {
                try capture.startAudio()
                try output.startAudio()
            } catch {
                Logger(subsystem: "app.tabletalk", category: "audio")
                    .error("The loopback didn't start: \(error.localizedDescription, privacy: .public)")
                return
            }
            let pcm = KotlinShortArray(size: AudioFormat.shared.SAMPLES_PER_FRAME)
            while !Task.isCancelled {
                // Every buffered frame, because one sleep can last longer than a frame.
                while capture.read(pcm: pcm) {
                    _ = output.write(pcm: pcm)
                }
                try? await Task.sleep(for: .milliseconds(AudioFormat.shared.FRAME_MILLIS))
            }
        }
    }
#endif
