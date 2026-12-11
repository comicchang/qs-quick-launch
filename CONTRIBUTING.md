# Contributing

1. Fork the repository and create a feature branch.
2. Keep launch routing decisions inside `LaunchRouter.java` with JVM unit tests in `tests/LaunchRouterTest.java`.
3. Run `make check` locally and verify Java tests, sanitization, binary allowlist, and `inject_dex.py` checks all pass.
4. Never commit local toolchain paths or `out/` build artifacts.
