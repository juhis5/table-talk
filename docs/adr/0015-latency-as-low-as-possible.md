# Latency: as low as the hardware allows, 150 ms is the target

The Phase 0 research ([PRIOR-ART.md](../research/PRIOR-ART.md), 2026-11-29) estimates 150 to 300 ms
mouth-to-ear with Bluetooth earbuds and suggested accepting 200 ms. The owner chose not to settle
(2026-11-29): we aim for the lowest latency the hardware allows, with 150 ms over Bluetooth as the
target to reach, not a ceiling to stop at, and 60 ms with wired headphones. Every buffer is measured
and justified against that aim. If Phase 2 measures more than 150 ms, the result is reported with
where the time goes (codec frame, jitter buffer, Bluetooth stack) and work continues on the parts we
control; the target isn't relaxed silently. The owner also chose to build in the planned order,
without a separate real-phone spike first.
