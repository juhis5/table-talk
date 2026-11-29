# detekt 2.0 alpha, pinned

We use detekt 2.0.0-alpha.6, pinned to that exact version, because the stable 1.23.x line can't
parse current Kotlin (2.4) reliably. The risk is breaking changes between alphas; upgrades go
through a normal PR, and a broken alpha is pinned back rather than worked around with
suppressions. Owner decision F4, 2026-11-29.
