# AG-PhotoLab AI Architecture

## Goal
A hybrid AI system: local models for fast/offline work and a secure cloud gateway for generative tasks that need larger models or more compute.

## Current implementation in Android
- `AiEngineRouter` chooses a provider for each photo effect.
- Local-first effects currently supported: person/background segmentation, background blur, gradient replacement, noise reduction, sharpening, automatic color grading and a studio-light lift. The last four are deterministic image-processing algorithms, not generative neural models.
- The cloud client sends a photo, effect identifier and strength to an HTTPS gateway.
- The app reads the gateway URL from Gradle property `AG_AI_BACKEND_URL`; no provider API key is embedded in the APK.
- The AI effects screen enables cloud photo effects only when a gateway URL is configured.
- Video AI is not routed yet; frame extraction, tracking, temporal consistency and video rendering need a separate pipeline.

## Cloud gateway contract
Configure `AG_AI_BACKEND_URL` as the base HTTPS URL of the AG backend. The Android client sends:
- `POST /v1/edits`
- multipart field `image`: JPEG
- multipart field `effect`: effect identifier
- multipart field `strength`: decimal between 0 and 1

Success response: processed image bytes with an `image/*` content type.
Error response: non-2xx status with a short diagnostic body.

The backend must authenticate app sessions, enforce upload limits, validate supported effects, protect user images, apply rate limits and hold all model-provider credentials. Do not place API keys in Android, Windows or iOS builds.

## Planned provider adapters
1. Local image adapter: person segmentation, local masks, lightweight enhancement and offline LUT operations.
2. Cloud generative image adapter: sky replacement, object/person inpainting, generative background replacement and advanced portrait edits.
3. Local video adapter: frame-by-frame effects with tracking and temporal smoothing, subject to device performance.
4. Cloud video adapter: heavier processing and long-form jobs with progress, cancellation and result download.

## Required next steps
1. Choose and deploy the AG-owned cloud backend and select the first image-generation provider/model.
2. Add secure user/session authentication and provider billing controls.
3. Implement provider adapters and map each effect to a tested model.
4. Add asynchronous jobs for long-running image/video work, progress, retry and cancellation.
5. Add output export and project history.
6. Port the provider contracts to Windows and iOS as those clients are developed.

## Honest capability status
The cloud client and routing contract are in the Android code, but cloud generation is not live until an HTTPS backend is deployed and configured. No paid provider or paid API key is required for the local effects. Local person segmentation and the listed enhancement algorithms run without a network. Sky replacement, inpainting and video AI are not claimed as working until their model adapters and end-to-end tests are complete.
