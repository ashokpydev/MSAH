# Test results

**Backend tests:** 44 passed using the locked Python 3.12.16 environment in a Linux Docker container.

**Ruff:** lint and format checks passed for `backend/src` and `backend/tests`.

**Compose:** `docker compose config --quiet` passed. Final Core API and AI images built; Core API, AI service, Ollama, PostgreSQL, Redis, and worker reported healthy.

**PostgreSQL:** Alembic reached `0004_local_rag`. The new 384-dimensional vector column and search indexes were applied. A synthetic source was embedded, retrieved, cited by authenticated Core `/ai/chat`, and deleted through the protected source-deletion endpoint. A subsequent query returned `insufficient_evidence`. Temporary test source and user were removed.

**Local models:** Ollama `0.40.19`, `qwen3:4b` (Q4_K_M), and `all-minilm:latest` ran in Compose. The embedding model returned 384 dimensions. Hosted LLM/embedding providers remain disabled.

**Privacy checks:** Test OTP was redacted from the prompt and response. Source URL credentials/query strings are rejected. No test corpus remains in PostgreSQL.

**Host HTTP forwarding:** `http://localhost:8000/health/live` remains unreachable from Windows. The authenticated Core-to-AI-to-Ollama path was verified from within Compose.

**Android:** With `ANDROID_HOME` and `ANDROID_SDK_ROOT` set to the installed SDK, `:app:compileDebugKotlin`, `:app:testDebugUnitTest`, `:app:assembleDebug`, and `:app:lintDebug` passed on Windows. Lint completed with warnings and no errors; all 14 JVM tests passed. The debug APK installed and cold-launched on connected V2025 (`a7e230d`); no app crash was found in inspected launch logs. Home, Protection, Scan, AI assistant, and Settings were smoke-checked, with visible accessibility text inspected. Screenshot: [android-v2025-ui-test.png](screenshots/android-v2025-ui-test.png). Full manual-check, visual-regression, and accessibility acceptance remain outstanding.

**Production readiness:** Not established. Source rights/approval, retrieval quality, model accuracy/safety, performance, security review, and policy validation remain open.
